package com.eddyizm.tempus.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorSpace
import android.net.Uri
import android.os.Build
import android.util.Base64
import android.util.Log
import android.util.LruCache
import androidx.core.graphics.createBitmap
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import com.bumptech.glide.Glide
import com.bumptech.glide.signature.ObjectKey
import com.eddyizm.tempus.glide.CustomGlideRequest
import com.eddyizm.tempus.provider.AlbumArtContentProvider
import com.eddyizm.tempus.repository.CoverArtCacheManager
import com.eddyizm.tempus.subsonic.utils.CacheUtil
import com.eddyizm.tempus.util.Preferences
import com.eddyizm.tempus.util.RadioCoverArtDownloader
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException

// Custom BitmapLoader that returns immediateFuture on cache hits. Works around
// Media3 MediaSessionLegacyStub pushing an initial setMetadata(bitmap=null) to
// the legacy AVRCP bridge whenever loadBitmapFromMetadata returns a non-done
// future — Tesla's Bluetooth stack latches on that null-bitmap push and then
// ignores the later bitmap arrival when the new bitmap is pixel-identical to
// the previous track's (same-album tracks on issue #470).
@UnstableApi
class SyncBitmapLoader(
    private val context: Context
) : BitmapLoader {

    private val cache = LruCache<Uri, Bitmap>(CACHE_SIZE)
    private val prewarmingUris = ConcurrentHashMap.newKeySet<Uri>()
    private val executor: ExecutorService = Executors.newFixedThreadPool(2)

    override fun supportsMimeType(mimeType: String): Boolean {
        return mimeType.startsWith("image/")
    }

    override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> {
        return try {
            val bitmap = BitmapFactory.decodeByteArray(data, 0, data.size)
                ?: return Futures.immediateFailedFuture(
                    IOException("BitmapFactory returned null for ${data.size}B")
                )
            Futures.immediateFuture(normalizeColorSpace(bitmap))
        } catch (e: Exception) {
            Log.w(TAG, "decodeBitmap failed", e)
            Futures.immediateFailedFuture(e)
        }
    }

    // Normalize only null/unknown values before Media3 parceling; valid and custom
    // color spaces stay untouched.
    private fun normalizeColorSpace(bitmap: Bitmap): Bitmap {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return bitmap
        }
        val colorSpace = bitmap.colorSpace
        if (colorSpace != null &&
            (colorSpace.id != ColorSpace.MIN_ID || colorSpace.name != UNKNOWN_COLOR_SPACE_NAME)
        ) {
            return bitmap
        }
        if (bitmap.config == Bitmap.Config.ALPHA_8) {
            return bitmap
        }

        val normalized = createBitmap(
            bitmap.width,
            bitmap.height,
            Bitmap.Config.ARGB_8888,
            bitmap.hasAlpha(),
            ColorSpace.get(ColorSpace.Named.SRGB),
        )
        normalized.density = bitmap.density
        Canvas(normalized).drawBitmap(bitmap, 0f, 0f, null)
        return normalized
    }

    private fun resolveModel(uri: Uri): Any {
        if (uri.authority == AlbumArtContentProvider.AUTHORITY &&
            uri.pathSegments.firstOrNull() == AlbumArtContentProvider.ALBUM_ART
        ) {
            val albumId = uri.lastPathSegment
            if (albumId != null) {
                if (albumId.startsWith("rl_")) {
                    val localFile = RadioCoverArtDownloader.getLocalCoverFile(albumId.substring("rl_".length))
                    if (localFile != null && localFile.exists()) {
                        return localFile
                    }
                } else if (albumId.startsWith("ir_")) {
                    val encodedUrl = albumId.substring("ir_".length)
                    val decodedUrl = String(Base64.decode(encodedUrl, Base64.URL_SAFE or Base64.NO_WRAP))
                    return decodedUrl
                } else {
                    val size = Preferences.getImageSize()
                    if (Preferences.isExperimentalCoverArtCacheEnabled()) {
                        val serverId = Preferences.getServerId()
                        if (serverId != null) {
                            val localFile = CoverArtCacheManager.getInstance(context).resolveLocalFile(
                                serverId = serverId,
                                coverArtId = albumId,
                                requestedSize = size,
                                allowStaleForOffline = Preferences.isDataSavingMode() || !CacheUtil.isConnected(),
                            )
                            if (localFile != null) {
                                return localFile
                            }
                        }
                    }
                    return CustomGlideRequest.createModel(albumId, size)
                        ?: CustomGlideRequest.createUrl(albumId, size)
                }
            }
        }
        return uri
    }

    private fun fetchBitmap(model: Any): Bitmap {
        var request = Glide.with(context)
            .asBitmap()
            .load(model)

        if (model is File) {
            request = request.signature(ObjectKey(model.lastModified()))
        }

        if (Preferences.isDataSavingMode() && model is String) {
            request = request.onlyRetrieveFromCache(true)
        }

        return request.submit(MAX_ART_SIZE, MAX_ART_SIZE).get()
    }

    override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> {
        cache.get(uri)?.let {
            return Futures.immediateFuture(it)
        }
        val future = SettableFuture.create<Bitmap>()
        executor.execute {
            try {
                val model = resolveModel(uri)
                val bitmap = normalizeColorSpace(fetchBitmap(model))
                cache.put(uri, bitmap)
                future.set(bitmap)
            } catch (e: Exception) {
                future.setException(e)
            }
        }
        return future
    }

    fun prewarm(uri: Uri) {
        if (cache.get(uri) != null || !prewarmingUris.add(uri)) return
        try {
            executor.execute {
                try {
                    if (cache.get(uri) != null) return@execute
                    val model = resolveModel(uri)
                    val bitmap = normalizeColorSpace(fetchBitmap(model))
                    cache.put(uri, bitmap)
                } catch (_: Exception) {
                } finally {
                    prewarmingUris.remove(uri)
                }
            }
        } catch (e: RejectedExecutionException) {
            prewarmingUris.remove(uri)
            Log.w(TAG, "Unable to schedule artwork prewarm for $uri", e)
        }
    }

    fun shutdown() {
        executor.shutdown()
    }

    companion object {
        private const val TAG = "SyncBitmapLoader"
        private const val UNKNOWN_COLOR_SPACE_NAME = "Unknown"
        private const val CACHE_SIZE = 20
        // Cap decode dimensions: album art over AVRCP only needs a modest cover
        // image, and bounding this keeps the LRU cache's worst-case heap small.
        private const val MAX_ART_SIZE = 512
    }
}
