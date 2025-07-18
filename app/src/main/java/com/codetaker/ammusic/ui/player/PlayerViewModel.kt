package com.codetaker.ammusic.ui.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Player
import com.codetaker.ammusic.core.RepeatMode
import com.codetaker.ammusic.data.repositories.SongsRepository
import com.codetaker.ammusic.models.Song
import com.codetaker.ammusic.services.EqualizerSnapshot
import com.codetaker.ammusic.services.MusicService
import com.codetaker.ammusic.utils.PreferencesManager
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
    private val preferencesManager: PreferencesManager,
) : ViewModel() {

    private var musicService: MusicService? = null
    private var progressJob: Job? = null
    private var hasRestoredLastPlayed = false
    private var pendingSongsForRestore: List<Song>? = null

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

    private val _playbackSpeed = MutableStateFlow(1.0f)
    val playbackSpeed: StateFlow<Float> = _playbackSpeed.asStateFlow()

    private val _sleepTimerRemainingMs = MutableStateFlow(0L)
    val sleepTimerRemainingMs: StateFlow<Long> = _sleepTimerRemainingMs.asStateFlow()

    private val _queue = MutableStateFlow<List<Song>>(emptyList())
    val queue: StateFlow<List<Song>> = _queue.asStateFlow()

    private val _currentQueueIndex = MutableStateFlow(-1)
    val currentQueueIndex: StateFlow<Int> = _currentQueueIndex.asStateFlow()

    fun setService(service: MusicService) {
        clearService()
        musicService = service
        service.onSongChanged = { song ->
            _currentSong.value = song
            _isFavorite.value = song.isFavorite
            _duration.value = song.duration.coerceAtLeast(0L)
            _progress.value = 0L
            viewModelScope.launch {
                preferencesManager.setLastPlayedPath(song.filePath)
                if (service.isPlaying()) {
                    repository.recordSongPlayed(song.filePath)
                }
            }
        }
        service.onPlayingChanged = { playing ->
            _isPlaying.value = playing
        }
        service.onFavoriteChanged = { filePath, isFav ->
            if (_currentSong.value?.filePath == filePath) {
                _isFavorite.value = isFav
                _currentSong.value = _currentSong.value?.copy(isFavorite = isFav)
            }
            viewModelScope.launch {
                repository.updateFavoriteStatus(filePath, isFav)
            }
        }
        service.onRepeatModeChanged = { mode ->
            _repeatMode.value = mapRepeatMode(mode)
        }
        service.onShuffleModeChanged = { enabled ->
            _isShuffleOn.value = enabled
        }
        service.onSleepTimerChanged = { remainingMs ->
            _sleepTimerRemainingMs.value = remainingMs
        }
        service.onQueueChanged = { updatedQueue, activeIndex ->
            _queue.value = updatedQueue
            _currentQueueIndex.value = activeIndex
        }

        // Restore full state if service already has a song/session active
        service.currentSong()?.let { song ->
            _currentSong.value = song
            _isFavorite.value = song.isFavorite
            _duration.value = service.getDuration().takeIf { it > 0L } ?: song.duration.coerceAtLeast(0L)
            _progress.value = service.getCurrentPosition()
        }
        _isPlaying.value = service.isPlaying()
        _repeatMode.value = mapRepeatMode(service.getRepeatMode())
        _isShuffleOn.value = service.isShuffleEnabled()
        _playbackSpeed.value = service.getPlaybackSpeed()
        _sleepTimerRemainingMs.value = service.getSleepTimerRemainingMs()
        _queue.value = service.getQueue()
        _currentQueueIndex.value = service.getCurrentQueueIndex()
        startProgressPolling()
        pendingSongsForRestore?.let { songs ->
            pendingSongsForRestore = null
            restoreLastPlayedIfNeeded(songs)
        }
    }

    fun restoreLastPlayedIfNeeded(songs: List<Song>) {
        if (hasRestoredLastPlayed || _currentSong.value != null || songs.isEmpty()) return
        val service = musicService
        if (service == null) {
            pendingSongsForRestore = songs
            return
        }
        hasRestoredLastPlayed = true
        viewModelScope.launch {
            val lastPath = preferencesManager.getLastPlayedPath() ?: return@launch
            val index = songs.indexOfFirst { it.filePath == lastPath }
            if (index >= 0) {
                val lastPosition = preferencesManager.getLastPlayedPosition()
                val targetSong = songs[index]
                val clampedPos = lastPosition.coerceIn(0L, targetSong.duration.coerceAtLeast(0L))
                service.setQueue(songs, index, clampedPos, autoPlay = false)
                _progress.value = clampedPos
                _duration.value = targetSong.duration.coerceAtLeast(0L)
            }
        }
    }

    fun clearService() {
        val currentPos = musicService?.getCurrentPosition() ?: _progress.value
        if (_currentSong.value != null && currentPos > 0L) {
            viewModelScope.launch {
                preferencesManager.setLastPlayedPosition(currentPos)
            }
        }
        progressJob?.cancel()
        progressJob = null
        musicService?.apply {
            onSongChanged = null
            onPlayingChanged = null
            onFavoriteChanged = null
            onRepeatModeChanged = null
            onShuffleModeChanged = null
            onSleepTimerChanged = null
            onQueueChanged = null
        }
        musicService = null
    }

    private fun startProgressPolling() {
        progressJob?.cancel()
        progressJob = viewModelScope.launch {
            while (isActive) {
                musicService?.let { service ->
                    if (service.isPlaying()) {
                        _progress.value = service.getCurrentPosition()
                        val dur = service.getDuration()
                        if (dur > 0L) _duration.value = dur
                    }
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
        if (!playing) {
            val pos = musicService?.getCurrentPosition() ?: _progress.value
            viewModelScope.launch {
                preferencesManager.setLastPlayedPosition(pos)
            }
        } else {
            _currentSong.value?.filePath?.let { path ->
                viewModelScope.launch {
                    repository.recordSongPlayed(path)
                }
            }
        }
    }

    fun next() {
        musicService?.nextSong()
    }

    fun previous() {
        musicService?.previousSong()
    }

    fun seekTo(position: Long) {
        val clamped = position.coerceAtLeast(0L)
        musicService?.seekTo(clamped)
        _progress.value = clamped
    }

    fun shuffle() {
        val shuffleOn = musicService?.toggleShuffle() ?: return
        _isShuffleOn.value = shuffleOn
    }

    fun repeat() {
        val mode = musicService?.cycleRepeatMode() ?: return
        _repeatMode.value = mapRepeatMode(mode)
    }

    fun toggleFavorite() {
        val favState = musicService?.toggleFavorite() ?: return
        _isFavorite.value = favState
    }

    fun setPlaybackSpeed(speed: Float) {
        musicService?.setPlaybackSpeed(speed)
        _playbackSpeed.value = speed.coerceIn(0.5f, 2.0f)
    }

    fun startSleepTimer(minutes: Int) {
        musicService?.startSleepTimer(minutes)
    }

    fun cancelSleepTimer() {
        musicService?.cancelSleepTimer()
    }

    fun playAtIndex(index: Int) {
        musicService?.playAtIndex(index)
    }

    fun playNext(song: Song) {
        musicService?.addNextInQueue(song)
    }

    fun addToQueue(song: Song) {
        musicService?.addToEndOfQueue(song)
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        musicService?.moveQueueItem(fromIndex, toIndex)
    }

    fun stopPlayback() {
        musicService?.stopPlayback()
    }

    fun removeFromQueue(index: Int) {
        musicService?.removeFromQueue(index)
    }

    fun getEqualizerSnapshot(): EqualizerSnapshot {
        return musicService?.getAudioEffectsManager()?.getSnapshot() ?: EqualizerSnapshot()
    }

    fun setEqualizerEnabled(enabled: Boolean) {
        musicService?.getAudioEffectsManager()?.setEnabled(enabled)
        viewModelScope.launch { preferencesManager.setEqualizerEnabled(enabled) }
    }

    fun selectEqualizerPreset(presetIndex: Int) {
        musicService?.getAudioEffectsManager()?.usePreset(presetIndex)
        viewModelScope.launch { preferencesManager.setEqualizerPreset(presetIndex) }
    }

    fun setEqualizerBandLevel(band: Short, levelMb: Short) {
        musicService?.getAudioEffectsManager()?.setBandLevel(band, levelMb)
    }

    fun setBassBoostStrength(strength: Int) {
        musicService?.getAudioEffectsManager()?.setBassStrength(strength)
        viewModelScope.launch { preferencesManager.setBassStrength(strength) }
    }

    private fun mapRepeatMode(mode: Int): RepeatMode = when (mode) {
        Player.REPEAT_MODE_ONE -> RepeatMode.ONE
        Player.REPEAT_MODE_ALL -> RepeatMode.ALL
        else -> RepeatMode.NONE
    }

    val isServiceBound: Boolean
        get() = musicService != null

    override fun onCleared() {
        clearService()
        super.onCleared()
    }
}
