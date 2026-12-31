package com.eddyizm.tempus.viewmodel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.app.Application;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.MutableLiveData;

import com.eddyizm.tempus.repository.PlaylistRepository;
import com.eddyizm.tempus.subsonic.models.Child;
import com.eddyizm.tempus.subsonic.models.Playlist;

import org.junit.Rule;
import org.junit.Test;
import org.mockito.MockedConstruction;

import java.util.List;

public class PlaylistPageViewModelTest {
    @Rule
    public InstantTaskExecutorRule instantTasks = new InstantTaskExecutorRule();

    private final MutableLiveData<Boolean> playlistChanged = new MutableLiveData<>();
    private Runnable notFound;

    /** A server that answers "not found" (error 70) to every playlist fetch, when the test says. */
    private MockedConstruction<PlaylistRepository> serverWithoutThePlaylist() {
        return mockConstruction(PlaylistRepository.class, (repository, context) -> {
            when(repository.getPlaylistUpdateTrigger()).thenReturn(playlistChanged);
            when(repository.getPlaylistSongs(anyString(), anyBoolean(), any())).thenAnswer(call -> {
                notFound = call.getArgument(2);
                return new MutableLiveData<List<Child>>();
            });
        });
    }

    private static Playlist playlist(String id) {
        return new Playlist(id, "Road trip", 0, null);
    }

    @Test
    public void deletingTheOpenPlaylistDoesNotFetchItAgain() {
        try (MockedConstruction<PlaylistRepository> repositories = serverWithoutThePlaylist()) {
            PlaylistPageViewModel viewModel = new PlaylistPageViewModel(mock(Application.class));
            viewModel.setPlaylist(playlist("p1"));

            viewModel.deletedFromThisPage();
            playlistChanged.setValue(true); // what a successful deletePlaylist publishes

            verify(repositories.constructed().get(0), never()).getPlaylistSongs(anyString(), anyBoolean(), any());
            assertNotEquals(Boolean.TRUE, viewModel.getPlaylistMissingEvent().getValue());
        }
    }

    @Test
    public void aFetchStillOutWhenThePlaylistIsDeletedDoesNotReportNotFound() {
        try (MockedConstruction<PlaylistRepository> ignored = serverWithoutThePlaylist()) {
            PlaylistPageViewModel viewModel = new PlaylistPageViewModel(mock(Application.class));
            viewModel.setPlaylist(playlist("p1"));
            viewModel.refreshSongs(); // out to the server

            viewModel.deletedFromThisPage();
            notFound.run(); // its answer

            assertNotEquals("the user's own delete is not a playlist gone missing",
                    Boolean.TRUE, viewModel.getPlaylistMissingEvent().getValue());
        }
    }

    @Test
    public void aPlaylistDeletedElsewhereStillReportsNotFound() {
        try (MockedConstruction<PlaylistRepository> ignored = serverWithoutThePlaylist()) {
            PlaylistPageViewModel viewModel = new PlaylistPageViewModel(mock(Application.class));
            viewModel.setPlaylist(playlist("p1")); // opened from a list that still shows it
            viewModel.refreshSongs();
            notFound.run();

            assertEquals(Boolean.TRUE, viewModel.getPlaylistMissingEvent().getValue());
        }
    }

    @Test
    public void reopeningAPlaylistDeletedFromItsPageReportsNotFound() {
        try (MockedConstruction<PlaylistRepository> ignored = serverWithoutThePlaylist()) {
            PlaylistPageViewModel viewModel = new PlaylistPageViewModel(mock(Application.class));
            viewModel.setPlaylist(playlist("p1"));
            viewModel.deletedFromThisPage();

            viewModel.setPlaylist(playlist("p1")); // opened again from a list that still shows it
            viewModel.refreshSongs();
            notFound.run();

            assertEquals(Boolean.TRUE, viewModel.getPlaylistMissingEvent().getValue());
        }
    }
}
