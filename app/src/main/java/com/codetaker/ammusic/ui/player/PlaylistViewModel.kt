package com.codetaker.ammusic.ui.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.codetaker.ammusic.data.local.db.PlaylistDao
import com.codetaker.ammusic.data.local.db.PlaylistWithCount
import com.codetaker.ammusic.data.repositories.SongsRepository
import com.codetaker.ammusic.models.Playlist
import com.codetaker.ammusic.models.PlaylistSongCrossRef
import com.codetaker.ammusic.models.Song
import com.codetaker.ammusic.utils.M3uPlaylistHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PlaylistViewModel @Inject constructor(
    private val playlistDao: PlaylistDao,
    private val songsRepository: SongsRepository,
) : ViewModel() {

    val playlists: StateFlow<List<PlaylistWithCount>> = playlistDao.getPlaylistsWithCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun createPlaylist(name: String, initialSongPaths: List<String> = emptyList()) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val playlistId = playlistDao.insertPlaylist(Playlist(name = trimmed))
            if (playlistId > 0L) {
                initialSongPaths.forEach { path ->
                    playlistDao.addSongToPlaylist(
                        PlaylistSongCrossRef(playlistId = playlistId, filePath = path)
                    )
                }
            }
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            playlistDao.deletePlaylist(playlistId)
        }
    }

    fun addSongsToPlaylist(playlistId: Long, filePaths: List<String>) {
        if (filePaths.isEmpty()) return
        viewModelScope.launch {
            filePaths.forEach { path ->
                playlistDao.addSongToPlaylist(
                    PlaylistSongCrossRef(playlistId = playlistId, filePath = path)
                )
            }
        }
    }

    fun loadPlaylistSongs(playlistId: Long, onLoaded: (List<Song>) -> Unit) {
        viewModelScope.launch {
            onLoaded(playlistDao.getSongsForPlaylistOnce(playlistId))
        }
    }

    fun importM3uPlaylist(
        name: String,
        m3uContent: String,
        onComplete: (Int) -> Unit,
    ) {
        viewModelScope.launch {
            val parsedPaths = M3uPlaylistHelper.parseM3uPaths(m3uContent)
            val librarySongs = songsRepository.getAllSongsOnce()
            val matchedPaths = M3uPlaylistHelper.matchLibraryPaths(parsedPaths, librarySongs)
            if (matchedPaths.isNotEmpty()) {
                val playlistId = playlistDao.insertPlaylist(
                    Playlist(name = name.ifBlank { "Imported Playlist" })
                )
                matchedPaths.forEach { path ->
                    playlistDao.addSongToPlaylist(
                        PlaylistSongCrossRef(playlistId = playlistId, filePath = path)
                    )
                }
            }
            onComplete(matchedPaths.size)
        }
    }
}
