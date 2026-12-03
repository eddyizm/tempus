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
        val mapping = dao.resolveMapping(serverId, trackId, coverArtId, albumId) ?: return null
        val file = getValidBlobFile(mapping.artHash)
        if (file == null || !file.isFile) {
            dao.deleteMapping(mapping.serverId, mapping.entityType, mapping.entityId)
            return null
        }

        val blob = dao.getBlob(mapping.artHash) ?: return null

        if (!allowStaleForOffline) {
            if (coverArtId != null && mapping.coverArtId != null && coverArtId != mapping.coverArtId) {
                return null
            }
            if (!isSizeSatisfied(blob.requestedSize, requestedSize)) {
                return null
            }
        }

        val now = clock()
        if (now - blob.lastAccessedAt >= TOUCH_INTERVAL_MS) {
            dao.touchBlob(blob.hash, now)
        }
        return file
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
        if (!coverDir.exists() && !coverDir.mkdirs()) return null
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
            if (targetFile.exists()) {
                tempFile.delete()
            } else if (!tempFile.renameTo(targetFile)) {
                tempFile.delete()
                return null
            }

            val existing = dao.getBlob(hash)
            if (existing == null) {
                val bounds = decodeBounds(targetFile)
                dao.insertBlob(
                    CoverArtBlob(
                        hash = hash,
                        byteSize = targetFile.length(),
                        mimeType = bounds.mimeType,
                        width = bounds.width,
                        height = bounds.height,
                        requestedSize = requestedSize,
                        isPinned = pinned,
                        createdAt = now,
                        lastAccessedAt = now,
                    )
                )
            } else {
                if (pinned && !existing.isPinned) {
                    dao.setPinned(hash, true)
                }
                if (!isSizeSatisfied(existing.requestedSize, requestedSize)) {
                    dao.updateRequestedSize(hash, requestedSize)
                }
                dao.touchBlob(hash, now)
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
                dao.insertMappingIfAbsent(
                    CoverArtMapping(
                        serverId = serverId,
                        entityType = CoverArtMapping.TYPE_ALBUM,
                        entityId = albumId,
                        albumId = albumId,
                        coverArtId = coverArtId,
                        artHash = hash,
                        source = source,
                        updatedAt = now,
                    )
                )
            }

            if (!pinned) {
                pruneUnpinnedToMaxBytesLocked()
            }
        }
        return targetFile
    }

    /** Pins the resolved cover art blob for an offline download. */
    fun pin(serverId: String, trackId: String?, albumId: String?, coverArtId: String?): Boolean {
        val mapping = dao.resolveMapping(serverId, trackId, coverArtId, albumId) ?: return false
        dao.setPinned(mapping.artHash, true)
        return true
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
        if (hasRemainingDownloadReference) return
        synchronized(writeLock) {
            dao.setPinned(hash, false)
            pruneUnpinnedToMaxBytesLocked()
        }
    }

    /** Releases all download pins without deleting mappings or cached files directly. */
    fun unpinAll() {
        synchronized(writeLock) {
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

    private fun pruneUnpinnedToMaxBytesLocked() {
        var total = dao.unpinnedTotalBytes() ?: 0L
        if (total <= maxUnpinnedBytes) return
        for (hash in dao.getUnpinnedHashesByLru()) {
            if (total <= maxUnpinnedBytes) break
            val size = dao.getBlob(hash)?.byteSize ?: 0L
            deleteBlobAndMappingsLocked(hash)
            total -= size
        }
    }

    private fun deleteBlobAndMappingsLocked(hash: String) {
        dao.deleteMappingsByHash(hash)
        dao.deleteBlob(hash)
        getValidBlobFile(hash)?.delete()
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
