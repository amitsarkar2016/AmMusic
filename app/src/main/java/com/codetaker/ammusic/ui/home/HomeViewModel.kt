package com.codetaker.ammusic.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.codetaker.ammusic.data.local.db.SongDao
import com.codetaker.ammusic.data.repositories.SongsRepository
import com.codetaker.ammusic.models.Song
import com.codetaker.ammusic.utils.PreferencesManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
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

    val songsList: StateFlow<List<Song>> = preferencesManager.sortOrder
        .flatMapLatest { order ->
            when (order) {
                "artist" -> songDao.getAllSongsByArtist()
                "date" -> songDao.getAllSongsByDateAdded()
                "favorites" -> songDao.getFavoriteSongs()
                else -> songDao.getAllSongs()
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setSortOrder(order: String) {
        viewModelScope.launch {
            preferencesManager.setSortOrder(order)
        }
    }

    fun refreshSongs() {
        repository.refreshSongs()
    }
}
