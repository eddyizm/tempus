package com.eddyizm.tempus.repository;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.eddyizm.tempus.App;
import com.eddyizm.tempus.database.AppDatabase;
import com.eddyizm.tempus.database.dao.QueueDao;
import com.eddyizm.tempus.model.Queue;
import com.eddyizm.tempus.subsonic.api.bookmarks.BookmarksClient;
import com.eddyizm.tempus.subsonic.base.ApiResponse;
import com.eddyizm.tempus.subsonic.models.Child;
import com.eddyizm.tempus.subsonic.models.Bookmark;
import com.eddyizm.tempus.subsonic.models.PlayQueue;
import com.eddyizm.tempus.util.Preferences;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class QueueRepository {
    private static final String TAG = "QueueRepository";
    private static final ExecutorService dbExecutor = Executors.newSingleThreadExecutor();
    private static final AtomicLong latestSave = new AtomicLong();

    private final QueueDao queueDao = AppDatabase.getInstance().queueDao();

    public LiveData<List<Queue>> getLiveQueue() {
        return queueDao.getAll();
    }

    public List<Child> getMedia() {
        List<Child> media = new ArrayList<>();

        GetMediaThreadSafe getMedia = new GetMediaThreadSafe(queueDao);
        Thread thread = new Thread(getMedia);
        thread.start();

        try {
            thread.join();
            media = getMedia.getMedia().stream()
                    .map(Child.class::cast)
                    .collect(Collectors.toList());

        } catch (InterruptedException e) {
            e.printStackTrace();
        }

        return media;
    }

    public MutableLiveData<PlayQueue> getPlayQueue() {
        MutableLiveData<PlayQueue> playQueue = new MutableLiveData<>();

        Log.d(TAG, "Getting play queue from server...");

        App.getSubsonicClientInstance(false)
                .getBookmarksClient()
                .getPlayQueue()
                .enqueue(new Callback<ApiResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse> call, @NonNull Response<ApiResponse> response) {
                        if (response.isSuccessful() && response.body() != null
                                && response.body().getSubsonicResponse() != null
                                && response.body().getSubsonicResponse().getPlayQueue() != null) {
                            PlayQueue serverQueue = response.body().getSubsonicResponse().getPlayQueue();
                            Log.d(TAG, "Server returned play queue with " +
                                    (serverQueue.getEntries() != null ? serverQueue.getEntries().size() : 0) + " items");
                            playQueue.setValue(serverQueue);
                        } else {
                            Log.d(TAG, "Server returned no play queue");
                            playQueue.setValue(null);
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse> call, @NonNull Throwable t) {
                        Log.e(TAG, "Failed to get play queue", t);
                        playQueue.setValue(null);
                    }
                });

        return playQueue;
    }

    public void savePlayQueue(List<String> ids, String current, long position) {
        Log.d(TAG, "Saving play queue to server - Items: " + ids.size() + ", Current: " + current);

        long save = latestSave.incrementAndGet();
        BookmarksClient bookmarksClient = App.getSubsonicClientInstance(false).getBookmarksClient();
        bookmarksClient.savePlayQueue(ids, current, position)
                .enqueue(new Callback<ApiResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse> call, @NonNull Response<ApiResponse> response) {
                        if (response.isSuccessful()) {
                            Log.d(TAG, "Play queue saved successfully");
                        } else if ("POST".equals(call.request().method()) && save == latestSave.get()) {
                            Log.d(TAG, "Play queue POST failed with code " + response.code() + ", saving with GET");
                            bookmarksClient.savePlayQueueGet(ids, current, position).enqueue(this);
                        } else {
                            Log.d(TAG, "Play queue save failed with code: " + response.code());
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse> call, @NonNull Throwable t) {
                        if ("POST".equals(call.request().method()) && save == latestSave.get()) {
                            Log.w(TAG, "Play queue POST failed, saving with GET", t);
                            bookmarksClient.savePlayQueueGet(ids, current, position).enqueue(this);
                        } else {
                            Log.e(TAG, "Play queue save failed", t);
                        }
                    }
                });
    }

    /**
     * Reads the current queue on the DB executor and pushes it (with the given
     * current song + position) to the server. Used for the automatic saves (pause, track
     * change, seek and the playback timer) so the resume point is always current without a UI
     * button press.
     * <p>
     * Nothing is sent when the current item is not part of the local queue. Radio and podcasts
     * played from the Podcast tab or a channel page do not update the local queue, so saving
     * would pair the old song list with the station or episode as the current item.
     */
    public void savePlayQueueToServer(String current, long position) {
        if (!Preferences.isSyncronizationEnabled()) return;
        dbExecutor.execute(() -> {
            List<String> ids = queueDao.getAllSimple().stream()
                    .map(Queue::getId)
                    .collect(Collectors.toList());
            if (!ids.contains(current)) {
                Log.d(TAG, "Skipping queue save, current item is not in the queue: " + current);
                return;
            }
            savePlayQueue(ids, current, position);
        });
    }

    /**
     * Creates/updates a server-side bookmark for a song (Navidrome/Subsonic). This is the
     * cross-device "continue listening" source; the local Preferences store is the fast cache.
     */
    public void createServerBookmark(String id, long positionMs) {
        // Skip trivial positions (a barely-started track isn't "in progress").
        if (id == null || positionMs <= 5000L) return;
        App.getSubsonicClientInstance(false)
                .getBookmarksClient()
                .createBookmark(id, positionMs)
                .enqueue(new Callback<ApiResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse> call, @NonNull Response<ApiResponse> response) {
                        String status = "unknown";
                        String error = "";
                        if (response.body() != null && response.body().getSubsonicResponse() != null) {
                            status = String.valueOf(response.body().getSubsonicResponse().getStatus());
                            if (response.body().getSubsonicResponse().getError() != null) {
                                error = response.body().getSubsonicResponse().getError().getMessage();
                            }
                        }
                        if (!response.isSuccessful() || !"ok".equals(status)) {
                            Log.w(TAG, "createBookmark id=" + id + " pos=" + positionMs
                                    + " -> HTTP " + response.code() + " subsonicStatus=" + status + " " + error);
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse> call, @NonNull Throwable t) {
                        Log.e(TAG, "createBookmark id=" + id + " pos=" + positionMs + " failed", t);
                    }
                });
    }

    /**
     * Removes the server bookmark for a song (used when a track plays to completion, so a fully
     * finished song no longer appears in "Continue listening"). Clears the local resume point too.
     */
    public void deleteServerBookmark(String id) {
        if (id == null) return;
        Preferences.clearResumePoint(id);
        App.getSubsonicClientInstance(false)
                .getBookmarksClient()
                .deleteBookmark(id)
                .enqueue(new Callback<ApiResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse> call, @NonNull Response<ApiResponse> response) {
                        if (!response.isSuccessful()) {
                            Log.w(TAG, "deleteBookmark failed with code: " + response.code());
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse> call, @NonNull Throwable t) {
                        Log.e(TAG, "deleteBookmark failed", t);
                    }
                });
    }

    /**
     * Reads all server bookmarks and merges them into the durable local store (source for the
     * Continue listening overview). Cross-device bookmarks appear because the server is authoritative.
     * Runs [onSynced] (if given) on the main thread after the merge.
     */
    public void syncBookmarksFromServer(@Nullable Runnable onSynced) {
        App.getSubsonicClientInstance(false)
                .getBookmarksClient()
                .getBookmarks()
                .enqueue(new Callback<ApiResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse> call, @NonNull Response<ApiResponse> response) {
                        if (response.isSuccessful() && response.body() != null
                                && response.body().getSubsonicResponse() != null) {
                            List<Bookmark> bookmarks = response.body().getSubsonicResponse().getBookmarks() != null
                                    ? response.body().getSubsonicResponse().getBookmarks().getBookmarks()
                                    : null;
                            if (bookmarks != null) {
                                Map<String, Preferences.ResumePoint> merged = new HashMap<>();
                                for (Bookmark bm : bookmarks) {
                                    Child entry = bm.getEntry();
                                    if (entry == null || entry.getId() == null || bm.getPosition() <= 0L) continue;
                                    long ts = bm.getChanged() != null ? bm.getChanged().getTime() : System.currentTimeMillis();
                                    merged.put(entry.getId(), new Preferences.ResumePoint(
                                            entry.getId(),
                                            bm.getPosition(),
                                            entry.getTitle(),
                                            entry.getAlbum(),
                                            entry.getArtist(),
                                            entry.getAlbumId(),
                                            entry.getCoverArtId(),
                                            entry.getType(),
                                            ts
                                    ));
                                }
                                Preferences.saveResumePoints(merged);
                            }
                        }
                        if (onSynced != null) {
                            new Handler(Looper.getMainLooper()).post(onSynced);
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse> call, @NonNull Throwable t) {
                        Log.e(TAG, "syncBookmarks failed", t);
                        if (onSynced != null) {
                            new Handler(Looper.getMainLooper()).post(onSynced);
                        }
                    }
                });
    }

    public void insert(Child media, boolean reset, int afterIndex) {
        dbExecutor.execute(() -> {
            List<Queue> mediaList = new ArrayList<>();
            int insertionIndex = afterIndex;

            if (!reset) {
                mediaList = queueDao.getAllSimple();
            } else {
                insertionIndex = 0;
            }

            if (insertionIndex < 0) {
                insertionIndex = 0;
            } else if (insertionIndex > mediaList.size()) {
                insertionIndex = mediaList.size();
            }

            Queue queueItem = new Queue(media);
            mediaList.add(insertionIndex, queueItem);

            for (int i = 0; i < mediaList.size(); i++) {
                mediaList.get(i).setTrackOrder(i);
            }

            queueDao.replaceQueue(mediaList);
        });
    }

    private boolean isMediaInQueue(List<Queue> queue, Child media) {
        if (queue == null || media == null) return false;
        return queue.stream().anyMatch(queueItem ->
                queueItem != null && media.getId() != null &&
                        queueItem.getId().equals(media.getId())
        );
    }

    public void insertAll(List<Child> toAdd, boolean reset, int afterIndex) {
        dbExecutor.execute(() -> {
            List<Queue> media = new ArrayList<>();
            int insertionIndex = afterIndex;

            if (!reset) {
                media = queueDao.getAllSimple();
            } else {
                insertionIndex = 0;
            }

            if (insertionIndex < 0) {
                insertionIndex = 0;
            } else if (insertionIndex > media.size()) {
                insertionIndex = media.size();
            }

            final List<Queue> finalMedia = media;
            List<Child> toAddCopy = new ArrayList<>(toAdd);
            List<Child> filteredToAdd = toAddCopy.stream()
                    .filter(child -> !isMediaInQueue(finalMedia, child))
                    .collect(Collectors.toList());

            for (int i = 0; i < filteredToAdd.size(); i++) {
                int idx = insertionIndex + i;
                Queue queueItem = new Queue(filteredToAdd.get(i));
                finalMedia.add(idx, queueItem);
            }

            for (int i = 0; i < finalMedia.size(); i++) {
                finalMedia.get(i).setTrackOrder(i);
            }

            queueDao.replaceQueue(finalMedia);
        });
    }

    public void delete(int position) {
        dbExecutor.execute(() -> queueDao.delete(position));
    }

    public void deleteAll() {
        dbExecutor.execute(queueDao::deleteAll);
    }

    public int count() {
        int count = 0;

        CountThreadSafe countThread = new CountThreadSafe(queueDao);
        Thread thread = new Thread(countThread);
        thread.start();

        try {
            thread.join();
            count = countThread.getCount();
        } catch (InterruptedException e) {
            e.printStackTrace();
        }

        return count;
    }

    public void setLastPlayedTimestamp(String id) {
        dbExecutor.execute(() -> queueDao.setLastPlay(id, System.currentTimeMillis()));
    }

    /**
     * Marks a song as the one to come back to, and stores how far into it playback had got.
     * This write moves both columns together, so a pause cannot leave the pointer on one row
     * and the position on another. setLastPlayedTimestamp moves last_play on its own, so a
     * song reached by a track change can still carry a position from an earlier pause.
     */
    public void setResumePoint(String id, long positionMs) {
        // Update the queue row for the launch-restore path which reads it back from the DB.
        // (MediaManager.setResumePoint also writes the durable per-song store with metadata.)
        dbExecutor.execute(() -> queueDao.setResumePoint(id, System.currentTimeMillis(), positionMs));
    }

    public Queue getLastPlayedMedia() {
        GetLastPlayedMediaThreadSafe getLastPlayedMediaThreadSafe = new GetLastPlayedMediaThreadSafe(queueDao);
        Thread thread = new Thread(getLastPlayedMediaThreadSafe);
        thread.start();

        try {
            thread.join();
            return getLastPlayedMediaThreadSafe.getQueueItem();
        } catch (InterruptedException e) {
            e.printStackTrace();
            return null;
        }
    }

    private static class GetMediaThreadSafe implements Runnable {
        private final QueueDao queueDao;
        private List<Queue> media;

        public GetMediaThreadSafe(QueueDao queueDao) {
            this.queueDao = queueDao;
        }

        @Override
        public void run() {
            media = queueDao.getAllSimple();
        }

        public List<Queue> getMedia() {
            return media;
        }
    }

    private static class CountThreadSafe implements Runnable {
        private final QueueDao queueDao;
        private int count = 0;

        public CountThreadSafe(QueueDao queueDao) {
            this.queueDao = queueDao;
        }

        @Override
        public void run() {
            count = queueDao.count();
        }

        public int getCount() {
            return count;
        }
    }

    private static class GetLastPlayedMediaThreadSafe implements Runnable {
        private final QueueDao queueDao;
        private Queue lastMediaPlayed;

        public GetLastPlayedMediaThreadSafe(QueueDao queueDao) {
            this.queueDao = queueDao;
        }

        @Override
        public void run() {
            lastMediaPlayed = queueDao.getLastPlayed();
        }

        public Queue getQueueItem() {
            return lastMediaPlayed;
        }
    }

    public void deleteRange(int fromIndex, int toIndex) {
        dbExecutor.execute(() -> {
            List<Queue> media = queueDao.getAllSimple();
            if (fromIndex < 0 || toIndex > media.size() || fromIndex >= toIndex) return;
            media.subList(fromIndex, toIndex).clear();
            for (int i = 0; i < media.size(); i++) {
                media.get(i).setTrackOrder(i);
            }
            queueDao.replaceQueue(media);
        });
    }
}