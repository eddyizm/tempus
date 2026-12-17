package com.eddyizm.tempus.util

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorInput
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.ForwardingExtractorOutput
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.SeekMap
import java.io.IOException

/**
 * Gives a stream that reports no duration of its own the song's duration when reading it fails.
 *
 * Media3 treats a stream with neither a length nor a duration as live, so after a dropped
 * connection it reloads it from the start. With a duration it continues from the byte it reached.
 * At the end of the stream its own seek map is restored, so that Media3 finds the real end.
 */
@UnstableApi
class KnownDurationExtractorsFactory(
    private val delegate: ExtractorsFactory,
    private val durationUs: Long,
) : ExtractorsFactory {

    override fun createExtractors(): Array<Extractor> = wrap(delegate.createExtractors())

    override fun createExtractors(uri: Uri, responseHeaders: Map<String, List<String>>): Array<Extractor> =
        wrap(delegate.createExtractors(uri, responseHeaders))

    private fun wrap(extractors: Array<Extractor>): Array<Extractor> =
        Array(extractors.size) { KnownDurationExtractor(extractors[it], durationUs) }

    private class KnownDurationExtractor(
        private val extractor: Extractor,
        private val durationUs: Long,
    ) : Extractor {
        private lateinit var output: ExtractorOutput
        private var seekMapWithoutDuration: SeekMap? = null
        private var durationGiven = false

        override fun sniff(input: ExtractorInput) = extractor.sniff(input)

        override fun getSniffFailureDetails() = extractor.sniffFailureDetails

        override fun init(output: ExtractorOutput) {
            this.output = output
            extractor.init(object : ForwardingExtractorOutput(output) {
                override fun seekMap(seekMap: SeekMap) {
                    seekMapWithoutDuration = seekMap.takeIf { it.durationUs == C.TIME_UNSET && !it.isSeekable }
                    super.seekMap(seekMap)
                }
            })
        }

        override fun read(input: ExtractorInput, seekPosition: PositionHolder): Int {
            val result = try {
                extractor.read(input, seekPosition)
            } catch (e: IOException) {
                giveDuration()
                throw e
            }
            if (result == Extractor.RESULT_END_OF_INPUT) takeDurationBack()
            return result
        }

        private fun giveDuration() {
            if (seekMapWithoutDuration == null) return
            output.seekMap(SeekMap.Unseekable(durationUs))
            durationGiven = true
        }

        private fun takeDurationBack() {
            if (!durationGiven) return
            seekMapWithoutDuration?.let { output.seekMap(it) }
            durationGiven = false
        }

        override fun seek(position: Long, timeUs: Long) = extractor.seek(position, timeUs)

        override fun release() = extractor.release()

        override fun getUnderlyingImplementation(): Extractor = extractor.underlyingImplementation
    }
}
