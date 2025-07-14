package com.codetaker.ammusic.ui.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Player
import com.codetaker.ammusic.core.RepeatMode
import com.codetaker.ammusic.data.repositories.SongsRepository
import com.codetaker.ammusic.models.Song
import com.codetaker.ammusic.services.MusicService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val repository: SongsRepository,
) : ViewModel() {

    private var musicService: MusicService? = null
    private var progressJob: Job? = null

    private val _currentSong = MutableStateFlow<Song?>(null)
    val currentSong: StateFlow<Song?> = _currentSong.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _progress = MutableStateFlow(0L)
    val progress: StateFlow<Long> = _progress.asStateFlow()

    private val _duration = MutableStateFlow(0L)
    val duration: StateFlow<Long> = _duration.asStateFlow()

    private val _repeatMode = MutableStateFlow(RepeatMode.NONE)
    val repeatMode: StateFlow<RepeatMode> = _repeatMode.asStateFlow()

    private val _isShuffleOn = MutableStateFlow(false)
    val isShuffleOn: StateFlow<Boolean> = _isShuffleOn.asStateFlow()

    private val _isFavorite = MutableStateFlow(false)
    val isFavorite: StateFlow<Boolean> = _isFavorite.asStateFlow()

    fun setService(service: MusicService) {
        musicService = service
        service.onSongChanged = { song ->
            _currentSong.value = song
            _isFavorite.value = song.isFavorite
            _duration.value = 0 // will be updated by progress polling
        }
        service.onPlayingChanged = { playing ->
            _isPlaying.value = playing
        }
        service.onFavoriteChanged = { filePath, isFav ->
            viewModelScope.launch {
                repository.updateFavoriteStatus(filePath, isFav)
            }
        }
        // Restore state if service already has a song playing
        service.currentSong()?.let {
            _currentSong.value = it
            _isFavorite.value = it.isFavorite
        }
        _isPlaying.value = service.isPlaying()
        startProgressPolling()
    }

    fun clearService() {
        progressJob?.cancel()
        musicService = null
    }

    private fun startProgressPolling() {
        progressJob?.cancel()
        progressJob = viewModelScope.launch {
            while (isActive) {
                musicService?.let { service ->
                    _progress.value = service.getCurrentPosition()
                    val dur = service.getDuration()
                    if (dur > 0) _duration.value = dur
                }
                delay(500)
            }
        }
    }

    fun setQueue(songs: List<Song>, startIndex: Int) {
        musicService?.setQueue(songs, startIndex)
    }

    fun playPause() {
        val playing = musicService?.playPause() ?: return
        _isPlaying.value = playing
    }

    fun next() {
        musicService?.nextSong()
    }

    fun previous() {
        musicService?.previousSong()
    }

    fun seekTo(position: Long) {
        musicService?.seekTo(position)
    }

    fun shuffle() {
        val shuffleOn = musicService?.toggleShuffle() ?: return
        _isShuffleOn.value = shuffleOn
    }

    fun repeat() {
        val mode = musicService?.cycleRepeatMode() ?: return
        _repeatMode.value = when (mode) {
            Player.REPEAT_MODE_ONE -> RepeatMode.ONE
            Player.REPEAT_MODE_ALL -> RepeatMode.ALL
            else -> RepeatMode.NONE
        }
    }

    fun toggleFavorite() {
        val favState = musicService?.toggleFavorite() ?: return
        _isFavorite.value = favState
    }

    val isServiceBound: Boolean
        get() = musicService != null

    override fun onCleared() {
        super.onCleared()
        progressJob?.cancel()
    }
}
