package com.codetaker.ammusic.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.codetaker.ammusic.data.local.db.SongDao
import com.codetaker.ammusic.data.repositories.SongsRepository
import com.codetaker.ammusic.models.Song
import com.codetaker.ammusic.utils.LibraryGrouping
import com.codetaker.ammusic.utils.LibraryTab
import com.codetaker.ammusic.utils.PreferencesManager
import com.codetaker.ammusic.utils.SongGroup
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: SongsRepository,
    private val songDao: SongDao,
    private val preferencesManager: PreferencesManager,
) : ViewModel() {

    val isLoading: StateFlow<Boolean> = repository.isScanning

    val showMiniProgress: StateFlow<Boolean> = preferencesManager.showMiniProgress
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    private val _selectedTab = MutableStateFlow(LibraryTab.SONGS)
    val selectedTab: StateFlow<LibraryTab> = _selectedTab.asStateFlow()

    private val _selectedGroup = MutableStateFlow<SongGroup?>(null)
    val selectedGroup: StateFlow<SongGroup?> = _selectedGroup.asStateFlow()

    val songsList: StateFlow<List<Song>> = preferencesManager.sortOrder
        .flatMapLatest { order ->
            when (order) {
                "artist" -> songDao.getAllSongsByArtist()
                "date" -> songDao.getAllSongsByDateAdded()
                "favorites" -> songDao.getFavoriteSongs()
                "most_played" -> songDao.getMostPlayedSongs()
                "recently_played" -> songDao.getRecentlyPlayedSongs()
                else -> songDao.getAllSongs()
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val groupsList: StateFlow<List<SongGroup>> = combine(
        _selectedTab,
        songsList
    ) { tab, songs ->
        when (tab) {
            LibraryTab.ALBUMS -> LibraryGrouping.groupByAlbum(songs)
            LibraryTab.ARTISTS -> LibraryGrouping.groupByArtist(songs)
            LibraryTab.FOLDERS -> LibraryGrouping.groupByFolder(songs)
            LibraryTab.SMART -> LibraryGrouping.buildSmartGroups(songs)
            LibraryTab.SONGS -> emptyList()
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun selectTab(tab: LibraryTab) {
        _selectedTab.value = tab
        _selectedGroup.value = null
    }

    fun selectGroup(group: SongGroup?) {
        _selectedGroup.value = group
    }

    fun setSortOrder(order: String) {
        viewModelScope.launch {
            preferencesManager.setSortOrder(order)
        }
    }

    fun refreshSongs() {
        repository.refreshSongs()
    }
}
