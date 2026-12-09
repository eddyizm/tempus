package com.eddyizm.tempus.repository

import android.content.Context
import android.graphics.BitmapFactory
import androidx.media3.common.util.UnstableApi
import com.eddyizm.tempus.App
import com.eddyizm.tempus.database.AppDatabase
import com.eddyizm.tempus.database.dao.CoverArtDao
import com.eddyizm.tempus.model.CoverArtBlob
import com.eddyizm.tempus.model.CoverArtMapping
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.security.MessageDigest
import java.util.UUID

class CoverArtCacheManager(
    private val coverDir: File,
    private val dao: CoverArtDao,
    private val maxUnpinnedBytes: Long = DEFAULT_MAX_UNPINNED_BYTES,
    private val decodeBounds: (File) -> ImageBounds = ::defaultDecodeBounds,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    data class ImageBounds(
        val width: Int,
        val height: Int,
        val mimeType: String?,
    )

    data class CacheStats(
        val unpinnedBytes: Long,
        val pinnedBytes: Long,
    )

    private val writeLock = Any()

    /** Resolves a cached local file using track → cover_id → album rollup order. */
    @JvmOverloads
    fun resolveLocalFile(
        serverId: String,
        trackId: String? = null,
        albumId: String? = null,
        coverArtId: String? = null,
        requestedSize: Int = -1,
        allowStaleForOffline: Boolean = false,
    ): File? {
        if (trackId == null && albumId == null && coverArtId == null) return null
        val candidates = dao.resolveMappings(serverId, trackId, coverArtId, albumId)
        for (mapping in candidates) {
            val file = getValidBlobFile(mapping.artHash)
            if (file == null || !file.isFile) {
                cleanupMissingMapping(mapping)
                continue
            }

            val blob = dao.getBlob(mapping.artHash) ?: continue

            if (!allowStaleForOffline) {
                if (coverArtId != null && mapping.coverArtId != null && coverArtId != mapping.coverArtId) {
                    continue
                }
                if (!isSizeSatisfied(blob.requestedSize, requestedSize)) {
                    continue
                }
            }

            val now = clock()
            if (now - blob.lastAccessedAt >= TOUCH_INTERVAL_MS) {
                dao.touchBlob(blob.hash, now)
            }
            return file
        }
        return null
    }

    private fun cleanupMissingMapping(mapping: CoverArtMapping) {
        synchronized(writeLock) {
            val current = dao.getMapping(mapping.serverId, mapping.entityType, mapping.entityId) ?: return
            if (current.artHash != mapping.artHash) return
            val file = getValidBlobFile(current.artHash)
            if (file == null || !file.isFile) {
                dao.deleteMapping(current.serverId, current.entityType, current.entityId)
            }
        }
    }

    /** Stores bytes in the content-addressed store and maps them to the given entities. */
    @JvmOverloads
    fun putFromBytes(
        serverId: String,
        bytes: ByteArray,
        source: String,
        trackId: String? = null,
        albumId: String? = null,
        coverArtId: String? = null,
        requestedSize: Int = -1,
        pinned: Boolean = false,
    ): File? {
        return ByteArrayInputStream(bytes).use { stream ->
            putFromStream(
                serverId = serverId,
                input = stream,
                source = source,
                trackId = trackId,
                albumId = albumId,
                coverArtId = coverArtId,
                requestedSize = requestedSize,
                pinned = pinned,
            )
        }
    }

    /** Streams image data to a temp file, deduplicates by SHA-256 hash, and updates Room. */
    @JvmOverloads
    fun putFromStream(
        serverId: String,
        input: InputStream,
        source: String,
        trackId: String? = null,
        albumId: String? = null,
        coverArtId: String? = null,
        requestedSize: Int = -1,
        pinned: Boolean = false,
    ): File? {
        if (!coverDir.isDirectory) {
            coverDir.mkdirs()
            if (!coverDir.isDirectory) return null
        }
        val tempFile = File(coverDir, "tmp_${UUID.randomUUID()}.tmp")
        var byteCount = 0L
        val hash: String
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            FileOutputStream(tempFile).use { out ->
                val buffer = ByteArray(8192)
                while (true) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    digest.update(buffer, 0, read)
                    out.write(buffer, 0, read)
                    byteCount += read
                }
            }
            if (byteCount == 0L) {
                tempFile.delete()
                return null
            }
            hash = digest.digest().joinToString("") { "%02x".format(it) }
        } catch (e: Exception) {
            tempFile.delete()
            return null
        }

        val targetFile = getValidBlobFile(hash) ?: run {
            tempFile.delete()
            return null
        }

        val now = clock()
        synchronized(writeLock) {
            val existing = dao.getBlob(hash)
            val existingDownload = if (trackId != null) {
                dao.getMapping(serverId, CoverArtMapping.TYPE_DOWNLOAD, trackId)
            } else {
                null
            }
            val effectivePinned = pinned || existingDownload != null
            if (existing == null && !effectivePinned && byteCount > maxUnpinnedBytes) {
                tempFile.delete()
                return null
            }

            val fileExisted = targetFile.exists()
            var newlyPublished = false
            if (fileExisted) {
                tempFile.delete()
            } else {
                if (!tempFile.renameTo(targetFile)) {
                    tempFile.delete()
                    return null
                }
                newlyPublished = true
            }

            if (existing == null) {
                val bounds = decodeBounds(targetFile)
                if (bounds.width <= 0 || bounds.height <= 0) {
                    if (newlyPublished || dao.getBlob(hash) == null) {
                        targetFile.delete()
                    }
                    return null
                }
                try {
                    dao.insertBlob(
                        CoverArtBlob(
                            hash = hash,
                            byteSize = targetFile.length(),
                            mimeType = bounds.mimeType,
                            width = bounds.width,
                            height = bounds.height,
                            requestedSize = requestedSize,
                            isPinned = effectivePinned,
                            createdAt = now,
                            lastAccessedAt = now,
                        )
                    )
                } catch (t: Throwable) {
                    if (newlyPublished && dao.getBlob(hash) == null) {
                        targetFile.delete()
                    }
                    throw t
                }
            } else {
                if (effectivePinned && !existing.isPinned) {
                    dao.setPinned(hash, true)
                }
                if (!isSizeSatisfied(existing.requestedSize, requestedSize)) {
                    dao.updateRequestedSize(hash, requestedSize)
                }
                dao.touchBlob(hash, now)
            }

            if (existingDownload != null && existingDownload.artHash != hash) {
                dao.insertMapping(
                    existingDownload.copy(
                        albumId = albumId ?: existingDownload.albumId,
                        coverArtId = coverArtId ?: existingDownload.coverArtId,
                        artHash = hash,
                        source = source,
                        updatedAt = now,
                    )
                )
                if (dao.hasDownloadMapping(existingDownload.artHash) == null) {
                    dao.setPinned(existingDownload.artHash, false)
                }
            }

            if (trackId != null) {
                dao.insertMapping(
                    CoverArtMapping(
                        serverId = serverId,
                        entityType = CoverArtMapping.TYPE_TRACK,
                        entityId = trackId,
                        albumId = albumId,
                        coverArtId = coverArtId,
                        artHash = hash,
                        source = source,
                        updatedAt = now,
                    )
                )
            }
            if (coverArtId != null) {
                dao.insertMapping(
                    CoverArtMapping(
                        serverId = serverId,
                        entityType = CoverArtMapping.TYPE_COVER_ID,
                        entityId = coverArtId,
                        albumId = albumId,
                        coverArtId = coverArtId,
                        artHash = hash,
                        source = source,
                        updatedAt = now,
                    )
                )
            }
            if (albumId != null) {
                val albumMapping = CoverArtMapping(
                    serverId = serverId,
                    entityType = CoverArtMapping.TYPE_ALBUM,
                    entityId = albumId,
                    albumId = albumId,
                    coverArtId = coverArtId,
                    artHash = hash,
                    source = source,
                    updatedAt = now,
                )
                if (trackId == null) {
                    dao.insertMapping(albumMapping)
                } else {
                    dao.insertMappingIfAbsent(albumMapping)
                }
            }

            if (!effectivePinned) {
                pruneUnpinnedToMaxBytesLocked()
            }
            return if (dao.getBlob(hash) != null && targetFile.isFile) targetFile else null
        }
    }

    /** Pins the resolved cover art blob for an offline download. */
    fun pin(serverId: String, trackId: String?, albumId: String?, coverArtId: String?): Boolean {
        synchronized(writeLock) {
            val candidates = dao.resolveMappings(serverId, trackId, coverArtId, albumId)
            for (mapping in candidates) {
                val file = getValidBlobFile(mapping.artHash)
                if (file == null || !file.isFile) {
                    dao.deleteMapping(mapping.serverId, mapping.entityType, mapping.entityId)
                    continue
                }
                dao.getBlob(mapping.artHash) ?: continue
                dao.setPinned(mapping.artHash, true)
                if (trackId != null) {
                    dao.insertMapping(
                        CoverArtMapping(
                            serverId = serverId,
                            entityType = CoverArtMapping.TYPE_DOWNLOAD,
                            entityId = trackId,
                            albumId = albumId ?: mapping.albumId,
                            coverArtId = coverArtId ?: mapping.coverArtId,
                            artHash = mapping.artHash,
                            source = mapping.source,
                            updatedAt = clock(),
                        )
                    )
                }
                return true
            }
            return false
        }
    }

    /** Removes download ownership records for removed tracks before evaluating shared pins. */
    fun removeDownloadOwnership(serverId: String, trackIds: Collection<String>) {
        if (trackIds.isEmpty()) return
        synchronized(writeLock) {
            for (trackId in trackIds) {
                dao.deleteMapping(serverId, CoverArtMapping.TYPE_DOWNLOAD, trackId)
            }
        }
    }

    fun resolveHashes(serverId: String, trackId: String?, albumId: String?, coverArtId: String?): List<String> {
        return dao.resolveHashes(serverId, trackId, coverArtId, albumId)
    }

    /** Unpins a blob and enforces the unpinned LRU budget. */
    fun unpin(hash: String) {
        unpinIfNoDownloadReferences(hash, hasRemainingDownloadReference = false)
    }

    /** Keeps a shared download blob pinned until its last completed download is removed. */
    fun unpinIfNoDownloadReferences(hash: String, hasRemainingDownloadReference: Boolean) {
        synchronized(writeLock) {
            if (hasRemainingDownloadReference || dao.hasDownloadMapping(hash) != null) return
            dao.setPinned(hash, false)
            pruneUnpinnedToMaxBytesLocked()
        }
    }

    /** Releases all download pins without deleting mappings or cached files directly. */
    fun unpinAll() {
        synchronized(writeLock) {
            dao.deleteDownloadMappings()
            for (hash in dao.getAllPinnedHashes()) {
                dao.setPinned(hash, false)
            }
            pruneUnpinnedToMaxBytesLocked()
        }
    }

    /** Evicts oldest unpinned blobs until total unpinned bytes are within the configured limit. */
    fun pruneUnpinnedToMaxBytes() {
        synchronized(writeLock) {
            pruneUnpinnedToMaxBytesLocked()
        }
    }

    /** Clears all unpinned blobs and their mappings, leaving pinned download covers intact. */
    fun clearUnpinned() {
        synchronized(writeLock) {
            for (hash in dao.getAllUnpinnedHashes()) {
                deleteBlobAndMappingsLocked(hash)
            }
        }
    }

    /** Clears all pinned blobs and their mappings without touching audio files. */
    fun clearPinned() {
        synchronized(writeLock) {
            for (hash in dao.getAllPinnedHashes()) {
                deleteBlobAndMappingsLocked(hash)
            }
        }
    }

    fun getStats(): CacheStats {
        return CacheStats(
            unpinnedBytes = dao.unpinnedTotalBytes() ?: 0L,
            pinnedBytes = dao.pinnedTotalBytes() ?: 0L,
        )
    }

    /** Removes hash files in [coverDir] that have no corresponding Room blob row. */
    fun reconcileOrphanedFiles() {
        synchronized(writeLock) {
            reconcileOrphanedFilesLocked()
        }
    }

    private fun reconcileOrphanedFilesLocked() {
        val files = coverDir.listFiles() ?: return
        val knownHashes = dao.getAllBlobHashes().toHashSet()
        for (file in files) {
            if (!file.isFile) continue
            val name = file.name
            if (!HASH_REGEX.matches(name)) continue
            if (name !in knownHashes) {
                file.delete()
            }
        }
    }

    private fun pruneUnpinnedToMaxBytesLocked() {
        var total = dao.unpinnedTotalBytes() ?: 0L
        if (total <= maxUnpinnedBytes) return
        for (hash in dao.getUnpinnedHashesByLru()) {
            if (total <= maxUnpinnedBytes) break
            val size = dao.getBlob(hash)?.byteSize ?: 0L
            if (deleteBlobAndMappingsLocked(hash)) {
                total -= size
            }
        }
    }

    private fun deleteBlobAndMappingsLocked(hash: String): Boolean {
        val file = getValidBlobFile(hash)
        if (file != null && file.exists() && !file.delete() && file.exists()) {
            return false
        }
        dao.deleteMappingsByHash(hash)
        dao.deleteBlob(hash)
        return true
    }

    private fun getValidBlobFile(hash: String): File? {
        if (!HASH_REGEX.matches(hash)) return null
        return File(coverDir, hash)
    }

    companion object {
        const val COVER_ART_DIR = "cover_art"
        const val DEFAULT_MAX_UNPINNED_BYTES = 500L * 1024L * 1024L
        private const val TOUCH_INTERVAL_MS = 5L * 60L * 1000L
        private val HASH_REGEX = Regex("^[0-9a-f]{64}$")

        @Volatile
        private var instance: CoverArtCacheManager? = null

        @JvmStatic
        fun getInstance(): CoverArtCacheManager {
            return getInstance(App.getContext())
        }

        @JvmStatic
        @androidx.annotation.OptIn(UnstableApi::class)
        fun getInstance(context: Context): CoverArtCacheManager {
            return instance ?: synchronized(this) {
                instance ?: CoverArtCacheManager(
                    coverDir = File(context.applicationContext.filesDir, COVER_ART_DIR),
                    dao = AppDatabase.getInstance().coverArtDao(),
                ).also { instance = it }
            }
        }

        internal fun isSizeSatisfied(cachedSize: Int, requestedSize: Int): Boolean {
            val effectiveCached = if (cachedSize <= 0) Int.MAX_VALUE else cachedSize
            val effectiveRequested = if (requestedSize <= 0) Int.MAX_VALUE else requestedSize
            return effectiveCached >= effectiveRequested
        }

        private fun defaultDecodeBounds(file: File): ImageBounds {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, opts)
            return ImageBounds(opts.outWidth.coerceAtLeast(0), opts.outHeight.coerceAtLeast(0), opts.outMimeType)
        }
    }
}
