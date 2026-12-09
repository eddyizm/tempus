package com.eddyizm.tempus.repository

import com.eddyizm.tempus.database.dao.CoverArtDao
import com.eddyizm.tempus.model.CoverArtBlob
import com.eddyizm.tempus.model.CoverArtMapping
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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

    @Test
    fun putFromBytes_rejectsZeroBoundsAndDeletesFile() {
        val manager = CoverArtCacheManager(
            coverDir = coverDir,
            dao = dao,
            decodeBounds = { CoverArtCacheManager.ImageBounds(0, 0, null) },
        )
        val result = manager.putFromBytes(
            serverId = "s1",
            bytes = "not-an-image".toByteArray(),
            source = CoverArtMapping.SOURCE_NETWORK,
            trackId = "t1",
            coverArtId = "c1",
        )
        assertNull(result)
        assertTrue(dao.blobs.isEmpty())
        assertTrue(dao.mappings.isEmpty())
        assertEquals(0, coverDir.listFiles()?.size ?: 0)
    }

    @Test
    fun putFromBytes_rejectsOversizedUnpinnedEntryWithoutReturningDeletedPath() {
        val manager = createManager(maxUnpinnedBytes = 20L)
        val small = manager.putFromBytes(
            serverId = "s1",
            bytes = "123456789012345".toByteArray(), // 15 bytes
            source = CoverArtMapping.SOURCE_NETWORK,
            trackId = "t-small",
        )
        assertNotNull(small)
        assertTrue(small!!.exists())

        val oversized = manager.putFromBytes(
            serverId = "s1",
            bytes = ByteArray(25) { 1 },
            source = CoverArtMapping.SOURCE_NETWORK,
            trackId = "t-big",
        )
        assertNull(oversized)
        assertTrue(small.exists())
    }

    @Test
    fun putFromBytes_albumOnlyWriteReplacesExistingAlbumMapping() {
        val manager = createManager()
        val initial = manager.putFromBytes(
            serverId = "s1",
            bytes = "initial-album".toByteArray(),
            source = CoverArtMapping.SOURCE_NETWORK,
            albumId = "a1",
        )!!
        val updated = manager.putFromBytes(
            serverId = "s1",
            bytes = "updated-album".toByteArray(),
            source = CoverArtMapping.SOURCE_NETWORK,
            albumId = "a1",
        )!!

        val resolved = manager.resolveLocalFile(serverId = "s1", albumId = "a1")
        assertNotEquals(initial.name, updated.name)
        assertEquals(updated.name, resolved?.name)
    }

    @Test
    fun resolveLocalFile_fallsBackToNextCandidateWhenTrackCandidateIsStale() {
        val manager = createManager()
        val staleTrack = manager.putFromBytes(
            serverId = "s1",
            bytes = "stale-track".toByteArray(),
            source = CoverArtMapping.SOURCE_NETWORK,
            trackId = "t1",
            coverArtId = "c-old",
            requestedSize = 100,
        )!!
        val freshCover = manager.putFromBytes(
            serverId = "s1",
            bytes = "fresh-cover".toByteArray(),
            source = CoverArtMapping.SOURCE_NETWORK,
            coverArtId = "c-new",
            requestedSize = 300,
        )!!

        val resolved = manager.resolveLocalFile(
            serverId = "s1",
            trackId = "t1",
            coverArtId = "c-new",
            requestedSize = 300,
            allowStaleForOffline = false,
        )
        assertNotEquals(staleTrack.name, freshCover.name)
        assertEquals(freshCover.name, resolved?.name)
    }

    @Test
    fun pin_keepsDownloadPinnedAcrossReplacementAndTracksOwnership() {
        val manager = createManager()
        val original = manager.putFromBytes(
            serverId = "s1",
            bytes = "original-art".toByteArray(),
            source = CoverArtMapping.SOURCE_NETWORK,
            trackId = "t1",
            albumId = "a1",
            coverArtId = "c1",
        )!!
        assertTrue(manager.pin("s1", "t1", "a1", "c1"))
        assertTrue(dao.blobs.getValue(original.name).isPinned)

        val replacement = manager.putFromBytes(
            serverId = "s1",
            bytes = "replacement-art".toByteArray(),
            source = CoverArtMapping.SOURCE_NETWORK,
            trackId = "t1",
            albumId = "a1",
            coverArtId = "c1",
            pinned = false,
        )!!
        assertTrue(dao.blobs.getValue(replacement.name).isPinned)
        assertFalse(dao.blobs.getValue(original.name).isPinned)
    }

    @Test
    fun putFromBytes_doesNotScanForOrphans_untilReconcileOrphanedFilesCalled() {
        val manager = createManager()
        val orphan = File(coverDir, "a".repeat(64)).apply { writeBytes("orphan".toByteArray()) }

        manager.putFromBytes(
            serverId = "s1",
            bytes = "cover-art".toByteArray(),
            source = CoverArtMapping.SOURCE_NETWORK,
            coverArtId = "c1",
            pinned = false,
        )
        assertTrue("Unpinned save should not sweep orphan files", orphan.exists())

        manager.reconcileOrphanedFiles()
        assertFalse("Explicit startup reconcile should remove orphan files", orphan.exists())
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
                            (mapping.entityType == CoverArtMapping.TYPE_DOWNLOAD && mapping.entityId == trackId) ||
                            (mapping.entityType == CoverArtMapping.TYPE_COVER_ID && mapping.entityId == coverArtId) ||
                            (mapping.entityType == CoverArtMapping.TYPE_ALBUM && mapping.entityId == albumId)
                        )
                }
                .map { it.artHash }
                .distinct()
        }

        override fun resolveMappings(
            serverId: String,
            trackId: String?,
            coverArtId: String?,
            albumId: String?,
        ): List<CoverArtMapping> {
            val result = mutableListOf<CoverArtMapping>()
            if (trackId != null) {
                mappings[Triple(serverId, CoverArtMapping.TYPE_TRACK, trackId)]?.let { result.add(it) }
            }
            if (coverArtId != null) {
                mappings[Triple(serverId, CoverArtMapping.TYPE_COVER_ID, coverArtId)]?.let { result.add(it) }
            }
            if (albumId != null) {
                mappings[Triple(serverId, CoverArtMapping.TYPE_ALBUM, albumId)]?.let { result.add(it) }
            }
            return result
        }

        override fun resolveMapping(
            serverId: String,
            trackId: String?,
            coverArtId: String?,
            albumId: String?,
        ): CoverArtMapping? {
            return resolveMappings(serverId, trackId, coverArtId, albumId).firstOrNull()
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

        override fun getMapping(serverId: String, type: String, entityId: String): CoverArtMapping? {
            return mappings[Triple(serverId, type, entityId)]
        }

        override fun hasDownloadMapping(hash: String): String? {
            return mappings.values.firstOrNull {
                it.artHash == hash && it.entityType == CoverArtMapping.TYPE_DOWNLOAD
            }?.artHash
        }

        override fun deleteDownloadMappings() {
            mappings.entries.removeIf { it.value.entityType == CoverArtMapping.TYPE_DOWNLOAD }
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

        override fun getAllBlobHashes(): List<String> {
            return blobs.keys.toList()
        }

        override fun deleteMappingsByHash(hash: String) {
            mappings.entries.removeIf { it.value.artHash == hash }
        }
    }
}
