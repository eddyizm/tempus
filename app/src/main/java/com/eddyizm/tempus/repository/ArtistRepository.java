package com.eddyizm.tempus.repository;

import androidx.annotation.NonNull;
import androidx.lifecycle.MutableLiveData;
import android.util.Log;

import com.eddyizm.tempus.App;
import com.eddyizm.tempus.interfaces.MediaCallback;
import com.eddyizm.tempus.subsonic.base.ApiResponse;
import com.eddyizm.tempus.subsonic.models.ArtistID3;
import com.eddyizm.tempus.subsonic.models.AlbumID3;
import com.eddyizm.tempus.subsonic.models.ArtistInfo2;
import com.eddyizm.tempus.subsonic.models.Child;
import com.eddyizm.tempus.subsonic.models.IndexID3;
import com.eddyizm.tempus.subsonic.models.ResponseStatus;
import com.eddyizm.tempus.util.Constants.SeedType;
import com.eddyizm.tempus.util.Preferences;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ArtistRepository {
    private final AlbumRepository albumRepository;

    public ArtistRepository() {
        this.albumRepository = new AlbumRepository();
    }

    public void getArtistAllSongs(String artistId, ArtistSongsCallback callback) {
        getArtistAllSongs(artistId, false, callback);
    }

    /**
     * Collects tracks from the artist's albums. By default only tracks credited to the
     * artist are kept. Collection/label artists can have albums whose tracks are credited
     * to other artists; screens that want those can enable the fallback.
     */
    public void getArtistAllSongs(String artistId,
                                  boolean includeAllAlbumTracksWhenNoOwnTracks,
                                  ArtistSongsCallback callback) {
        getArtistAllSongs(artistId, null, includeAllAlbumTracksWhenNoOwnTracks, callback);
    }

    /**
     * Collects all songs for an artist. When an active music-library filter is set, songs are
     * collected through folder-aware search3 paging; otherwise the album-walk path is used.
     */
    public void getArtistAllSongs(String artistId,
                                  String artistNameHint,
                                  boolean includeAllAlbumTracksWhenNoOwnTracks,
                                  ArtistSongsCallback callback) {
        Log.d("ArtistSync", "Getting albums for artist: " + artistId);

        // Get the artist info first, which contains the albums
        App.getSubsonicClientInstance(false)
                .getBrowsingClient()
                .getArtist(artistId)
                .enqueue(new Callback<ApiResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse> call, @NonNull Response<ApiResponse> response) {
                        if (response.isSuccessful() && response.body() != null &&
                            response.body().getSubsonicResponse().getArtist() != null) {

                            com.eddyizm.tempus.subsonic.models.ArtistWithAlbumsID3 artist = response.body().getSubsonicResponse().getArtist();
                            List<AlbumID3> albums = artist.getAlbums();
                            Log.d("ArtistSync", "Got albums directly: " + (albums != null ? albums.size() : 0));

                            String targetName = artist.getName() != null && !artist.getName().isEmpty()
                                    ? artist.getName()
                                    : artistNameHint;

                            if (isMusicFolderFilterActive()) {
                                collectArtistSongsBySearch(albums, artistId, targetName,
                                        includeAllAlbumTracksWhenNoOwnTracks, callback);
                                return;
                            }

                            if (albums != null && !albums.isEmpty()) {
                                fetchAllAlbumSongsWithCallback(albums, artistId, targetName,
                                        includeAllAlbumTracksWhenNoOwnTracks, callback);
                            } else {
                                Log.d("ArtistSync", "No albums found in artist response");
                                callback.onSongsCollected(new ArrayList<>());
                            }
                        } else {
                            Log.d("ArtistSync", "Failed to get artist info");
                            callback.onFailed(new ArrayList<>());
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse> call, @NonNull Throwable t) {
                        Log.d("ArtistSync", "Error getting artist info: " + t.getMessage());
                        callback.onFailed(new ArrayList<>());
                    }
                });
    }

    private static boolean isMusicFolderFilterActive() {
        String musicFolderId = Preferences.getActiveMusicFolderId();
        return musicFolderId != null && !musicFolderId.isEmpty();
    }

    /**
     * Folder-filtered collection. Uses search3 (which applies the active music folder) so only
     * songs from the selected library are returned.
     */
    private void collectArtistSongsBySearch(List<AlbumID3> albums,
                                            String targetArtistId,
                                            String targetArtistName,
                                            boolean includeAllAlbumTracksWhenNoOwnTracks,
                                            ArtistSongsCallback callback) {
        SearchingRepository searchingRepository = new SearchingRepository();
        String query = targetArtistName != null ? targetArtistName.trim() : "";

        if (!query.isEmpty()) {
            searchingRepository.collectSongPages(query, 500,
                    song -> isCreditedToArtist(song, targetArtistId, targetArtistName),
                    matches -> {
                        if (!matches.isEmpty() || !includeAllAlbumTracksWhenNoOwnTracks) {
                            callback.onSongsCollected(matches);
                            return;
                        }
                        collectFallbackArtistSongsBySearch(searchingRepository, albums, targetArtistId, targetArtistName, callback);
                    });
        } else {
            collectFallbackArtistSongsBySearch(searchingRepository, albums, targetArtistId, targetArtistName, callback);
        }
    }

    private void collectFallbackArtistSongsBySearch(SearchingRepository searchingRepository,
                                                    List<AlbumID3> albums,
                                                    String targetArtistId,
                                                    String targetArtistName,
                                                    ArtistSongsCallback callback) {
        Set<String> creditedAlbumIds = new HashSet<>();
        if (albums != null) {
            for (AlbumID3 album : albums) {
                if (album != null && album.getId() != null
                        && isCreditedToArtist(album, targetArtistId, targetArtistName)) {
                    creditedAlbumIds.add(album.getId());
                }
            }
        }

        if (creditedAlbumIds.isEmpty()) {
            callback.onSongsCollected(new ArrayList<>());
            return;
        }

        searchingRepository.collectSongPages("", 500,
                song -> song.getAlbumId() != null && creditedAlbumIds.contains(song.getAlbumId()),
                callback::onSongsCollected);
    }

    private void fetchAllAlbumSongsWithCallback(List<AlbumID3> albums,
                                                String targetArtistId,
                                                String targetArtistName,
                                                boolean includeAllAlbumTracksWhenNoOwnTracks,
                                                ArtistSongsCallback callback) {
        if (albums == null || albums.isEmpty()) {
            Log.d("ArtistSync", "No albums to process");
            callback.onSongsCollected(new ArrayList<>());
            return;
        }

        List<Child> matchingSongs = new ArrayList<>();
        List<Child> artistAlbumSongs = new ArrayList<>();
        AtomicInteger remainingAlbums = new AtomicInteger(albums.size());
        AtomicBoolean anyFailed = new AtomicBoolean(false);
        Log.d("ArtistSync", "Processing " + albums.size() + " albums");

        for (AlbumID3 album : albums) {
            Log.d("ArtistSync", "Getting tracks for album: " + album.getName());
            boolean albumIsByArtist = album != null
                    && isCreditedToArtist(album, targetArtistId, targetArtistName);
            Consumer<List<Child>> onAlbumTracks = songs -> {
                Log.d("ArtistSync", "Got " + (songs != null ? songs.size() : 0) + " songs from album");
                if (songs != null) {
                    for (Child song : songs) {
                        if (isCreditedToArtist(song, targetArtistId, targetArtistName)) {
                            matchingSongs.add(song);
                        }
                        // Only albums credited to this artist may supply the compilation fallback.
                        if (albumIsByArtist) {
                            artistAlbumSongs.add(song);
                        }
                    }
                }

                int remaining = remainingAlbums.decrementAndGet();
                Log.d("ArtistSync", "Remaining albums: " + remaining);

                if (remaining == 0) {
                    List<Child> result = chooseArtistSongs(matchingSongs, artistAlbumSongs,
                            includeAllAlbumTracksWhenNoOwnTracks);
                    Log.d("ArtistSync", "All albums processed. Total songs: " + result.size());
                    if (anyFailed.get()) callback.onFailed(result);
                    else callback.onSongsCollected(result);
                }
            };
            albumRepository.getAlbumTracks(album.getId(), onAlbumTracks, () -> {
                Log.d("ArtistSync", "Failed to get tracks for album: " + album.getName());
                anyFailed.set(true);
                onAlbumTracks.accept(null);
            });
        }
    }

    private static boolean isCreditedToArtist(Child song, String targetArtistId, String targetArtistName) {
        if (song.getArtistId() != null && targetArtistId != null
                && song.getArtistId().equals(targetArtistId)) {
            return true;
        }
        return song.getArtist() != null && targetArtistName != null
                && song.getArtist().equalsIgnoreCase(targetArtistName);
    }

    /** Package-private so the compilation fallback can be tested without a server. */
    static boolean isCreditedToArtist(AlbumID3 album, String targetArtistId, String targetArtistName) {
        if (album.getArtistId() != null && targetArtistId != null
                && album.getArtistId().equals(targetArtistId)) {
            return true;
        }
        return album.getArtist() != null && targetArtistName != null
                && album.getArtist().equalsIgnoreCase(targetArtistName);
    }

    /** Package-private so the compilation fallback can be tested without a server. */
    static List<Child> chooseArtistSongs(List<Child> matchingSongs,
                                         List<Child> fallbackAlbumSongs,
                                         boolean includeAllWhenNoMatch) {
        if (includeAllWhenNoMatch && (matchingSongs == null || matchingSongs.isEmpty())) {
            return fallbackAlbumSongs != null ? fallbackAlbumSongs : new ArrayList<>();
        }
        return matchingSongs != null ? matchingSongs : new ArrayList<>();
    }

    public interface ArtistSongsCallback {
        void onSongsCollected(List<Child> songs);

        /** The artist or one of its albums could not be loaded; songs holds what was. By default reported as collected. */
        default void onFailed(List<Child> songs) {
            onSongsCollected(songs);
        }
    }

    /**
     * Returns a LiveData that emits all tracks for the given artist once collected.
     * Internally reuses {@link #getArtistAllSongs(String, ArtistSongsCallback)} for its
     * batched album-track fetching. Uses postValue because the callback fires off-main-thread.
     */
    public androidx.lifecycle.LiveData<List<Child>> getArtistAllTracksLive(String artistId) {
        androidx.lifecycle.MutableLiveData<List<Child>> result = new androidx.lifecycle.MutableLiveData<>();
        getArtistAllSongs(artistId, result::postValue);
        return result;
    }

    public MutableLiveData<List<ArtistID3>> getStarredArtists(boolean random, int size) {
        MutableLiveData<List<ArtistID3>> starredArtists = new MutableLiveData<>(new ArrayList<>());

        App.getSubsonicClientInstance(false)
                .getAlbumSongListClient()
                .getStarred2()
                .enqueue(new Callback<ApiResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse> call, @NonNull Response<ApiResponse> response) {
                        if (response.isSuccessful() && response.body() != null && response.body().getSubsonicResponse().getStarred2() != null) {
                            List<ArtistID3> artists = response.body().getSubsonicResponse().getStarred2().getArtists();

                            if (artists != null) {
                                if (!random) {
                                    getArtistInfo(artists, starredArtists);
                                } else {
                                    Collections.shuffle(artists);
                                    getArtistInfo(artists.subList(0, Math.min(size, artists.size())), starredArtists);
                                }
                            }
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse> call, @NonNull Throwable t) {

                    }
                });

        return starredArtists;
    }

    public void getStarredArtistList(Consumer<List<ArtistID3>> onResult) {
        App.getSubsonicClientInstance(false)
                .getAlbumSongListClient()
                .getStarred2()
                .enqueue(new Callback<ApiResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse> call, @NonNull Response<ApiResponse> response) {
                        if (response.isSuccessful() && response.body() != null && response.body().getSubsonicResponse() != null
                                && response.body().getSubsonicResponse().getStarred2() != null) {
                            List<ArtistID3> artists = response.body().getSubsonicResponse().getStarred2().getArtists();
                            onResult.accept(artists != null ? artists : new ArrayList<>());
                        } else {
                            onResult.accept(null);
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse> call, @NonNull Throwable t) {
                        onResult.accept(null);
                    }
                });
    }

    public MutableLiveData<List<ArtistID3>> getArtists(boolean random, int size) {
        MutableLiveData<List<ArtistID3>> listLiveArtists = new MutableLiveData<>();

        App.getSubsonicClientInstance(false)
                .getBrowsingClient()
                .getArtists()
                .enqueue(new Callback<ApiResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse> call, @NonNull Response<ApiResponse> response) {
                        if (response.isSuccessful() && response.body() != null) {
                            List<ArtistID3> artists = new ArrayList<>();

                            if(response.body().getSubsonicResponse().getArtists() != null && response.body().getSubsonicResponse().getArtists().getIndices() != null) {
                                for (IndexID3 index : response.body().getSubsonicResponse().getArtists().getIndices()) {
                                    if(index.getArtists() != null) {
                                        artists.addAll(index.getArtists());
                                    }
                                }
                            }

                            if (random) {
                                Collections.shuffle(artists);
                                getArtistInfo(artists.subList(0, artists.size() / size > 0 ? size : artists.size()), listLiveArtists);
                            } else {
                                listLiveArtists.setValue(artists);
                            }
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse> call, @NonNull Throwable t) {
                    }
                });

        return listLiveArtists;
    }

    /*
     * Method that returns essential artist information (cover, album number, etc.)
     */
    public void getArtistInfo(List<ArtistID3> artists, MutableLiveData<List<ArtistID3>> list) {
        List<ArtistID3> liveArtists = list.getValue();
        if (liveArtists == null) liveArtists = new ArrayList<>();
        list.setValue(liveArtists);

        for (ArtistID3 artist : artists) {
            App.getSubsonicClientInstance(false)
                    .getBrowsingClient()
                    .getArtist(artist.getId())
                    .enqueue(new Callback<ApiResponse>() {
                        @Override
                        public void onResponse(@NonNull Call<ApiResponse> call, @NonNull Response<ApiResponse> response) {
                            if (response.isSuccessful() && response.body() != null && response.body().getSubsonicResponse().getArtist() != null) {
                                addToMutableLiveData(list, response.body().getSubsonicResponse().getArtist());
                            }
                        }

                        @Override
                        public void onFailure(@NonNull Call<ApiResponse> call, @NonNull Throwable t) {

                        }
                    });
        }
    }

    public MutableLiveData<ArtistID3> getArtistInfo(String id) {
        MutableLiveData<ArtistID3> artist = new MutableLiveData<>();

        App.getSubsonicClientInstance(false)
                .getBrowsingClient()
                .getArtist(id)
                .enqueue(new Callback<ApiResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse> call, @NonNull Response<ApiResponse> response) {
                        ApiResponse apiResponse = response.body();
                        if (response.isSuccessful() && apiResponse != null && apiResponse.getSubsonicResponse() != null) {
                            var subsonicResponse = apiResponse.getSubsonicResponse();
                            ArtistID3 result = subsonicResponse.getArtist();
                            if (ResponseStatus.OK.equals(subsonicResponse.getStatus()) && result != null) {
                                artist.setValue(result);
                            } else {
                                artist.setValue(null);
                            }
                        } else {
                            artist.setValue(null);
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse> call, @NonNull Throwable t) {
                        artist.setValue(null);
                    }
                });

        return artist;
    }

    public MutableLiveData<ArtistInfo2> getArtistFullInfo(String id) {
        MutableLiveData<ArtistInfo2> artistFullInfo = new MutableLiveData<>(null);

        App.getSubsonicClientInstance(false)
                .getBrowsingClient()
                .getArtistInfo2(id)
                .enqueue(new Callback<ApiResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse> call, @NonNull Response<ApiResponse> response) {
                        if (response.isSuccessful() && response.body() != null && response.body().getSubsonicResponse().getArtistInfo2() != null) {
                            artistFullInfo.setValue(response.body().getSubsonicResponse().getArtistInfo2());
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse> call, @NonNull Throwable t) {

                    }
                });

        return artistFullInfo;
    }

    public void setRating(String id, int rating) {
        App.getSubsonicClientInstance(false)
                .getMediaAnnotationClient()
                .setRating(id, rating)
                .enqueue(new Callback<ApiResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse> call, @NonNull Response<ApiResponse> response) {

                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse> call, @NonNull Throwable t) {

                    }
                });
    }

    public MutableLiveData<ArtistID3> getArtist(String id) {
        MutableLiveData<ArtistID3> artist = new MutableLiveData<>();

        App.getSubsonicClientInstance(false)
                .getBrowsingClient()
                .getArtist(id)
                .enqueue(new Callback<ApiResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse> call, @NonNull Response<ApiResponse> response) {
                        if (response.isSuccessful() && response.body() != null && response.body().getSubsonicResponse().getArtist() != null) {
                            artist.setValue(response.body().getSubsonicResponse().getArtist());
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse> call, @NonNull Throwable t) {

                    }
                });

        return artist;
    }

    public MutableLiveData<List<Child>> getInstantMix(ArtistID3 artist, int count) {
        // Delegate to the centralized SongRepository
        return new SongRepository().getInstantMix(artist.getId(), SeedType.ARTIST, count);
    }

    public MutableLiveData<List<Child>> getRandomSong(ArtistID3 artist, int count) {
        MutableLiveData<List<Child>> randomSongs = new MutableLiveData<>();

        App.getSubsonicClientInstance(false)
                .getBrowsingClient()
                .getArtist(artist.getId())
                .enqueue(new Callback<ApiResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse> call, @NonNull Response<ApiResponse> response) {
                        if (response.isSuccessful() && response.body() != null &&
                                response.body().getSubsonicResponse().getArtist() != null &&
                                response.body().getSubsonicResponse().getArtist().getAlbums() != null) {

                            List<AlbumID3> albums = response.body().getSubsonicResponse().getArtist().getAlbums();
                            Log.d("ArtistRepository", "Got albums directly: " + albums.size());
                            if (albums.isEmpty()) {
                                Log.d("ArtistRepository", "No albums found in artist response");
                                return;
                            }

                            Collections.shuffle(albums);
                            int[] counts = albums.stream().mapToInt(AlbumID3::getSongCount).toArray();
                            Arrays.parallelPrefix(counts, Integer::sum);
                            int albumLimit = 0;
                            int multiplier = 4; // get more than the limit so we can shuffle them
                            while (albumLimit < albums.size() && counts[albumLimit] < count * multiplier)
                                albumLimit++;
                            Log.d("ArtistRepository", String.format("Retaining %d/%d albums", albumLimit, albums.size()));

                            fetchAllAlbumSongsWithCallback(albums.stream().limit(albumLimit).collect(Collectors.toList()), artist.getId(), artist.getName(), false, songs -> {
                                Collections.shuffle(songs);
                                randomSongs.setValue(songs.stream().limit(count).collect(Collectors.toList()));
                            });
                        } else {
                            Log.d("ArtistRepository", "Failed to get artist info");
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse> call, @NonNull Throwable t) {
                        Log.d("ArtistRepository", "Error getting artist info: " + t.getMessage());
                    }
                });

        return randomSongs;
    }

    public MutableLiveData<List<Child>> getTopSongs(String artistName, int count) {
        MutableLiveData<List<Child>> topSongs = new MutableLiveData<>(new ArrayList<>());

        App.getSubsonicClientInstance(false)
                .getBrowsingClient()
                .getTopSongs(artistName, count)
                .enqueue(new Callback<ApiResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse> call,
                                           @NonNull Response<ApiResponse> response) {
                        List<Child> fetched = null;
                        if (response.isSuccessful()
                                && response.body() != null
                                && response.body().getSubsonicResponse() != null
                                && response.body().getSubsonicResponse().getTopSongs() != null) {
                            fetched = response.body()
                                    .getSubsonicResponse()
                                    .getTopSongs()
                                    .getSongs();
                        }
                        topSongs.setValue(fetched != null ? fetched : new ArrayList<>());
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse> call,
                                          @NonNull Throwable t) {
                        topSongs.setValue(new ArrayList<>());
                    }
                });

        return topSongs;
    }

    /**
     * Callback-based variant with a guaranteed completion signal, including failures.
     */
    public void fetchTopSongs(String artistName, int count, Consumer<List<Child>> callback) {
        App.getSubsonicClientInstance(false)
                .getBrowsingClient()
                .getTopSongs(artistName, count)
                .enqueue(new Callback<ApiResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse> call,
                                           @NonNull Response<ApiResponse> response) {
                        List<Child> fetched = null;
                        if (response.isSuccessful()
                                && response.body() != null
                                && response.body().getSubsonicResponse() != null
                                && response.body().getSubsonicResponse().getTopSongs() != null) {
                            fetched = response.body()
                                    .getSubsonicResponse()
                                    .getTopSongs()
                                    .getSongs();
                        }
                        callback.accept(fetched != null ? fetched : new ArrayList<>());
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse> call,
                                          @NonNull Throwable t) {
                        callback.accept(new ArrayList<>());
                    }
                });
    }

    private void addToMutableLiveData(MutableLiveData<List<ArtistID3>> liveData, ArtistID3 artist) {
        List<ArtistID3> liveArtists = liveData.getValue();
        if (liveArtists != null) liveArtists.add(artist);
        liveData.setValue(liveArtists);
    }
}
