package com.eddyizm.tempus.glide

import android.content.Context
import com.bumptech.glide.Glide
import com.bumptech.glide.Priority
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.Options
import com.bumptech.glide.load.data.DataFetcher
import com.bumptech.glide.load.model.ModelLoader
import com.bumptech.glide.load.model.ModelLoaderFactory
import com.bumptech.glide.load.model.MultiModelLoaderFactory
import com.bumptech.glide.signature.ObjectKey
import com.eddyizm.tempus.model.CoverArtMapping
import com.eddyizm.tempus.repository.CoverArtCacheManager
import com.eddyizm.tempus.subsonic.utils.CacheUtil
import com.eddyizm.tempus.util.Preferences
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStream

class CoverArtModelLoader(
    private val context: Context,
    private val client: OkHttpClient,
) : ModelLoader<CoverArtRequest, InputStream> {

    override fun handles(model: CoverArtRequest): Boolean = model.hasAnyId()

    override fun buildLoadData(
        model: CoverArtRequest,
        width: Int,
        height: Int,
        options: Options,
    ): ModelLoader.LoadData<InputStream>? {
        if (!handles(model)) return null
        return ModelLoader.LoadData(ObjectKey(model), CoverArtDataFetcher(context, client, model))
    }

    private class CoverArtDataFetcher(
        private val context: Context,
        private val client: OkHttpClient,
        private val model: CoverArtRequest,
    ) : DataFetcher<InputStream> {

        private var call: Call? = null
        private var response: Response? = null
        private var fileStream: FileInputStream? = null
        @Volatile
        private var resolvedDataSource: DataSource = DataSource.LOCAL

        /** Resolves artwork from the persistent file cache, legacy Glide cache, or network. */
        override fun loadData(priority: Priority, callback: DataFetcher.DataCallback<in InputStream>) {
            try {
                val experimentalEnabled = Preferences.isExperimentalCoverArtCacheEnabled()
                val serverId = model.serverId ?: Preferences.getServerId()
                val offlineOrDataSaving = Preferences.isDataSavingMode() || !CacheUtil.isConnected()

                if (experimentalEnabled && serverId != null) {
                    val cacheManager = CoverArtCacheManager.getInstance(context)
                    val localFile = cacheManager.resolveLocalFile(
                        serverId = serverId,
                        trackId = model.trackId,
                        albumId = model.albumId,
                        coverArtId = model.coverArtId,
                        requestedSize = model.size,
                        allowStaleForOffline = offlineOrDataSaving,
                    )
                    if (localFile != null) {
                        val stream = try {
                            FileInputStream(localFile)
                        } catch (_: IOException) {
                            null
                        }
                        if (stream != null) {
                            resolvedDataSource = DataSource.LOCAL
                            fileStream = stream
                            callback.onDataReady(stream)
                            return
                        }
                    }

                    val coverId = model.coverArtId
                    if (coverId != null) {
                        val url = resolveRequestUrl(coverId)
                        val legacyFile = if (url != null) tryLoadFromLegacyGlideCache(url, coverId) else null
                        if (legacyFile != null) {
                            val saved = legacyFile.inputStream().use { input ->
                                cacheManager.putFromStream(
                                    serverId = serverId,
                                    input = input,
                                    source = CoverArtMapping.SOURCE_GLIDE_CACHE,
                                    trackId = model.trackId,
                                    albumId = model.albumId,
                                    coverArtId = coverId,
                                    requestedSize = model.size,
                                    pinned = model.pinOnCache,
                                )
                            }
                            if (saved != null) {
                                resolvedDataSource = DataSource.LOCAL
                                val stream = FileInputStream(saved)
                                fileStream = stream
                                callback.onDataReady(stream)
                                return
                            }
                        }
                    }
                }

                if (Preferences.isDataSavingMode()) {
                    callback.onLoadFailed(IOException("Data saving mode enabled and artwork not cached"))
                    return
                }

                val coverId = model.coverArtId
                if (coverId == null) {
                    callback.onLoadFailed(IOException("No coverArtId available for network fetch"))
                    return
                }

                val url = resolveRequestUrl(coverId)
                    ?: run {
                        callback.onLoadFailed(IOException("No Subsonic URL available for serverId=${model.serverId}"))
                        return
                    }
                resolvedDataSource = DataSource.REMOTE
                val executedCall = client.newCall(Request.Builder().url(url).build())
                call = executedCall
                val executedResponse = executedCall.execute()
                response = executedResponse
                if (!executedResponse.isSuccessful) {
                    callback.onLoadFailed(IOException("Request failed with status code: ${executedResponse.code}"))
                    return
                }
                val body = executedResponse.body

                if (experimentalEnabled && serverId != null) {
                    val bytes = body.bytes()
                    val cacheManager = CoverArtCacheManager.getInstance(context)
                    val saved = bytes.inputStream().use { input ->
                        cacheManager.putFromStream(
                            serverId = serverId,
                            input = input,
                            source = CoverArtMapping.SOURCE_NETWORK,
                            trackId = model.trackId,
                            albumId = model.albumId,
                            coverArtId = coverId,
                            requestedSize = model.size,
                            pinned = model.pinOnCache,
                        )
                    }
                    if (saved != null) {
                        val stream = FileInputStream(saved)
                        fileStream = stream
                        callback.onDataReady(stream)
                        return
                    }
                    callback.onDataReady(bytes.inputStream())
                    return
                }

                callback.onDataReady(body.byteStream())
            } catch (e: Exception) {
                callback.onLoadFailed(e)
            }
        }

        private fun resolveRequestUrl(coverId: String): String? {
            model.url?.let { return it }
            val currentServerId = Preferences.getServerId()
            if (model.serverId != null && currentServerId != null && model.serverId != currentServerId) {
                return null
            }
            return CustomGlideRequest.tryCreateUrl(coverId, model.size)
        }

        private fun tryLoadFromLegacyGlideCache(url: String, coverId: String): File? {
            val appContext = context.applicationContext
            return try {
                Glide.with(appContext)
                    .asFile()
                    .load(url)
                    .signature(ObjectKey(coverId))
                    .onlyRetrieveFromCache(true)
                    .submit()
                    .get()
            } catch (_: Exception) {
                try {
                    Glide.with(appContext)
                        .asFile()
                        .load(url)
                        .onlyRetrieveFromCache(true)
                        .submit()
                        .get()
                } catch (_: Exception) {
                    null
                }
            }
        }

        override fun cleanup() {
            runCatching { fileStream?.close() }
            response?.close()
        }

        override fun cancel() {
            call?.cancel()
        }

        override fun getDataClass(): Class<InputStream> = InputStream::class.java

        override fun getDataSource(): DataSource = resolvedDataSource
    }

    class Factory(context: Context) : ModelLoaderFactory<CoverArtRequest, InputStream> {
        private val appContext = context.applicationContext
        private val client = IPv6StringLoader.buildClient()

        override fun build(multiFactory: MultiModelLoaderFactory): ModelLoader<CoverArtRequest, InputStream> {
            return CoverArtModelLoader(appContext, client)
        }

        override fun teardown() {
        }
    }
}
