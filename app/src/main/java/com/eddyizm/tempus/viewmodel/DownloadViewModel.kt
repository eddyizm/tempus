package com.eddyizm.tempus.viewmodel

import android.app.Application
import android.net.Uri
import androidx.annotation.OptIn
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.map
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import com.eddyizm.tempus.model.Download
import com.eddyizm.tempus.model.DownloadStack
import com.eddyizm.tempus.repository.DownloadRepository
import com.eddyizm.tempus.service.DownloaderManager
import com.eddyizm.tempus.subsonic.models.Child
import com.eddyizm.tempus.util.ExternalAudioReader
import com.eddyizm.tempus.util.Preferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class DownloadViewModel(application: Application) : AndroidViewModel(application) {
    private val downloadRepository = DownloadRepository()

    val downloadedTracks: LiveData<List<Child>> =
        downloadRepository.liveDownload.map { downloads ->
            downloads.map { it }
        }

    private val _viewStack = MutableLiveData(
        listOf(DownloadStack(Preferences.getDefaultDownloadViewType(), null))
    )
    val viewStack: LiveData<List<DownloadStack>> = _viewStack

    private val _refreshResult = MutableLiveData<Int?>()
    val refreshResult: LiveData<Int?> = _refreshResult

    fun initViewStack(level: DownloadStack) {
        _viewStack.value = listOf(level)
    }

    fun pushViewStack(level: DownloadStack) {
        val current = _viewStack.value.orEmpty()
        _viewStack.value = current + level
    }

    fun popViewStack() {
        val current = _viewStack.value.orEmpty()
        if (current.size > 1) {
            _viewStack.value = current.dropLast(1)
        }
    }

    fun resetToRoot() {
        val current = _viewStack.value.orEmpty()
        if (current.size > 1) {
            _viewStack.value = listOf(current.first())
        }
    }

    fun clearRefreshResult() {
        _refreshResult.value = null
    }

    @OptIn(UnstableApi::class)
    fun refreshExternalDownloads() {
        viewModelScope.launch(Dispatchers.IO) {
            val directoryUri = Preferences.getDownloadDirectoryUri()
            if (directoryUri == null) {
                _refreshResult.postValue(-1)
                return@launch
            }

            val downloads = downloadRepository.allDownloads
            if (downloads.isNullOrEmpty()) {
                _refreshResult.postValue(0)
                return@launch
            }

            val toRemove = ArrayList<Download>()

            for (download in downloads) {
                val uriString = download.downloadUri
                if (uriString.isNullOrEmpty()) {
                    continue
                }

                val uri = Uri.parse(uriString)
                if (!"content".equals(uri.scheme, ignoreCase = true)) {
                    continue
                }

                val file = try {
                    DocumentFile.fromSingleUri(getApplication(), uri)
                } catch (_: SecurityException) {
                    null
                }

                if (file == null || !file.exists()) {
                    toRemove.add(download)
                }
            }

            if (toRemove.isNotEmpty()) {
                val ids = ArrayList<String>(toRemove.size)
                for (download in toRemove) {
                    ids.add(download.id)
                    ExternalAudioReader.removeMetadata(download)
                }

                downloadRepository.delete(ids)
                DownloaderManager.removeCoverArtPinsForDownloads(getApplication(), toRemove)
                ExternalAudioReader.refreshCache()
                _refreshResult.postValue(ids.size)
            } else {
                _refreshResult.postValue(0)
            }
        }
    }
}
