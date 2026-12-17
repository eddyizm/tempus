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
            when (val result = resolveOrFetch(context, client, model, { call = it }, { response = it })) {
                is FetchResult.LocalFile -> {
                    val stream = try {
                        FileInputStream(result.file)
                    } catch (e: IOException) {
                        callback.onLoadFailed(e)
                        return
                    }
                    resolvedDataSource = DataSource.LOCAL
                    fileStream = stream
                    callback.onDataReady(stream)
                }
                is FetchResult.NetworkStream -> {
                    resolvedDataSource = if (result.shouldStore) DataSource.REMOTE else DataSource.MEMORY_CACHE
                    callback.onDataReady(result.stream)
                }
                is FetchResult.Failure -> callback.onLoadFailed(result.error)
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

    /**
     * Resolves [CoverArtRequest] directly to a local [File] so Glide's `asFile()` requests
     * (e.g. download cover caching and [com.eddyizm.tempus.provider.AlbumArtContentProvider])
     * run [loadData] without requiring `DataSource.REMOTE` or duplicating into Glide's disk cache.
     */
    class FileModelLoader(
        private val context: Context,
        private val client: OkHttpClient,
    ) : ModelLoader<CoverArtRequest, File> {

        override fun handles(model: CoverArtRequest): Boolean = model.hasAnyId()

        override fun buildLoadData(
            model: CoverArtRequest,
            width: Int,
            height: Int,
            options: Options,
        ): ModelLoader.LoadData<File>? {
            if (!handles(model)) return null
            return ModelLoader.LoadData(ObjectKey(model), CoverArtFileDataFetcher(context, client, model))
        }

        private class CoverArtFileDataFetcher(
            private val context: Context,
            private val client: OkHttpClient,
            private val model: CoverArtRequest,
        ) : DataFetcher<File> {

            private var call: Call? = null
            private var response: Response? = null
            @Volatile
            private var resolvedDataSource: DataSource = DataSource.LOCAL

            override fun loadData(priority: Priority, callback: DataFetcher.DataCallback<in File>) {
                when (val result = resolveOrFetch(context, client, model, { call = it }, { response = it })) {
                    is FetchResult.LocalFile -> {
                        resolvedDataSource = DataSource.LOCAL
                        callback.onDataReady(result.file)
                    }
                    is FetchResult.NetworkStream -> {
                        runCatching { result.stream.close() }
                        val message = if (!result.shouldStore) {
                            "Artwork response marked Cache-Control: no-store"
                        } else {
                            "Failed to cache cover art file locally"
                        }
                        callback.onLoadFailed(IOException(message))
                    }
                    is FetchResult.Failure -> callback.onLoadFailed(result.error)
                }
            }

            override fun cleanup() {
                response?.close()
            }

            override fun cancel() {
                call?.cancel()
            }

            override fun getDataClass(): Class<File> = File::class.java

            override fun getDataSource(): DataSource = resolvedDataSource
        }

        class Factory(context: Context) : ModelLoaderFactory<CoverArtRequest, File> {
            private val appContext = context.applicationContext
            private val client = IPv6StringLoader.buildClient()

            override fun build(multiFactory: MultiModelLoaderFactory): ModelLoader<CoverArtRequest, File> {
                return FileModelLoader(appContext, client)
            }

            override fun teardown() {
            }
        }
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

    private sealed class FetchResult {
        data class LocalFile(val file: File) : FetchResult()
        data class NetworkStream(val stream: InputStream, val shouldStore: Boolean) : FetchResult()
        data class Failure(val error: Exception) : FetchResult()
    }

    companion object {
        private fun resolveOrFetch(
            context: Context,
            client: OkHttpClient,
            model: CoverArtRequest,
            onCallCreated: (Call) -> Unit,
            onResponseCreated: (Response) -> Unit,
        ): FetchResult {
            return try {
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
                    if (localFile != null && localFile.isFile) {
                        return FetchResult.LocalFile(localFile)
                    }

                    val coverId = model.coverArtId
                    if (coverId != null) {
                        val url = resolveRequestUrl(model, coverId)
                        val legacyFile = if (url != null) tryLoadFromLegacyGlideCache(context, url, coverId) else null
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
                                return FetchResult.LocalFile(saved)
                            }
                        }
                    }
                }

                if (Preferences.isDataSavingMode()) {
                    return FetchResult.Failure(IOException("Data saving mode enabled and artwork not cached"))
                }

                val coverId = model.coverArtId
                    ?: return FetchResult.Failure(IOException("No coverArtId available for network fetch"))

                val url = resolveRequestUrl(model, coverId)
                    ?: return FetchResult.Failure(IOException("No Subsonic URL available for serverId=${model.serverId}"))

                val executedCall = client.newCall(Request.Builder().url(url).build())
                onCallCreated(executedCall)
                val executedResponse = executedCall.execute()
                onResponseCreated(executedResponse)
                if (!executedResponse.isSuccessful) {
                    return FetchResult.Failure(IOException("Request failed with status code: ${executedResponse.code}"))
                }

                val shouldStore = IPv6StringLoader.shouldStoreResponse(executedResponse)
                val body = executedResponse.body
                if (shouldStore && experimentalEnabled && serverId != null) {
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
                        return FetchResult.LocalFile(saved)
                    }
                    return FetchResult.NetworkStream(bytes.inputStream(), shouldStore = true)
                }

                FetchResult.NetworkStream(body.byteStream(), shouldStore = shouldStore)
            } catch (e: Exception) {
                FetchResult.Failure(e)
            }
        }

        private fun resolveRequestUrl(model: CoverArtRequest, coverId: String): String? {
            model.url?.let { return it }
            val currentServerId = Preferences.getServerId()
            if (model.serverId != null && currentServerId != null && model.serverId != currentServerId) {
                return null
            }
            return CustomGlideRequest.tryCreateUrl(coverId, model.size)
        }

        private fun tryLoadFromLegacyGlideCache(context: Context, url: String, coverId: String): File? {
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
    }
}
