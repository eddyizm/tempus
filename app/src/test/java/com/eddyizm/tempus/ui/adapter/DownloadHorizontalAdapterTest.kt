package com.eddyizm.tempus.ui.adapter

import com.eddyizm.tempus.interfaces.ClickCallback
import com.eddyizm.tempus.model.Download
import com.eddyizm.tempus.subsonic.models.Child
import com.eddyizm.tempus.util.Constants
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class DownloadHorizontalAdapterTest {
    private lateinit var adapter: DownloadHorizontalAdapter

    @Before
    fun setUp() {
        adapter = DownloadHorizontalAdapter(object : ClickCallback {}) {}
    }

    @Test
    fun sortsRowsAndProvidesBubbleLabelsForEachGrouping() {
        val songs = listOf(
            child("z", "Zebra", "Zulu Album", "Zeta Artist", "Rock", 2002),
            child("a", "Alpha", "Amber Album", "Able Artist", "Ambient", 1999),
        )

        // Track view preserves original song order (track/disc number order), with bubble matching album artist or album
        adapter.setItems(Constants.DOWNLOAD_TYPE_TRACK, Constants.DOWNLOAD_TYPE_TRACK, null, songs.toList())
        assertEquals("Zebra", adapter.getItem(0).title)
        assertEquals("Z", adapter.getTextToShowInBubble(0))

        assertSortedAndLabelled(Constants.DOWNLOAD_TYPE_ALBUM, songs, "Amber Album", "A")
        assertSortedAndLabelled(Constants.DOWNLOAD_TYPE_ARTIST, songs, "Able Artist", "A")
        assertSortedAndLabelled(Constants.DOWNLOAD_TYPE_GENRE, songs, "Ambient", "A")
        assertSortedAndLabelled(Constants.DOWNLOAD_TYPE_YEAR, songs, "1999", "1")

        val playlists = listOf<Child>(
            playlist("z", "Zulu Playlist"),
            playlist("a", "Alpha Playlist"),
        )
        assertSortedAndLabelled(Constants.DOWNLOAD_TYPE_PLAYLIST, playlists, "Alpha Playlist", "A")
    }

    @Test
    fun nullAndBlankLabelsSortLastAndHaveNoBubbleText() {
        val songs = listOf(
            child("blank", "Track 1", "Album", "  ", "Genre", 2000),
            child("named", "Track 2", "Album", "Named", "Genre", 2000),
            child("missing", "Track 3", "Album", null, "Genre", 2000),
        )

        adapter.setItems(Constants.DOWNLOAD_TYPE_ARTIST, Constants.DOWNLOAD_TYPE_ARTIST, null, songs)

        assertEquals("Named", adapter.getItem(0).artist)
        assertEquals("  ", adapter.getItem(1).artist)
        assertEquals("N", adapter.getTextToShowInBubble(0))
        assertNull(adapter.getTextToShowInBubble(1))
        assertNull(adapter.getTextToShowInBubble(2))
        assertNull(adapter.getTextToShowInBubble(-1))
        assertNull(adapter.getTextToShowInBubble(3))
    }

    @Test
    fun tracksWithinAlbumRetainOriginalTrackOrder() {
        // Tracks within an album should stay in track/disc order from songs, NOT sorted alphabetically by title
        val songs = listOf(
            child("z", "Zebra", "Shared Album", "Artist", "Rock", 2000),
            child("a", "Alpha", "Shared Album", "Artist", "Rock", 2000),
        )

        adapter.setItems(Constants.DOWNLOAD_TYPE_TRACK, Constants.DOWNLOAD_TYPE_ALBUM, "Shared Album", songs)

        assertEquals(2, adapter.itemCount)
        assertEquals("Zebra", adapter.getItem(0).title)
        assertEquals("Alpha", adapter.getItem(1).title)
        // Bubble reflects album artist or album title for tracks
        assertEquals("S", adapter.getTextToShowInBubble(0))
    }

    @Test
    fun albumSortingPrioritizesAlbumArtistAndIsCaseInsensitive() {
        val albums = listOf(
            child("3", "Track 3", "Charlie Album", "Artist C", "Rock", 2020, null),
            child("1", "Track 1", "Zeta Album", "Artist Z", "Rock", 2020, "Alpha Artist"),
            child("2", "Track 2", "beta album", "Artist B", "Rock", 2020, "bravo artist"),
        )

        adapter.setItems(Constants.DOWNLOAD_TYPE_ALBUM, Constants.DOWNLOAD_TYPE_ALBUM, null, albums)

        assertEquals(3, adapter.itemCount)
        // 1st: "Zeta Album" by "Alpha Artist"
        assertEquals("Zeta Album", adapter.getItem(0).album)
        assertEquals("A", adapter.getTextToShowInBubble(0))

        // 2nd: "beta album" by "bravo artist" (lowercase does not drop to the end)
        assertEquals("beta album", adapter.getItem(1).album)
        assertEquals("B", adapter.getTextToShowInBubble(1))

        // 3rd: "Charlie Album" (no album artist, falls back to album title)
        assertEquals("Charlie Album", adapter.getItem(2).album)
        assertEquals("C", adapter.getTextToShowInBubble(2))
    }

    @Test
    fun getShufflingReturnsFreshCopyWithoutMutatingAdapterState() {
        val songs = listOf(
            child("1", "One", "Album", "Artist", "Rock", 2020),
            child("2", "Two", "Album", "Artist", "Rock", 2020),
        )
        adapter.setItems(Constants.DOWNLOAD_TYPE_TRACK, Constants.DOWNLOAD_TYPE_TRACK, null, songs)

        val firstCopy = adapter.getShuffling()
        firstCopy.reverse()
        val secondCopy = adapter.getShuffling()

        assertNotSame(firstCopy, secondCopy)
        assertEquals("1", secondCopy[0].id)
        assertEquals("2", secondCopy[1].id)
    }

    private fun assertSortedAndLabelled(
        type: String,
        items: List<Child>,
        expectedLabel: String?,
        expectedBubble: String,
    ) {
        adapter.setItems(type, type, null, items.toList())

        assertEquals(expectedLabel, getLabel(type, adapter.getItem(0)))
        assertEquals(expectedBubble, adapter.getTextToShowInBubble(0))
    }

    private fun getLabel(type: String, item: Child): String? = when (type) {
        Constants.DOWNLOAD_TYPE_TRACK -> item.title
        Constants.DOWNLOAD_TYPE_ALBUM -> item.album
        Constants.DOWNLOAD_TYPE_ARTIST -> item.artist
        Constants.DOWNLOAD_TYPE_GENRE -> item.genre
        Constants.DOWNLOAD_TYPE_YEAR -> item.year?.toString()
        Constants.DOWNLOAD_TYPE_PLAYLIST -> (item as Download).playlistName
        else -> throw IllegalArgumentException(type)
    }

    private fun child(
        id: String,
        title: String,
        album: String,
        artist: String?,
        genre: String,
        year: Int,
        albumArtist: String? = null,
    ): Child = Child(id).apply {
        this.title = title
        this.album = album
        this.albumId = album
        this.artist = artist
        this.artistId = artist
        this.genre = genre
        this.year = year
        this.albumArtist = albumArtist
    }

    private fun playlist(id: String, name: String): Download =
        Download(id, id, name, 1, null).apply {
            title = id
        }
}
