package com.eddyizm.tempus.util

import android.content.Context
import android.net.Uri
import com.eddyizm.tempus.database.dao.CoverArtDao
import com.eddyizm.tempus.model.CoverArtBlob
import com.eddyizm.tempus.model.CoverArtMapping
import com.eddyizm.tempus.repository.CoverArtCacheManager
import com.eddyizm.tempus.subsonic.models.Child
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.mockito.Mockito.mock
import java.io.File

class EmbeddedArtworkExtractorTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var coverDir: File
    private lateinit var dao: InMemoryCoverArtDao
    private lateinit var cacheManager: CoverArtCacheManager
    private lateinit var context: Context

    @Before
    fun setUp() {
        coverDir = tempFolder.newFolder("cover_art")
        dao = InMemoryCoverArtDao()
        cacheManager = CoverArtCacheManager(
            coverDir = coverDir,
            dao = dao,
            decodeBounds = { CoverArtCacheManager.ImageBounds(600, 600, "image/jpeg") },
        )
        context = mock(Context::class.java)
    }

    @Test
    fun extractAndCache_returnsNullWhenNoLocalUri() {
        val extractor = EmbeddedArtworkExtractor(
            uriResolver = { null },
            pictureReader = { _, _ -> "art".toByteArray() },
        )
        val child = Child("t1").apply { albumId = "a1" }

        assertNull(extractor.extractAndCache(context, cacheManager, "s1", child))
        assertTrue(dao.blobs.isEmpty())
    }

    @Test
    fun extractAndCache_handlesEmptyOrThrowingReaderGracefully() {
        val uri = mock(Uri::class.java)
        val child = Child("t1").apply { albumId = "a1" }

        val emptyExtractor = EmbeddedArtworkExtractor(
            uriResolver = { uri },
            pictureReader = { _, _ -> ByteArray(0) },
        )
        assertNull(emptyExtractor.extractAndCache(context, cacheManager, "s1", child))

        val throwingExtractor = EmbeddedArtworkExtractor(
            uriResolver = { uri },
            pictureReader = { _, _ -> throw RuntimeException("corrupt file") },
        )
        assertNull(throwingExtractor.extractAndCache(context, cacheManager, "s1", child))
        assertTrue(dao.blobs.isEmpty())
    }

    @Test
    fun extractAndCache_storesEmbeddedPictureAndMapsTrackAndAlbum() {
        val uri = mock(Uri::class.java)
        val artBytes = "embedded-jpeg-bytes".toByteArray()
        val extractor = EmbeddedArtworkExtractor(
            uriResolver = { uri },
            pictureReader = { _, _ -> artBytes },
        )
        val child = Child("t1").apply {
            albumId = "a1"
            coverArtId = "c1"
        }

        val saved = extractor.extractAndCache(context, cacheManager, "s1", child, pinned = true)

        assertNotNull(saved)
        assertTrue(saved!!.exists())
        assertEquals(1, dao.blobs.size)
        assertTrue(dao.blobs.values.first().isPinned)
        assertEquals(
            CoverArtMapping.SOURCE_EMBEDDED,
            dao.resolveMapping("s1", "t1", null, null)?.source,
        )
        assertEquals(
            saved.name,
            cacheManager.resolveLocalFile("s1", trackId = null, albumId = "a1")?.name,
        )
    }

    private class InMemoryCoverArtDao : CoverArtDao {
        val blobs = linkedMapOf<String, CoverArtBlob>()
        val mappings = linkedMapOf<Triple<String, String, String>, CoverArtMapping>()

        override fun insertBlob(blob: CoverArtBlob) {
            blobs.putIfAbsent(blob.hash, blob)
        }

        override fun insertMapping(mapping: CoverArtMapping) {
            mappings[Triple(mapping.serverId, mapping.entityType, mapping.entityId)] = mapping
        }

        override fun insertMappingIfAbsent(mapping: CoverArtMapping) {
            mappings.putIfAbsent(Triple(mapping.serverId, mapping.entityType, mapping.entityId), mapping)
        }

        override fun getBlob(hash: String): CoverArtBlob? = blobs[hash]

        override fun resolveHash(serverId: String, trackId: String?, coverArtId: String?, albumId: String?): String? =
            resolveMapping(serverId, trackId, coverArtId, albumId)?.artHash

        override fun resolveHashes(
            serverId: String,
            trackId: String?,
            coverArtId: String?,
            albumId: String?,
        ): List<String> = mappings.values
            .filter { mapping ->
                mapping.serverId == serverId && (
                    (mapping.entityType == CoverArtMapping.TYPE_TRACK && mapping.entityId == trackId) ||
                        (mapping.entityType == CoverArtMapping.TYPE_COVER_ID && mapping.entityId == coverArtId) ||
                        (mapping.entityType == CoverArtMapping.TYPE_ALBUM && mapping.entityId == albumId)
                    )
            }
            .map { it.artHash }
            .distinct()

        override fun resolveMappings(
            serverId: String,
            trackId: String?,
            coverArtId: String?,
            albumId: String?,
        ): List<CoverArtMapping> {
            val result = mutableListOf<CoverArtMapping>()
            if (trackId != null) mappings[Triple(serverId, CoverArtMapping.TYPE_TRACK, trackId)]?.let { result.add(it) }
            if (coverArtId != null) mappings[Triple(serverId, CoverArtMapping.TYPE_COVER_ID, coverArtId)]?.let { result.add(it) }
            if (albumId != null) mappings[Triple(serverId, CoverArtMapping.TYPE_ALBUM, albumId)]?.let { result.add(it) }
            return result
        }

        override fun resolveMapping(
            serverId: String,
            trackId: String?,
            coverArtId: String?,
            albumId: String?,
        ): CoverArtMapping? = resolveMappings(serverId, trackId, coverArtId, albumId).firstOrNull()

        override fun updateRequestedSize(hash: String, requestedSize: Int) {
            blobs[hash]?.let { blobs[hash] = it.copy(requestedSize = requestedSize) }
        }

        override fun touchBlob(hash: String, ts: Long) {
            blobs[hash]?.let { blobs[hash] = it.copy(lastAccessedAt = ts) }
        }

        override fun setPinned(hash: String, pinned: Boolean) {
            blobs[hash]?.let { blobs[hash] = it.copy(isPinned = pinned) }
        }

        override fun hasMapping(hash: String): String? =
            mappings.values.firstOrNull { it.artHash == hash }?.artHash

        override fun getMapping(serverId: String, type: String, entityId: String): CoverArtMapping? =
            mappings[Triple(serverId, type, entityId)]

        override fun hasDownloadMapping(hash: String): String? =
            mappings.values.firstOrNull {
                it.artHash == hash && it.entityType == CoverArtMapping.TYPE_DOWNLOAD
            }?.artHash

        override fun deleteDownloadMappings() {
            mappings.entries.removeIf { it.value.entityType == CoverArtMapping.TYPE_DOWNLOAD }
        }

        override fun deleteMapping(serverId: String, type: String, entityId: String) {
            mappings.remove(Triple(serverId, type, entityId))
        }

        override fun deleteBlob(hash: String) {
            blobs.remove(hash)
        }

        override fun getUnpinnedHashesByLru(): List<String> =
            blobs.values.filter { !it.isPinned }.sortedBy { it.lastAccessedAt }.map { it.hash }

        override fun unpinnedTotalBytes(): Long =
            blobs.values.filter { !it.isPinned }.sumOf { it.byteSize }

        override fun pinnedTotalBytes(): Long =
            blobs.values.filter { it.isPinned }.sumOf { it.byteSize }

        override fun getAllUnpinnedHashes(): List<String> =
            blobs.values.filter { !it.isPinned }.map { it.hash }

        override fun getAllPinnedHashes(): List<String> =
            blobs.values.filter { it.isPinned }.map { it.hash }

        override fun getAllBlobHashes(): List<String> =
            blobs.keys.toList()

        override fun deleteMappingsByHash(hash: String) {
            mappings.entries.removeIf { it.value.artHash == hash }
        }
    }
}
