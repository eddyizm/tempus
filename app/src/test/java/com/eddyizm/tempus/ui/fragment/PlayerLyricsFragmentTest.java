package com.eddyizm.tempus.ui.fragment;

import static org.junit.Assert.assertEquals;

import com.eddyizm.tempus.subsonic.models.Line;

import org.junit.Test;

import java.util.Arrays;

public class PlayerLyricsFragmentTest {
    private static Line line(String value) {
        Line line = new Line();
        line.setValue(value);
        return line;
    }

    @Test
    public void spansFollowTheTrimmedLinesBuiltIntoTheText() {
        PlayerLyricsFragment.SyncedLyrics synced = PlayerLyricsFragment.buildSyncedLyrics(
                Arrays.asList(line("  Hello  "), line("   "), line("World")));

        assertEquals("Hello\n\n\n\nWorld\n\n", synced.text);
        assertEquals(0, synced.starts[0]);
        assertEquals(7, synced.ends[0]);
        assertEquals(7, synced.starts[1]);
        assertEquals(9, synced.ends[1]);
        assertEquals(9, synced.starts[2]);
        assertEquals(16, synced.ends[2]);
    }
}
