package com.eddyizm.tempus.util;

import android.net.Uri;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

import androidx.annotation.OptIn;
import androidx.documentfile.provider.DocumentFile;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.media3.common.util.UnstableApi;

import com.eddyizm.tempus.App;
import com.eddyizm.tempus.model.Download;
import com.eddyizm.tempus.repository.DownloadRepository;
import com.eddyizm.tempus.service.DownloaderManager;
import com.eddyizm.tempus.subsonic.models.Child;
import com.eddyizm.tempus.subsonic.models.PodcastEpisode;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ExternalAudioReader {

    private static final String TAG = "ExternalAudioReader";
    private static final Map<String, DocumentFile> cache = new ConcurrentHashMap<>();
    private static final Object LOCK = new Object();
    private static final ExecutorService REFRESH_EXECUTOR = Executors.newSingleThreadExecutor();
    private static final MutableLiveData<Long> refreshEvents = new MutableLiveData<>();

    private static volatile String cachedDirUri;
    private static volatile boolean refreshInProgress = false;
    private static volatile boolean refreshQueued = false;

    private static String sanitizeFileName(String name) {
        String sanitized = name.replaceAll("[\\/:*?\\\"<>|]", "_");
        sanitized = sanitized.replaceAll("\\s+", " ").trim();
        return sanitized;
    }

    private static String normalizeForComparison(String name) {
        String s = sanitizeFileName(name);
        s = Normalizer.normalize(s, Normalizer.Form.NFKD);
        s = s.replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
        return s.toLowerCase(Locale.ROOT);
    }

    public static void ensureCache() {
        String uriString = Preferences.getDownloadDirectoryUri();
        if (uriString == null) {
            synchronized (LOCK) {
                cache.clear();
                cachedDirUri = null;
            }
            ExternalDownloadMetadataStore.clear();
            return;
        }

        if (uriString.equals(cachedDirUri)) {
            return;
        }

        boolean runSynchronously = false;
        synchronized (LOCK) {
            if (refreshInProgress) {
                return;
            }

            if (Looper.myLooper() == Looper.getMainLooper()) {
                scheduleRefreshLocked();
                return;
            }

            refreshInProgress = true;
            runSynchronously = true;
        }

        if (runSynchronously) {
            try {
                rebuildCache();
            } finally {
                onRefreshFinished();
            }
        }
    }

    public static void refreshCache() {
        refreshCacheAsync();
    }

    public static void refreshCacheAsync() {
        synchronized (LOCK) {
            cachedDirUri = null;
            cache.clear();
        }
        requestRefresh();
    }

    public static LiveData<Long> getRefreshEvents() {
        return refreshEvents;
    }

    private static String buildKey(String artist, String title, String album) {
        String name = artist != null && !artist.isEmpty() ? artist + " - " + title : title;
        if (album != null && !album.isEmpty()) name += " (" + album + ")";
        return normalizeForComparison(name);
    }

    private static Uri findUri(String artist, String title, String album) {
        ensureCache();
        if (cachedDirUri == null) return null;

        DocumentFile file = cache.get(buildKey(artist, title, album));
        return file != null && file.exists() ? file.getUri() : null;
    }

    public static Uri getUri(Child media) {
        return findUri(media.getArtist(), media.getTitle(), media.getAlbum());
    }

    public static Uri getUri(PodcastEpisode episode) {
        return findUri(episode.getArtist(), episode.getTitle(), episode.getAlbum());
    }

    public static void recordDownloadedFileSize(Child media, long size) {
        if (media == null || size <= 0) return;

        String title = media.getTitle() != null ? media.getTitle() : media.getId();
        ExternalDownloadMetadataStore.recordSize(
                buildKey(media.getArtist(), title, media.getAlbum()),
                size
        );
    }

    public static synchronized void removeMetadata(Child media) {
        if (media == null) {
            return;
        }

        String key = buildKey(media.getArtist(), media.getTitle(), media.getAlbum());
        cache.remove(key);
        ExternalDownloadMetadataStore.remove(key);
    }

    public static boolean delete(Child media) {
        if (media == null) return false;
        return deleteAll(Collections.singletonList(media)) > 0;
    }

    /** Deletes SAF downloads for [mediaList], removes their DB rows, and unpins orphaned covers. */
    @OptIn(markerClass = UnstableApi.class)
    public static int deleteAll(Collection<? extends Child> mediaList) {
        if (mediaList == null || mediaList.isEmpty()) return 0;
        ensureCache();

        DownloadRepository repository = new DownloadRepository();
        List<Download> removed = new ArrayList<>();
        for (Child media : mediaList) {
            if (media == null) continue;
            String key = buildKey(media.getArtist(), media.getTitle(), media.getAlbum());
            DocumentFile file = cache.get(key);
            boolean fileExists = file != null && file.exists();
            if (fileExists && !file.delete()) {
                Log.w(TAG, "Failed to delete SAF download for " + media.getId());
                continue;
            }
            if (!fileExists) continue;

            cache.remove(key);
            ExternalDownloadMetadataStore.remove(key);
            repository.deleteExternalDownload(media.getId());
            removed.add(media instanceof Download ? (Download) media : new Download(media));
        }

        if (removed.isEmpty()) return 0;

        DownloaderManager.removeCoverArtPinsForDownloads(App.getContext(), removed);
        MappingUtil.invalidateCachedDownloads();
        refreshCacheAsync();
        return removed.size();
    }

    private static void requestRefresh() {
        synchronized (LOCK) {
            scheduleRefreshLocked();
        }
    }

    private static void scheduleRefreshLocked() {
        if (refreshInProgress) {
            refreshQueued = true;
            return;
        }

        refreshInProgress = true;
        REFRESH_EXECUTOR.execute(() -> {
            try {
                rebuildCache();
            } finally {
                onRefreshFinished();
            }
        });
    }

    private static void rebuildCache() {
        String uriString = Preferences.getDownloadDirectoryUri();
        if (uriString == null) {
            synchronized (LOCK) {
                cache.clear();
                cachedDirUri = null;
            }
            ExternalDownloadMetadataStore.clear();
            return;
        }

        DocumentFile directory = DocumentFile.fromTreeUri(App.getContext(), Uri.parse(uriString));
        Map<String, Long> expectedSizes = ExternalDownloadMetadataStore.snapshot();
        Set<String> verifiedKeys = new HashSet<>();
        Map<String, DocumentFile> newEntries = new HashMap<>();

        if (directory != null && directory.canRead()) {
            for (DocumentFile file : directory.listFiles()) {
                if (file == null || file.isDirectory()) continue;
                String existing = file.getName();
                if (existing == null) continue;

                String base = existing.replaceFirst("\\.[^\\.]+$", "");
                String key = normalizeForComparison(base);
                Long expected = expectedSizes.get(key);
                long actualLength = file.length();

                if (expected != null && expected > 0 && actualLength == expected) {
                    newEntries.put(key, file);
                    verifiedKeys.add(key);
                } else {
                    ExternalDownloadMetadataStore.remove(key);
                }
            }
        }

        if (!expectedSizes.isEmpty()) {
            if (verifiedKeys.isEmpty()) {
                ExternalDownloadMetadataStore.clear();
            } else {
                for (String key : expectedSizes.keySet()) {
                    if (!verifiedKeys.contains(key)) {
                        ExternalDownloadMetadataStore.remove(key);
                    }
                }
            }
        }

        synchronized (LOCK) {
            cache.clear();
            cache.putAll(newEntries);
            cachedDirUri = uriString;
        }
    }

    private static void onRefreshFinished() {
        boolean runAgain;
        synchronized (LOCK) {
            refreshInProgress = false;
            runAgain = refreshQueued;
            refreshQueued = false;
        }

        refreshEvents.postValue(SystemClock.elapsedRealtime());

        if (runAgain) {
            requestRefresh();
        }
    }
}