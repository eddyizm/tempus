package com.eddyizm.tempus.repository

import com.eddyizm.tempus.database.dao.CoverArtDao
import com.eddyizm.tempus.model.CoverArtBlob
import com.eddyizm.tempus.model.CoverArtMapping
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class CoverArtCacheManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var coverDir: File
    private lateinit var dao: FakeCoverArtDao
    private var nowMs = 1_000_000L

    @Before
    fun setUp() {
        coverDir = tempFolder.newFolder("cover_art")
        dao = FakeCoverArtDao()
    }

    private fun createManager(maxUnpinnedBytes: Long = 500L * 1024L * 1024L): CoverArtCacheManager {
        return CoverArtCacheManager(
            coverDir = coverDir,
            dao = dao,
            maxUnpinnedBytes = maxUnpinnedBytes,
            decodeBounds = { CoverArtCacheManager.ImageBounds(500, 500, "image/jpeg") },
            clock = { nowMs },
        )
    }

    @Test
    fun putFromBytes_deduplicatesIdenticalContent() {
        val manager = createManager()
        val bytes = "same-image-bytes".toByteArray()

        val file1 = manager.putFromBytes(
            serverId = "s1",
            bytes = bytes,
            source = CoverArtMapping.SOURCE_NETWORK,
            trackId = "t1",
            albumId = "a1",
            coverArtId = "c1",
        )
        val file2 = manager.putFromBytes(
            serverId = "s1",
            bytes = bytes,
            source = CoverArtMapping.SOURCE_NETWORK,
            trackId = "t2",
            albumId = "a1",
            coverArtId = "c2",
        )

        assertNotNull(file1)
        assertEquals(file1!!.absolutePath, file2!!.absolutePath)
        assertEquals(1, coverDir.listFiles()?.size)
        assertEquals(1, dao.blobs.size)
    }

    @Test
    fun resolveLocalFile_respectsTrackThenCoverIdThenAlbumRollup() {
        val manager = createManager()
        val albumArt = "album-art".toByteArray()
        val trackBArt = "track-b-art".toByteArray()

        val albumFile = manager.putFromBytes(
            serverId = "s1",
            bytes = albumArt,
            source = CoverArtMapping.SOURCE_NETWORK,
            trackId = "t1",
            albumId = "a1",
            coverArtId = "c1",
        )!!
        val trackBFile = manager.putFromBytes(
            serverId = "s1",
            bytes = trackBArt,
            source = CoverArtMapping.SOURCE_NETWORK,
            trackId = "t2",
            albumId = "a1",
            coverArtId = "c2",
        )!!

        // Track 3 with no coverArtId rolls up to album a1; with uncached c3 it rolls up offline
        val rollupNoCoverId = manager.resolveLocalFile("s1", trackId = "t3", albumId = "a1", coverArtId = null)
        assertEquals(albumFile.name, rollupNoCoverId?.name)

        val rollupOffline = manager.resolveLocalFile(
            "s1",
            trackId = "t3",
            albumId = "a1",
            coverArtId = "c3",
            allowStaleForOffline = true,
        )
        assertEquals(albumFile.name, rollupOffline?.name)

        // Compilation caller with only coverArtId c2 gets trackBFile instead of album a1
        val byCoverId = manager.resolveLocalFile("s1", trackId = null, albumId = "a1", coverArtId = "c2")
        assertEquals(trackBFile.name, byCoverId?.name)
    }

    @Test
    fun resolveLocalFile_detectsStaleCoverArtIdOnlineButServesOffline() {
        val manager = createManager()
        manager.putFromBytes(
            serverId = "s1",
            bytes = "old-art".toByteArray(),
            source = CoverArtMapping.SOURCE_NETWORK,
            trackId = "t1",
            albumId = "a1",
            coverArtId = "c_old",
        )

        assertNull(manager.resolveLocalFile("s1", trackId = "t1", albumId = "a1", coverArtId = "c_new"))
        assertNotNull(
            manager.resolveLocalFile(
                "s1",
                trackId = "t1",
                albumId = "a1",
                coverArtId = "c_new",
                allowStaleForOffline = true,
            )
        )
    }

    @Test
    fun resolveLocalFile_upgradesSmallerSizeOnlineButServesOffline() {
        val manager = createManager()
        manager.putFromBytes(
            serverId = "s1",
            bytes = "small-art".toByteArray(),
            source = CoverArtMapping.SOURCE_NETWORK,
            trackId = "t1",
            coverArtId = "c1",
            requestedSize = 300,
        )

        assertNotNull(manager.resolveLocalFile("s1", trackId = "t1", coverArtId = "c1", requestedSize = 150))
        assertNotNull(manager.resolveLocalFile("s1", trackId = "t1", coverArtId = "c1", requestedSize = 300))
        assertNull(manager.resolveLocalFile("s1", trackId = "t1", coverArtId = "c1", requestedSize = 500))
        assertNull(manager.resolveLocalFile("s1", trackId = "t1", coverArtId = "c1", requestedSize = -1))
        assertNotNull(
            manager.resolveLocalFile(
                "s1",
                trackId = "t1",
                coverArtId = "c1",
                requestedSize = -1,
                allowStaleForOffline = true,
            )
        )
    }

    @Test
    fun resolveLocalFile_removesStaleMappingWhenFileDeletedExternally() {
        val manager = createManager()
        val file = manager.putFromBytes(
            serverId = "s1",
            bytes = "vanished".toByteArray(),
            source = CoverArtMapping.SOURCE_NETWORK,
            trackId = "t1",
        )!!
        assertTrue(file.delete())

        assertNull(manager.resolveLocalFile("s1", trackId = "t1"))
        assertTrue(dao.mappings.isEmpty())
    }

    @Test
    fun pruneUnpinned_evictsOldestUnpinnedAndPreservesPinned() {
        val manager = createManager(maxUnpinnedBytes = 15L)

        nowMs = 1000L
        val pinnedFile = manager.putFromBytes(
            serverId = "s1",
            bytes = ByteArray(10) { 1 },
            source = CoverArtMapping.SOURCE_NETWORK,
            trackId = "t_pinned",
            pinned = true,
        )!!

        nowMs = 2000L
        val oldUnpinned = manager.putFromBytes(
            serverId = "s1",
            bytes = ByteArray(10) { 2 },
            source = CoverArtMapping.SOURCE_NETWORK,
            trackId = "t_old",
            pinned = false,
        )!!

        nowMs = 3000L
        val newUnpinned = manager.putFromBytes(
            serverId = "s1",
            bytes = ByteArray(10) { 3 },
            source = CoverArtMapping.SOURCE_NETWORK,
            trackId = "t_new",
            pinned = false,
        )!!

        assertTrue(pinnedFile.exists())
        assertFalse(oldUnpinned.exists())
        assertTrue(newUnpinned.exists())
    }

    @Test
    fun clearUnpinnedAndPinned_onlyRemovesTargetCategory() {
        val manager = createManager()
        val pinnedFile = manager.putFromBytes(
            serverId = "s1",
            bytes = "pinned".toByteArray(),
            source = CoverArtMapping.SOURCE_NETWORK,
            trackId = "t1",
            pinned = true,
        )!!
        val unpinnedFile = manager.putFromBytes(
            serverId = "s1",
            bytes = "unpinned".toByteArray(),
            source = CoverArtMapping.SOURCE_NETWORK,
            trackId = "t2",
            pinned = false,
        )!!

        manager.clearUnpinned()
        assertTrue(pinnedFile.exists())
        assertFalse(unpinnedFile.exists())

        manager.clearPinned()
        assertFalse(pinnedFile.exists())
        assertTrue(dao.blobs.isEmpty())
        assertTrue(dao.mappings.isEmpty())
    }

    @Test
    fun unpinIfNoDownloadReferences_preservesSharedPinAndUnpinsUnusedArt() {
        val manager = createManager()
        manager.putFromBytes(
            serverId = "s1",
            bytes = "shared-art".toByteArray(),
            source = CoverArtMapping.SOURCE_NETWORK,
            trackId = "t1",
            albumId = "a1",
            coverArtId = "c1",
            pinned = true,
        )
        val hash = manager.resolveHashes("s1", "t1", "a1", "c1").first()

        manager.unpinIfNoDownloadReferences(hash, hasRemainingDownloadReference = true)
        assertTrue(dao.blobs.getValue(hash).isPinned)

        manager.unpinIfNoDownloadReferences(hash, hasRemainingDownloadReference = false)
        assertFalse(dao.blobs.getValue(hash).isPinned)
    }

    @Test
    fun resolveHashes_returnsTrackCoverIdAndAlbumReferences() {
        val manager = createManager()
        val trackArt = manager.putFromBytes(
            serverId = "s1",
            bytes = "track-art".toByteArray(),
            source = CoverArtMapping.SOURCE_NETWORK,
            trackId = "t1",
            albumId = "a1",
            coverArtId = "c1",
        )!!
        val otherTrackArt = manager.putFromBytes(
            serverId = "s1",
            bytes = "other-track-art".toByteArray(),
            source = CoverArtMapping.SOURCE_NETWORK,
            trackId = "t2",
            albumId = "a1",
            coverArtId = "c2",
        )!!

        val hashes = manager.resolveHashes("s1", "t2", "a1", "c2")

        assertTrue(hashes.contains(trackArt.name))
        assertTrue(hashes.contains(otherTrackArt.name))
    }

    private class FakeCoverArtDao : CoverArtDao {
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

        override fun resolveHash(serverId: String, trackId: String?, coverArtId: String?, albumId: String?): String? {
            return resolveMapping(serverId, trackId, coverArtId, albumId)?.artHash
        }

        override fun resolveHashes(
            serverId: String,
            trackId: String?,
            coverArtId: String?,
            albumId: String?,
        ): List<String> {
            return mappings.values
                .filter { mapping ->
                    mapping.serverId == serverId && (
                        (mapping.entityType == CoverArtMapping.TYPE_TRACK && mapping.entityId == trackId) ||
                            (mapping.entityType == CoverArtMapping.TYPE_COVER_ID && mapping.entityId == coverArtId) ||
                            (mapping.entityType == CoverArtMapping.TYPE_ALBUM && mapping.entityId == albumId)
                        )
                }
                .map { it.artHash }
                .distinct()
        }

        override fun resolveMapping(
            serverId: String,
            trackId: String?,
            coverArtId: String?,
            albumId: String?,
        ): CoverArtMapping? {
            if (trackId != null) {
                mappings[Triple(serverId, CoverArtMapping.TYPE_TRACK, trackId)]?.let { return it }
            }
            if (coverArtId != null) {
                mappings[Triple(serverId, CoverArtMapping.TYPE_COVER_ID, coverArtId)]?.let { return it }
            }
            if (albumId != null) {
                mappings[Triple(serverId, CoverArtMapping.TYPE_ALBUM, albumId)]?.let { return it }
            }
            return null
        }

        override fun updateRequestedSize(hash: String, requestedSize: Int) {
            blobs[hash]?.let { blobs[hash] = it.copy(requestedSize = requestedSize) }
        }

        override fun touchBlob(hash: String, ts: Long) {
            blobs[hash]?.let { blobs[hash] = it.copy(lastAccessedAt = ts) }
        }

        override fun setPinned(hash: String, pinned: Boolean) {
            blobs[hash]?.let { blobs[hash] = it.copy(isPinned = pinned) }
        }

        override fun hasMapping(hash: String): String? {
            return mappings.values.firstOrNull { it.artHash == hash }?.artHash
        }

        override fun deleteMapping(serverId: String, type: String, entityId: String) {
            mappings.remove(Triple(serverId, type, entityId))
        }

        override fun deleteBlob(hash: String) {
            blobs.remove(hash)
        }

        override fun getUnpinnedHashesByLru(): List<String> {
            return blobs.values.filter { !it.isPinned }.sortedBy { it.lastAccessedAt }.map { it.hash }
        }

        override fun unpinnedTotalBytes(): Long {
            return blobs.values.filter { !it.isPinned }.sumOf { it.byteSize }
        }

        override fun pinnedTotalBytes(): Long {
            return blobs.values.filter { it.isPinned }.sumOf { it.byteSize }
        }

        override fun getAllUnpinnedHashes(): List<String> {
            return blobs.values.filter { !it.isPinned }.map { it.hash }
        }

        override fun getAllPinnedHashes(): List<String> {
            return blobs.values.filter { it.isPinned }.map { it.hash }
        }

        override fun deleteMappingsByHash(hash: String) {
            mappings.entries.removeIf { it.value.artHash == hash }
        }
    }
}
