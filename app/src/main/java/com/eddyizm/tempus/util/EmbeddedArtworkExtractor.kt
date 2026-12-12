package com.eddyizm.tempus.util

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.eddyizm.tempus.model.CoverArtMapping
import com.eddyizm.tempus.repository.CoverArtCacheManager
import com.eddyizm.tempus.subsonic.models.Child
import java.io.File

class EmbeddedArtworkExtractor(
    private val uriResolver: (Child) -> Uri? = { ExternalAudioReader.getUri(it) },
    private val pictureReader: (Context, Uri) -> ByteArray? = ::defaultReadEmbeddedPicture,
) {

    /** Extracts embedded artwork bytes from the given local audio URI, or null if unavailable. */
    fun extractBytes(context: Context, audioUri: Uri): ByteArray? {
        return try {
            val bytes = pictureReader(context.applicationContext ?: context, audioUri)
            if (bytes != null && bytes.isNotEmpty()) bytes else null
        } catch (_: Exception) {
            null
        }
    }

    /** Extracts embedded artwork for a local track and stores it in [CoverArtCacheManager]. */
    @JvmOverloads
    fun extractAndCache(
        context: Context,
        cacheManager: CoverArtCacheManager,
        serverId: String,
        child: Child,
        pinned: Boolean = false,
        audioUri: Uri? = uriResolver(child),
    ): File? {
        val uri = audioUri ?: return null
        val bytes = extractBytes(context, uri) ?: return null
        return cacheManager.putFromBytes(
            serverId = serverId,
            bytes = bytes,
            source = CoverArtMapping.SOURCE_EMBEDDED,
            trackId = child.id,
            albumId = child.albumId,
            coverArtId = child.coverArtId,
            requestedSize = -1,
            pinned = pinned,
        )
    }

    companion object {
        @JvmStatic
        val default = EmbeddedArtworkExtractor()

        private fun defaultReadEmbeddedPicture(context: Context, uri: Uri): ByteArray? {
            val retriever = MediaMetadataRetriever()
            return try {
                retriever.setDataSource(context, uri)
                retriever.embeddedPicture
            } finally {
                runCatching { retriever.release() }
            }
        }
    }
}
