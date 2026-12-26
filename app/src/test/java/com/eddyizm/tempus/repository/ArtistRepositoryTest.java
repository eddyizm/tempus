package com.eddyizm.tempus.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.eddyizm.tempus.subsonic.models.AlbumID3;
import com.eddyizm.tempus.subsonic.models.Child;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class ArtistRepositoryTest {

    @Test
    public void chooseArtistSongs_fallbackDisabled_returnsOnlyMatchingSongs() {
        Child matching = song("1", "a1", "Artist");
        Child other = song("2", "a2", "Someone Else");

        List<Child> result = ArtistRepository.chooseArtistSongs(
                Collections.singletonList(matching),
                Arrays.asList(matching, other),
                false);

        assertEquals(Collections.singletonList(matching), result);
    }

    @Test
    public void chooseArtistSongs_fallbackEnabled_usesAllArtistAlbumTracksWhenNoMatches() {
        Child other = song("2", "a2", "Someone Else");

        List<Child> result = ArtistRepository.chooseArtistSongs(
                Collections.emptyList(),
                Collections.singletonList(other),
                true);

        assertEquals(Collections.singletonList(other), result);
    }

    @Test
    public void chooseArtistSongs_fallbackEnabled_keepsMatchingSongsWhenPresent() {
        Child matching = song("1", "a1", "Artist");
        Child other = song("2", "a2", "Someone Else");

        List<Child> result = ArtistRepository.chooseArtistSongs(
                Collections.singletonList(matching),
                Arrays.asList(matching, other),
                true);

        assertEquals(Collections.singletonList(matching), result);
    }

    @Test
    public void isCreditedToArtist_albumMatchesByIdOrName() {
        AlbumID3 album = new AlbumID3();
        album.setArtistId("artist-id");
        album.setArtist("Artist Name");

        assertTrue(ArtistRepository.isCreditedToArtist(album, "artist-id", "Other"));
        assertTrue(ArtistRepository.isCreditedToArtist(album, "different", "artist name"));
        assertFalse(ArtistRepository.isCreditedToArtist(album, "different", "Other"));
    }

    private static Child song(String id, String artistId, String artistName) {
        Child song = new Child(id);
        song.setArtistId(artistId);
        song.setArtist(artistName);
        return song;
    }
}
