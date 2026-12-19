package com.eddyizm.tempus.service;

import static androidx.media3.common.util.Assertions.checkNotNull;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;

import androidx.annotation.Nullable;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.common.util.Log;
import androidx.media3.common.util.Util;
import androidx.media3.datasource.DataSource;
import androidx.media3.datasource.DataSpec;
import androidx.media3.datasource.cache.CacheDataSource;
import androidx.media3.exoplayer.RenderersFactory;
import androidx.media3.exoplayer.offline.Download;
import androidx.media3.exoplayer.offline.DownloadCursor;
import androidx.media3.exoplayer.offline.DownloadHelper;
import androidx.media3.exoplayer.offline.DownloadIndex;
import androidx.media3.exoplayer.offline.DownloadManager;
import androidx.media3.exoplayer.offline.DownloadRequest;
import androidx.media3.exoplayer.offline.DownloadService;
import androidx.media3.exoplayer.offline.WritableDownloadIndex;

import com.bumptech.glide.Glide;
import com.bumptech.glide.request.FutureTarget;
import com.eddyizm.tempus.glide.CoverArtRequest;
import com.eddyizm.tempus.repository.CoverArtCacheManager;
import com.eddyizm.tempus.repository.DownloadRepository;
import com.eddyizm.tempus.subsonic.models.Child;
import com.eddyizm.tempus.subsonic.utils.CacheUtil;
import com.eddyizm.tempus.util.DownloadUtil;
import com.eddyizm.tempus.util.EmbeddedArtworkExtractor;
import com.eddyizm.tempus.util.MusicUtil;
import com.eddyizm.tempus.util.Preferences;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicInteger;

@UnstableApi
public class DownloaderManager {
    private static final String TAG = "DownloaderManager";

    private final Context context;
    private final DataSource.Factory dataSourceFactory;
    private final DownloadIndex downloadIndex;

    private static final ConcurrentMap<String, Download> downloads = new ConcurrentHashMap<>();
    // Handed to the service and not yet finished, the map above only learns of a download once it completes.
    private static final Set<String> requested = ConcurrentHashMap.newKeySet();
    private static final Set<String> removedCoverArtTracks = ConcurrentHashMap.newKeySet();
    private static final Object COVER_ART_OWNERSHIP_LOCK = new Object();
    private static final AtomicInteger removalGeneration = new AtomicInteger();
    private static final ExecutorService COVER_ART_EXECUTOR = Executors.newSingleThreadExecutor();

    public DownloaderManager(Context context, DataSource.Factory dataSourceFactory, DownloadManager downloadManager) {
        this.context = context.getApplicationContext();
        this.dataSourceFactory = dataSourceFactory;

        downloadIndex = downloadManager.getDownloadIndex();

        downloads.clear();
        loadDownloads();
    }

    /**
     * Builds the request without a renderers factory: every download here is a progressive file,
     * which needs no track selection, while a factory made the helper build a whole renderer set
     * (FFmpeg included) for each song.
     */
    private DownloadRequest buildDownloadRequest(MediaItem mediaItem) {
        DownloadHelper helper = DownloadHelper.forMediaItem(context, mediaItem, (RenderersFactory) null, dataSourceFactory);
        try {
            return helper
                    .getDownloadRequest(Util.getUtf8Bytes(checkNotNull(mediaItem.mediaId)))
                    .copyWithId(mediaItem.mediaId);
        } finally {
            helper.release();
        }
    }

    public boolean isDownloaded(String mediaId) {
        @Nullable Download download = downloads.get(mediaId);
        return download != null && download.state != Download.STATE_FAILED;
    }

    public boolean isDownloaded(MediaItem mediaItem) {
        return isDownloaded(mediaItem.mediaId);
    }

    public boolean areDownloaded(List<MediaItem> mediaItems) {
        return mediaItems.stream().anyMatch(this::isDownloaded);
    }

    public boolean isRequested(String mediaId) {
        return requested.contains(mediaId);
    }

    private DownloadRequest prepare(MediaItem mediaItem, com.eddyizm.tempus.model.Download download) {
        MusicUtil.applyTranscodedDownloadMetadata(download);
        download.setDownloadUri(mediaItem.requestMetadata.mediaUri.toString());
        // Marked before the send so a completion racing this call cannot leave the id behind.
        DownloadRequest request = buildDownloadRequest(mediaItem);
        synchronized (COVER_ART_OWNERSHIP_LOCK) {
            removedCoverArtTracks.remove(mediaItem.mediaId);
        }
        requested.add(mediaItem.mediaId);
        insertDatabase(download);
        return request;
    }

    /**
     * Starts the service in the foreground right away. Android refuses that from the background
     * unless the app is exempt (for instance with battery optimization off), and the refusal then
     * comes here, where it is caught. Started in the background, the service promoted itself to the
     * foreground later, where the same refusal crashed the app.
     */
    public boolean download(MediaItem mediaItem, com.eddyizm.tempus.model.Download download) {
        DownloadRequest request = prepare(mediaItem, download);
        try {
            DownloadService.sendAddDownload(context, DownloaderService.class, request, true);
        } catch (IllegalStateException e) {
            requested.remove(mediaItem.mediaId);
            deleteDatabase(mediaItem.mediaId);
            Log.w(TAG, "Download service not started for " + mediaItem.mediaId, e);
            return false;
        }
        return true;
    }

    /**
     * Queues a batch with a single service start. The first song goes through the service, which
     * starts it if needed; the rest go straight to the DownloadManager the service hands them to
     * anyway. A start intent per song meant one onStartCommand per song on the main thread. Returns
     * how many were queued, or none when the service could not be started. A song that cannot be
     * prepared is left out without stopping the others.
     */
    public int download(List<MediaItem> mediaItems, List<com.eddyizm.tempus.model.Download> downloads) {
        if (mediaItems.isEmpty()) return 0;

        if (!download(mediaItems.get(0), downloads.get(0))) return 0;

        List<DownloadRequest> requests = new ArrayList<>();
        for (int counter = 1; counter < mediaItems.size(); counter++) {
            MediaItem mediaItem = mediaItems.get(counter);
            try {
                requests.add(prepare(mediaItem, downloads.get(counter)));
            } catch (RuntimeException e) {
                requested.remove(mediaItem.mediaId);
                Log.w(TAG, "Download not queued for " + mediaItem.mediaId, e);
            }
        }

        if (!requests.isEmpty()) {
            // DownloadManager is only safe to call on its application thread.
            DownloadManager downloadManager = DownloadUtil.getDownloadManager(context);
            Runnable addAll = () -> {
                for (DownloadRequest request : requests) downloadManager.addDownload(request);
            };
            if (Looper.myLooper() == downloadManager.getApplicationLooper()) {
                addAll.run();
            } else {
                new Handler(downloadManager.getApplicationLooper()).post(addAll);
            }
        }

        return 1 + requests.size();
    }

    public void remove(MediaItem mediaItem, com.eddyizm.tempus.model.Download download) {
        removeCoverArtPinsForDownloads(context, Collections.singletonList(download));
        DownloadService.sendRemoveDownload(context, DownloaderService.class, buildDownloadRequest(mediaItem).id, false);
        deleteDatabase(download.getId());
        downloads.remove(download.getId());
    }

    public void remove(List<MediaItem> mediaItems, List<com.eddyizm.tempus.model.Download> downloads) {
        List<com.eddyizm.tempus.model.Download> removed = new ArrayList<>();
        for (int counter = 0; counter < mediaItems.size(); counter++) {
            MediaItem mediaItem = mediaItems.get(counter);
            com.eddyizm.tempus.model.Download download = downloads.get(counter);
            removed.add(download);
            DownloadService.sendRemoveDownload(
                    context,
                    DownloaderService.class,
                    buildDownloadRequest(mediaItem).id,
                    false);
            deleteDatabase(download.getId());
            DownloaderManager.downloads.remove(download.getId());
        }
        removeCoverArtPinsForDownloads(context, removed);
    }

    /**
     * Changes every time every download is removed. A caller that waits on the server before
     * queueing reads it first and queues nothing if it changed meanwhile, so a sync started before
     * "Delete saved items" cannot download everything again after it.
     */
    public static int getRemovalGeneration() {
        return removalGeneration.get();
    }

    public void removeAll() {
        removalGeneration.incrementAndGet();
        synchronized (COVER_ART_OWNERSHIP_LOCK) {
            removedCoverArtTracks.addAll(downloads.keySet());
            removedCoverArtTracks.addAll(requested);
        }
        requested.clear();
        DownloadService.sendRemoveAllDownloads(context, DownloaderService.class, false);
        deleteAllDatabase();
        DownloadUtil.eraseDownloadFolder(context);
        unpinAllDownloadedCoverArt(context);
    }

    private void loadDownloads() {
        try (DownloadCursor loadedDownloads = downloadIndex.getDownloads()) {
            while (loadedDownloads.moveToNext()) {
                Download download = loadedDownloads.getDownload();
                downloads.put(download.request.id, download);
            }
        } catch (IOException e) {
            Log.w(TAG, "Failed to query downloads", e);
            return;
        }

        for (com.eddyizm.tempus.model.Download orphan : getDownloadRepository().getFailedDownloads()) {
            if (!downloads.containsKey(orphan.getId()) && !requested.contains(orphan.getId())) {
                getDownloadRepository().deleteFailed(orphan.getId());
            }
        }
    }

    public static String getDownloadNotificationMessage(String id) {
        com.eddyizm.tempus.model.Download download = getDownloadRepository().getDownload(id);
        return download != null ? download.getTitle() : null;
    }

    public static void updateRequestDownload(Download download) {
        getDownloadRepository().updateCompleted(download.request.id, download.getBytesDownloaded());
        downloads.put(download.request.id, download);
        requested.remove(download.request.id);
    }

    public static void cacheCompletedCoverArt(Context context, String mediaId) {
        if (context == null || TextUtils.isEmpty(mediaId)
                || removedCoverArtTracks.contains(mediaId)
                || !Preferences.isExperimentalCoverArtCacheEnabled()) {
            return;
        }

        String serverId = Preferences.getServerId();
        if (serverId == null) {
            Log.w(TAG, "Unable to schedule cover art caching for " + mediaId + ": no active server");
            return;
        }

        Context appContext = context.getApplicationContext();
        try {
            COVER_ART_EXECUTOR.execute(() -> {
                if (!removedCoverArtTracks.contains(mediaId)) {
                    processCompletedCoverArt(appContext, mediaId, serverId);
                }
            });
        } catch (RejectedExecutionException e) {
            Log.w(TAG, "Unable to schedule cover art caching for " + mediaId, e);
        }
    }

    public static void cacheCompletedExternalCoverArt(Context context, Child track, Uri audioUri) {
        cacheCompletedCoverArt(context, track, audioUri);
    }

    public static void cacheCompletedCoverArt(Context context, Child track, @Nullable Uri audioUri) {
        if (context == null || track == null || TextUtils.isEmpty(track.getId())) {
            return;
        }

        synchronized (COVER_ART_OWNERSHIP_LOCK) {
            removedCoverArtTracks.remove(track.getId());
        }
        if (!Preferences.isExperimentalCoverArtCacheEnabled()) {
            return;
        }

        String serverId = Preferences.getServerId();
        if (serverId == null) {
            Log.w(TAG, "Unable to schedule external cover art caching for " + track.getId() + ": no active server");
            return;
        }

        Context appContext = context.getApplicationContext();
        try {
            COVER_ART_EXECUTOR.execute(() -> {
                if (!removedCoverArtTracks.contains(track.getId())) {
                    processCompletedCoverArt(appContext, track, audioUri, serverId);
                }
            });
        } catch (RejectedExecutionException e) {
            Log.w(TAG, "Unable to schedule cover art caching for " + track.getId(), e);
        }
    }

    public static void beginAutoDownloadCoverArt(String mediaId) {
        if (TextUtils.isEmpty(mediaId)) return;
        synchronized (COVER_ART_OWNERSHIP_LOCK) {
            removedCoverArtTracks.remove(mediaId);
        }
    }

    /**
     * Caches artwork for an auto-promoted track without network access. The server identity and
     * local audio source are captured by the promotion, rather than inferred from the current UI.
     */
    public static void cachePromotedCoverArt(
            Context context,
            Child track,
            @Nullable Uri audioUri,
            @Nullable String serverId,
            @Nullable Uri downloadCacheUri) {
        if (context == null || track == null || TextUtils.isEmpty(track.getId())
                || TextUtils.isEmpty(serverId)
                || !Preferences.isExperimentalCoverArtCacheEnabled()
                || !serverId.equals(Preferences.getServerId())
                || removedCoverArtTracks.contains(track.getId())) {
            return;
        }

        Context appContext = context.getApplicationContext();
        try {
            COVER_ART_EXECUTOR.execute(() -> {
                if (!serverId.equals(Preferences.getServerId())
                        || removedCoverArtTracks.contains(track.getId())) {
                    return;
                }
                processPromotedCoverArt(appContext, track, audioUri, serverId, downloadCacheUri);
            });
        } catch (RejectedExecutionException e) {
            Log.w(TAG, "Unable to schedule promoted cover art caching for " + track.getId(), e);
        }
    }

    private static void processPromotedCoverArt(
            Context context,
            Child track,
            @Nullable Uri audioUri,
            String serverId,
            @Nullable Uri downloadCacheUri) {
        if (!Preferences.isExperimentalCoverArtCacheEnabled()
                || !serverId.equals(Preferences.getServerId())
                || removedCoverArtTracks.contains(track.getId())
                || !getDownloadRepository().hasCompletedDownload(track.getId())) {
            return;
        }

        CoverArtCacheManager cacheManager = CoverArtCacheManager.getInstance(context);
        String coverArtId = track.getCoverArtId();
        String albumId = track.getAlbumId();
        if (!serverId.equals(Preferences.getServerId())
                || removedCoverArtTracks.contains(track.getId())) {
            return;
        }
        File cachedFile = cacheManager.resolveLocalFile(
                serverId,
                track.getId(),
                albumId,
                coverArtId,
                Preferences.getImageSize(),
                Preferences.isDataSavingMode() || !CacheUtil.isConnected());
        if (cachedFile == null) {
            File temporaryAudioFile = null;
            try {
                Uri embeddedAudioUri = audioUri;
                if (embeddedAudioUri == null && downloadCacheUri != null) {
                    temporaryAudioFile = copyPromotedAudioFromDownloadCache(context, downloadCacheUri);
                    if (temporaryAudioFile != null) {
                        embeddedAudioUri = Uri.fromFile(temporaryAudioFile);
                    }
                }
                if (embeddedAudioUri != null) {
                    EmbeddedArtworkExtractor.getDefault().extractAndCache(
                            context, cacheManager, serverId, track, false, embeddedAudioUri);
                }
            } catch (IOException e) {
                Log.d(TAG, "No cached audio available for promoted artwork on " + track.getId(), e);
            } finally {
                if (temporaryAudioFile != null && !temporaryAudioFile.delete()) {
                    Log.w(TAG, "Could not delete temporary artwork source for " + track.getId());
                }
            }
        }

        if (serverId.equals(Preferences.getServerId())
                && getDownloadRepository().hasCompletedDownload(track.getId())) {
            synchronized (COVER_ART_OWNERSHIP_LOCK) {
                if (!removedCoverArtTracks.contains(track.getId())
                        && serverId.equals(Preferences.getServerId())
                        && getDownloadRepository().hasCompletedDownload(track.getId())
                        && !cacheManager.pin(serverId, track.getId(), albumId, coverArtId)) {
                    Log.w(TAG, "Unable to pin promoted cover art for " + track.getId());
                }
            }
        }
    }

    private static File copyPromotedAudioFromDownloadCache(Context context, Uri mediaUri) throws IOException {
        File temporaryAudioFile = File.createTempFile("promoted-artwork-", ".audio", context.getCacheDir());
        CacheDataSource source = new CacheDataSource.Factory()
                .setCache(DownloadUtil.getDownloadCache(context))
                .setUpstreamDataSourceFactory(null)
                .createDataSource();
        try {
            try {
                source.open(new DataSpec.Builder().setUri(mediaUri).build());
                try (OutputStream output = new FileOutputStream(temporaryAudioFile)) {
                    byte[] buffer = new byte[16 * 1024];
                    int read;
                    while ((read = source.read(buffer, 0, buffer.length)) != C.RESULT_END_OF_INPUT) {
                        output.write(buffer, 0, read);
                    }
                }
            } finally {
                source.close();
            }
        } catch (IOException e) {
            temporaryAudioFile.delete();
            throw e;
        }
        if (temporaryAudioFile.length() == 0L) {
            temporaryAudioFile.delete();
            return null;
        }
        return temporaryAudioFile;
    }

    private static void processCompletedCoverArt(Context context, String mediaId, String serverId) {
        if (!Preferences.isExperimentalCoverArtCacheEnabled()) {
            return;
        }

        com.eddyizm.tempus.model.Download track = getDownloadRepository().getDownload(mediaId);
        if (track == null) {
            Log.w(TAG, "Unable to cache cover art for " + mediaId + ": download metadata not found");
            return;
        }

        processCompletedCoverArt(context, track, null, serverId);
    }

    private static void processCompletedCoverArt(
            Context context,
            Child track,
            @Nullable Uri audioUri,
            String serverId) {
        if (!Preferences.isExperimentalCoverArtCacheEnabled() || serverId == null) {
            return;
        }

        String mediaId = track.getId();

        CoverArtCacheManager cacheManager = CoverArtCacheManager.getInstance(context);
        String coverArtId = track.getCoverArtId();
        String albumId = track.getAlbumId();
        int imageSize = Preferences.getImageSize();
        boolean allowStaleForOffline = Preferences.isDataSavingMode() || !CacheUtil.isConnected();
        File cachedFile = cacheManager.resolveLocalFile(
                serverId,
                track.getId(),
                albumId,
                coverArtId,
                imageSize,
                allowStaleForOffline);
        if (cachedFile != null) {
            pinCompletedCoverArt(cacheManager, serverId, track, albumId, coverArtId);
            return;
        }

        if (TextUtils.isEmpty(coverArtId)) {
            File embedded = cacheEmbeddedCoverArt(context, cacheManager, serverId, track, audioUri);
            if (embedded != null) {
                pinCompletedCoverArt(cacheManager, serverId, track, albumId, coverArtId);
            }
            return;
        }

        FutureTarget<File> target = null;
        try {
            CoverArtRequest request = new CoverArtRequest(
                    serverId,
                    track.getId(),
                    albumId,
                    coverArtId,
                    imageSize,
                    false);
            target = Glide.with(context)
                    .asFile()
                    .load(request)
                    .submit();
            File file = target.get();
            if (file == null || !file.isFile()) {
                throw new IOException("Glide returned no cover art file");
            }
            pinCompletedCoverArt(cacheManager, serverId, track, albumId, coverArtId);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            Log.w(TAG, "Interrupted while caching cover art for " + mediaId, e);
        } catch (Exception e) {
            Log.w(TAG, "Could not cache cover art for " + mediaId + "; trying embedded artwork", e);
            File embedded = cacheEmbeddedCoverArt(context, cacheManager, serverId, track, audioUri);
            if (embedded != null) {
                pinCompletedCoverArt(cacheManager, serverId, track, albumId, coverArtId);
            }
        } finally {
            if (target != null) {
                Glide.with(context).clear(target);
            }
        }
    }

    private static File cacheEmbeddedCoverArt(
            Context context,
            CoverArtCacheManager cacheManager,
            String serverId,
            Child track,
            @Nullable Uri audioUri) {
        EmbeddedArtworkExtractor extractor = EmbeddedArtworkExtractor.getDefault();
        File file = audioUri == null
                ? extractor.extractAndCache(context, cacheManager, serverId, track, false)
                : extractor.extractAndCache(context, cacheManager, serverId, track, false, audioUri);
        if (file == null) {
            Log.d(TAG, "No embedded cover art available for " + track.getId());
        }
        return file;
    }

    private static void pinCompletedCoverArt(
            CoverArtCacheManager cacheManager,
            String serverId,
            Child track,
            String albumId,
            String coverArtId) {
        synchronized (COVER_ART_OWNERSHIP_LOCK) {
            if (removedCoverArtTracks.contains(track.getId())) {
                return;
            }
            if (!cacheManager.pin(serverId, track.getId(), albumId, coverArtId)) {
                Log.w(TAG, "Unable to pin completed cover art for " + track.getId());
            }
        }
    }

    public static void removeCoverArtPinsForDownloads(
            Context context,
            List<com.eddyizm.tempus.model.Download> removedDownloads) {
        if (context == null || removedDownloads == null || removedDownloads.isEmpty()) {
            return;
        }

        List<com.eddyizm.tempus.model.Download> removalSnapshot = new ArrayList<>(removedDownloads);
        Set<String> removedIds = new HashSet<>();
        for (com.eddyizm.tempus.model.Download download : removalSnapshot) {
            if (download != null && !TextUtils.isEmpty(download.getId())) {
                removedIds.add(download.getId());
                synchronized (COVER_ART_OWNERSHIP_LOCK) {
                    removedCoverArtTracks.add(download.getId());
                }
            }
        }

        String serverId = Preferences.getServerId();
        if (serverId == null) {
            Log.w(TAG, "Unable to schedule removed cover art cleanup: no active server");
            return;
        }

        Context appContext = context.getApplicationContext();
        try {
            COVER_ART_EXECUTOR.execute(() ->
                    unpinRemovedDownloadedCoverArt(appContext, serverId, removalSnapshot, removedIds));
        } catch (RejectedExecutionException e) {
            Log.w(TAG, "Unable to schedule removed cover art cleanup", e);
        }
    }

    private static void unpinRemovedDownloadedCoverArt(
            Context context,
            String serverId,
            List<com.eddyizm.tempus.model.Download> removedDownloads,
            Set<String> removedIds) {
        CoverArtCacheManager cacheManager = CoverArtCacheManager.getInstance(context);
        cacheManager.removeDownloadOwnership(serverId, removedIds);
        Set<String> removedHashes = new HashSet<>();
        for (com.eddyizm.tempus.model.Download download : removedDownloads) {
            if (download == null) continue;
            removedHashes.addAll(cacheManager.resolveHashes(
                    serverId,
                    download.getId(),
                    download.getAlbumId(),
                    download.getCoverArtId()));
        }

        Set<String> remainingHashes = new HashSet<>();
        for (com.eddyizm.tempus.model.Download download : getDownloadRepository().getAllDownloads()) {
            if (removedIds.contains(download.getId())) continue;
            remainingHashes.addAll(cacheManager.resolveHashes(
                    serverId,
                    download.getId(),
                    download.getAlbumId(),
                    download.getCoverArtId()));
        }

        for (String hash : removedHashes) {
            cacheManager.unpinIfNoDownloadReferences(hash, remainingHashes.contains(hash));
        }
    }

    private static void unpinAllDownloadedCoverArt(Context context) {
        try {
            COVER_ART_EXECUTOR.execute(() -> {
                CoverArtCacheManager cacheManager = CoverArtCacheManager.getInstance(context);
                cacheManager.unpinAll();
            });
        } catch (RejectedExecutionException e) {
            Log.w(TAG, "Unable to schedule cover art cleanup after removing all downloads", e);
        }
    }

    public void registerCompletedDownload(Download download) {
        if (downloadIndex instanceof WritableDownloadIndex) {
            try {
                ((WritableDownloadIndex) downloadIndex).putDownload(download);
            } catch (IOException e) {
                Log.w(TAG, "Failed to persist download in index: " + download.request.id, e);
            }
        }
        if (downloads != null) {
            downloads.put(download.request.id, download);
        }
        requested.remove(download.request.id);
    }

    public static void removeRequestDownload(Download download) {
        deleteDatabase(download.request.id);
        downloads.remove(download.request.id);
        requested.remove(download.request.id);
    }

    public static void failRequestDownload(Download download) {
        if (download == null) return;
        getDownloadRepository().deleteFailed(download.request.id);
        downloads.remove(download.request.id);
        requested.remove(download.request.id);
    }

    public static void forgetRequest(Download download) {
        requested.remove(download.request.id);
    }

    private static DownloadRepository getDownloadRepository() {
        return new DownloadRepository();
    }

    private static void insertDatabase(com.eddyizm.tempus.model.Download download) {
        getDownloadRepository().insert(download);
    }

    private static void deleteDatabase(String id) {
        getDownloadRepository().delete(id);
    }

    private static void deleteAllDatabase() {
        getDownloadRepository().deleteAll();
    }

}