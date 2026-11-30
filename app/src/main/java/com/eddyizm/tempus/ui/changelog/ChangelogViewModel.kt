package com.eddyizm.tempus.ui.changelog

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.eddyizm.tempus.BuildConfig
import com.eddyizm.tempus.util.ChangelogParser
import com.eddyizm.tempus.util.ChangelogRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ChangelogViewModel(application: Application) : AndroidViewModel(application) {

    private val _changelogItems = MutableStateFlow<List<ChangelogRow>>(emptyList())
    val changelogItems: StateFlow<List<ChangelogRow>> = _changelogItems.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            _changelogItems.value = ChangelogParser.loadFromAssets(
                context = getApplication(),
                currentVersionName = BuildConfig.VERSION_NAME
            )
        }
    }
}