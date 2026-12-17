package com.eddyizm.tempus.util

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorInput
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.SeekMap
import androidx.media3.extractor.SeekPoint
import androidx.media3.extractor.TrackOutput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test
import org.mockito.kotlin.mock
import java.io.IOException

class KnownDurationExtractorsFactoryTest {

    private val songUs = 300 * C.MICROS_PER_SECOND
    private val noDuration = SeekMap.Unseekable(C.TIME_UNSET)

    private class FakeExtractor(private val seekMap: SeekMap) : Extractor {
        var connected = true
        override fun sniff(input: ExtractorInput) = true
        override fun init(output: ExtractorOutput) = output.seekMap(seekMap)
        override fun read(input: ExtractorInput, seekPosition: PositionHolder): Int =
            if (connected) Extractor.RESULT_END_OF_INPUT else throw IOException("Connection reset")
        override fun seek(position: Long, timeUs: Long) {}
        override fun release() {}
    }

    private class RecordingOutput : ExtractorOutput {
        val seekMaps = mutableListOf<SeekMap>()
        override fun track(id: Int, type: Int): TrackOutput = throw UnsupportedOperationException()
        override fun endTracks() {}
        override fun seekMap(seekMap: SeekMap) {
            seekMaps += seekMap
        }
    }

    private inner class Stream(seekMap: SeekMap) {
        private val fake = FakeExtractor(seekMap)
        private val output = RecordingOutput()
        private val extractor = KnownDurationExtractorsFactory({ arrayOf(fake) }, songUs)
            .createExtractors(mock<Uri>(), emptyMap()).single().also { it.init(output) }
        val seekMaps get() = output.seekMaps

        fun breakConnection() {
            fake.connected = false
            assertThrows(IOException::class.java) { extractor.read(mock<ExtractorInput>(), PositionHolder()) }
        }

        fun readToEnd() {
            fake.connected = true
            assertEquals(Extractor.RESULT_END_OF_INPUT, extractor.read(mock<ExtractorInput>(), PositionHolder()))
        }
    }

    @Test
    fun changesNothingWhileTheConnectionHolds() {
        val stream = Stream(noDuration)
        stream.readToEnd()
        assertSame(noDuration, stream.seekMaps.single())
    }

    @Test
    fun givesTheSongsDurationWhenTheConnectionBreaks() {
        val stream = Stream(noDuration)
        stream.breakConnection()
        assertEquals(songUs, stream.seekMaps.last().durationUs)
        assertFalse(stream.seekMaps.last().isSeekable)
    }

    @Test
    fun restoresTheStreamsOwnSeekMapAtTheEnd() {
        val stream = Stream(noDuration)
        stream.breakConnection()
        stream.readToEnd()
        assertEquals(3, stream.seekMaps.size)
        assertSame(noDuration, stream.seekMaps.last())
    }

    @Test
    fun leavesADurationTheStreamKnowsAlone() {
        val known = SeekMap.Unseekable(200 * C.MICROS_PER_SECOND)
        val stream = Stream(known)
        stream.breakConnection()
        assertSame(known, stream.seekMaps.single())
    }

    @Test
    fun leavesASeekableStreamAlone() {
        val seekable = object : SeekMap {
            override fun isSeekable() = true
            override fun getDurationUs() = C.TIME_UNSET
            override fun getSeekPoints(timeUs: Long) = SeekMap.SeekPoints(SeekPoint.START)
        }
        val stream = Stream(seekable)
        stream.breakConnection()
        assertSame(seekable, stream.seekMaps.single())
    }
}
