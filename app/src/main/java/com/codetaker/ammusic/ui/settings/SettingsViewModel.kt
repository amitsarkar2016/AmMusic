package com.codetaker.ammusic.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.codetaker.ammusic.data.repositories.SongsRepository
import com.codetaker.ammusic.utils.PreferencesManager
import com.codetaker.ammusic.utils.ThemeHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferencesManager: PreferencesManager,
    private val songsRepository: SongsRepository,
) : ViewModel() {

    val themeMode: StateFlow<String> = preferencesManager.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PreferencesManager.THEME_SYSTEM)

    val minDurationSec: StateFlow<Int> = preferencesManager.minDurationSec
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 10)

    val excludedFolders: StateFlow<Set<String>> = preferencesManager.excludedFolders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val showMiniProgress: StateFlow<Boolean> = preferencesManager.showMiniProgress
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val autoResumeHeadset: StateFlow<Boolean> = preferencesManager.autoResumeHeadset
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun setThemeMode(mode: String) {
        ThemeHelper.applyTheme(mode)
        viewModelScope.launch {
            preferencesManager.setThemeMode(mode)
        }
    }

    fun setMinDurationSec(seconds: Int) {
        viewModelScope.launch {
            preferencesManager.setMinDurationSec(seconds)
            songsRepository.refreshSongs()
        }
    }

    fun addExcludedFolder(folderPath: String) {
        viewModelScope.launch {
            preferencesManager.addExcludedFolder(folderPath)
            songsRepository.refreshSongs()
        }
    }

    fun removeExcludedFolder(folderPath: String) {
        viewModelScope.launch {
            preferencesManager.removeExcludedFolder(folderPath)
            songsRepository.refreshSongs()
        }
    }

    fun setShowMiniProgress(show: Boolean) {
        viewModelScope.launch {
            preferencesManager.setShowMiniProgress(show)
        }
    }

    fun setAutoResumeHeadset(enabled: Boolean) {
        viewModelScope.launch {
            preferencesManager.setAutoResumeHeadset(enabled)
        }
    }
}
