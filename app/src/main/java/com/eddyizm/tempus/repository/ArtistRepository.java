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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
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
                            
                            List<AlbumID3> albums = response.body().getSubsonicResponse().getArtist().getAlbums();
                            Log.d("ArtistSync", "Got albums directly: " + (albums != null ? albums.size() : 0));
                            
                            if (albums != null && !albums.isEmpty()) {
                                // Pass target artist id and name so we can filter compilation tracks
                                ArtistID3 artist = response.body().getSubsonicResponse().getArtist();
                                String targetName = artist != null ? artist.getName() : null;
                                fetchAllAlbumSongsWithCallback(albums, artistId, targetName, callback);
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

    private void fetchAllAlbumSongsWithCallback(List<AlbumID3> albums, String targetArtistId, String targetArtistName, ArtistSongsCallback callback) {
        if (albums == null || albums.isEmpty()) {
            Log.d("ArtistSync", "No albums to process");
            callback.onSongsCollected(new ArrayList<>());
            return;
        }

        List<List<Child>> songsPerAlbum = new ArrayList<>(Collections.nCopies(albums.size(), Collections.<Child>emptyList()));
        AtomicInteger remainingAlbums = new AtomicInteger(albums.size());
        AtomicBoolean anyFailed = new AtomicBoolean(false);
        Log.d("ArtistSync", "Processing " + albums.size() + " albums");

        for (int i = 0; i < albums.size(); i++) {
            final int albumIndex = i;
            AlbumID3 album = albums.get(i);
            Log.d("ArtistSync", "Getting tracks for album: " + album.getName());
            Consumer<List<Child>> onAlbumTracks = songs -> {
                Log.d("ArtistSync", "Got " + (songs != null ? songs.size() : 0) + " songs from album");
                if (songs != null) {
                    List<Child> filtered = new ArrayList<>();
                    for (Child song : songs) {
                        boolean keep = false;
                        if (song.getArtistId() != null && targetArtistId != null) {
                            keep = song.getArtistId().equals(targetArtistId);
                        }
                        if (!keep && song.getArtist() != null && targetArtistName != null) {
                            keep = song.getArtist().equalsIgnoreCase(targetArtistName);
                        }
                        if (keep) filtered.add(song);
                    }
                    songsPerAlbum.set(albumIndex, filtered);
                }
                
                int remaining = remainingAlbums.decrementAndGet();
                Log.d("ArtistSync", "Remaining albums: " + remaining);
                
                if (remaining == 0) {
                    List<Child> allSongs = new ArrayList<>();
                    for (List<Child> albumSongs : songsPerAlbum) allSongs.addAll(albumSongs);
                    Log.d("ArtistSync", "All albums processed. Total songs: " + allSongs.size());
                    if (anyFailed.get()) callback.onFailed(allSongs);
                    else callback.onSongsCollected(allSongs);
                }
            };
            albumRepository.getAlbumTracks(album.getId(), onAlbumTracks, () -> {
                Log.d("ArtistSync", "Failed to get tracks for album: " + album.getName());
                anyFailed.set(true);
                onAlbumTracks.accept(null);
            });
        }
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

                            fetchAllAlbumSongsWithCallback(albums.stream().limit(albumLimit).collect(Collectors.toList()), artist.getId(), artist.getName(), songs -> {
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
