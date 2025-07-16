package com.codetaker.ammusic.ui.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.codetaker.ammusic.data.local.db.PlaylistDao
import com.codetaker.ammusic.data.local.db.PlaylistWithCount
import com.codetaker.ammusic.models.Playlist
import com.codetaker.ammusic.models.PlaylistSongCrossRef
import com.codetaker.ammusic.models.Song
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PlaylistViewModel @Inject constructor(
    private val playlistDao: PlaylistDao,
) : ViewModel() {

    val playlists: StateFlow<List<PlaylistWithCount>> = playlistDao.getPlaylistsWithCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun createPlaylist(name: String, initialSongPath: String? = null) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val playlistId = playlistDao.insertPlaylist(Playlist(name = trimmed))
            if (initialSongPath != null && playlistId > 0L) {
                playlistDao.addSongToPlaylist(
                    PlaylistSongCrossRef(playlistId = playlistId, filePath = initialSongPath)
                )
            }
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            playlistDao.deletePlaylist(playlistId)
        }
    }

    fun addSongToPlaylist(playlistId: Long, filePath: String) {
        viewModelScope.launch {
            playlistDao.addSongToPlaylist(
                PlaylistSongCrossRef(playlistId = playlistId, filePath = filePath)
            )
        }
    }

    fun loadPlaylistSongs(playlistId: Long, onLoaded: (List<Song>) -> Unit) {
        viewModelScope.launch {
            onLoaded(playlistDao.getSongsForPlaylistOnce(playlistId))
        }
    }
}
