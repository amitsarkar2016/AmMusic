package com.codetaker.ammusic.services

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Binder
import android.os.Build
import android.os.Bundle
import android.os.CountDownTimer
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.codetaker.ammusic.R
import com.codetaker.ammusic.models.Song
import com.codetaker.ammusic.ui.main.MainActivity
import com.codetaker.ammusic.utils.PreferencesManager
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
@UnstableApi
class MusicService : MediaSessionService() {
    companion object {
        const val ACTION_LOCAL_BIND = "com.codetaker.ammusic.action.LOCAL_BIND"
        private const val ACTION_TOGGLE_FAVORITE = "com.codetaker.ammusic.action.TOGGLE_FAVORITE"
    }

    @Inject
    lateinit var preferencesManager: PreferencesManager

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val binder = MusicBinder()
    private val audioEffectsManager = AudioEffectsManager()
    private var player: ExoPlayer? = null
    private var mediaSession: MediaSession? = null
    private var songQueue: List<Song> = emptyList()
    private var sleepTimer: CountDownTimer? = null
    private var sleepTimerRemainingMs: Long = 0L
    private var audioManager: AudioManager? = null
    private var hasInitializedAudioDevices = false

    // Callbacks
    var onSongChanged: ((Song) -> Unit)? = null
    var onPlayingChanged: ((Boolean) -> Unit)? = null
    var onFavoriteChanged: ((String, Boolean) -> Unit)? = null
    var onRepeatModeChanged: ((Int) -> Unit)? = null
    var onShuffleModeChanged: ((Boolean) -> Unit)? = null
    var onSleepTimerChanged: ((Long) -> Unit)? = null
    var onQueueChanged: ((List<Song>, Int) -> Unit)? = null

    inner class MusicBinder : Binder() {
        fun getService(): MusicService = this@MusicService
    }

    override fun onCreate() {
        super.onCreate()

        // Explicitly set up the notification provider
        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .setChannelId("am_music_playback")
            .setChannelName(R.string.notification_channel_name)
            .build()
        notificationProvider.setSmallIcon(R.drawable.ic_play)
        setMediaNotificationProvider(notificationProvider)

        val exoPlayer = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
            .apply { addListener(playerListener) }

        player = exoPlayer
        audioEffectsManager.attachToSession(exoPlayer.audioSessionId)
        serviceScope.launch {
            audioEffectsManager.configure(
                enabled = preferencesManager.isEqualizerEnabled(),
                presetIndex = preferencesManager.getEqualizerPreset(),
                bassStrength = preferencesManager.getBassStrength()
            )
        }
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val sessionPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val session = MediaSession.Builder(this, exoPlayer)
            .setSessionActivity(sessionPendingIntent)
            .setCallback(mediaSessionCallback)
            .build()
        mediaSession = session
        addSession(session)
        updateNotificationFavoriteButton()
        registerHeadsetCallback()
    }

    private val audioDeviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            if (!hasInitializedAudioDevices) {
                hasInitializedAudioDevices = true
                return
            }
            val isHeadsetAdded = addedDevices.orEmpty().any { device ->
                when (device.type) {
                    AudioDeviceInfo.TYPE_WIRED_HEADSET,
                    AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                    AudioDeviceInfo.TYPE_USB_HEADSET,
                    -> true
                    else -> Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                        device.type == AudioDeviceInfo.TYPE_BLE_HEADSET
                }
            }
            if (isHeadsetAdded) {
                serviceScope.launch {
                    val activePlayer = player ?: return@launch
                    if (preferencesManager.isAutoResumeHeadsetOnce() &&
                        !activePlayer.isPlaying &&
                        activePlayer.mediaItemCount > 0
                    ) {
                        activePlayer.play()
                    }
                }
            }
        }
    }

    private fun registerHeadsetCallback() {
        val manager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        audioManager = manager
        manager.registerAudioDeviceCallback(audioDeviceCallback, Handler(Looper.getMainLooper()))
    }

    private val mediaSessionCallback = object : MediaSession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult {
            val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
                .buildUpon()
                .add(SessionCommand(ACTION_TOGGLE_FAVORITE, Bundle.EMPTY))
                .build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(sessionCommands)
                .setCustomLayout(listOf(buildFavoriteCommandButton()))
                .build()
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> {
            if (customCommand.customAction == ACTION_TOGGLE_FAVORITE) {
                toggleFavorite()
                return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
            }
            return super.onCustomCommand(session, controller, customCommand, args)
        }
    }

    private fun buildFavoriteCommandButton(): CommandButton {
        val isFav = currentSong()?.isFavorite == true
        return CommandButton.Builder()
            .setDisplayName(
                getString(if (isFav) R.string.notification_unfavorite else R.string.notification_favorite)
            )
            .setIconResId(if (isFav) R.drawable.ic_favorite else R.drawable.ic_favorite_border)
            .setSessionCommand(SessionCommand(ACTION_TOGGLE_FAVORITE, Bundle.EMPTY))
            .build()
    }

    private fun updateNotificationFavoriteButton() {
        mediaSession?.setCustomLayout(listOf(buildFavoriteCommandButton()))
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onBind(intent: Intent?): IBinder? {
        if (intent?.action == ACTION_LOCAL_BIND) return binder
        return super.onBind(intent)
    }

    private val playerListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            currentSong()?.let { onSongChanged?.invoke(it) }
            onQueueChanged?.invoke(songQueue.toList(), getCurrentQueueIndex())
            updateNotificationFavoriteButton()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            onPlayingChanged?.invoke(isPlaying)
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            onRepeatModeChanged?.invoke(repeatMode)
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            onShuffleModeChanged?.invoke(shuffleModeEnabled)
        }

        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            audioEffectsManager.attachToSession(audioSessionId)
        }
    }

    private fun Song.toMediaItem(): MediaItem = MediaItem.Builder()
        .setUri(filePath)
        .setMediaId(filePath)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist)
                .setAlbumTitle(album)
                .setArtworkUri(albumArtPath?.let { Uri.parse(it) })
                .build()
        )
        .build()

    fun setQueue(
        queue: List<Song>,
        startIndex: Int,
        startPositionMs: Long = 0L,
        autoPlay: Boolean = true,
    ) {
        if (queue.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, queue.lastIndex)
        songQueue = queue.map { it.copy() }
        val mediaItems = songQueue.map { it.toMediaItem() }
        player?.setMediaItems(mediaItems, safeIndex, startPositionMs.coerceAtLeast(0L))
        player?.prepare()
        if (autoPlay) {
            player?.play()
        } else {
            currentSong()?.let { onSongChanged?.invoke(it) }
        }
        onQueueChanged?.invoke(songQueue.toList(), safeIndex)
        updateNotificationFavoriteButton()
    }

    fun getQueue(): List<Song> = songQueue.toList()

    fun getCurrentQueueIndex(): Int = player?.currentMediaItemIndex ?: -1

    fun playAtIndex(index: Int) {
        if (index !in songQueue.indices) return
        player?.seekTo(index, 0L)
        player?.play()
    }

    fun addNextInQueue(song: Song) {
        if (songQueue.isEmpty()) {
            setQueue(listOf(song), 0, 0L, autoPlay = true)
            return
        }
        val insertIndex = (getCurrentQueueIndex() + 1).coerceIn(0, songQueue.size)
        val updated = songQueue.toMutableList()
        val copy = song.copy()
        updated.add(insertIndex, copy)
        songQueue = updated
        player?.addMediaItem(insertIndex, copy.toMediaItem())
        onQueueChanged?.invoke(songQueue.toList(), getCurrentQueueIndex())
    }

    fun addToEndOfQueue(song: Song) {
        if (songQueue.isEmpty()) {
            setQueue(listOf(song), 0, 0L, autoPlay = true)
            return
        }
        val updated = songQueue.toMutableList()
        val copy = song.copy()
        updated.add(copy)
        songQueue = updated
        player?.addMediaItem(copy.toMediaItem())
        onQueueChanged?.invoke(songQueue.toList(), getCurrentQueueIndex())
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        if (fromIndex !in songQueue.indices || toIndex !in songQueue.indices || fromIndex == toIndex) {
            return
        }
        val updated = songQueue.toMutableList()
        val moved = updated.removeAt(fromIndex)
        updated.add(toIndex, moved)
        songQueue = updated
        player?.moveMediaItem(fromIndex, toIndex)
        onQueueChanged?.invoke(songQueue.toList(), getCurrentQueueIndex())
    }

    fun stopPlayback() {
        player?.pause()
        player?.seekTo(0L)
        onPlayingChanged?.invoke(false)
    }

    fun removeFromQueue(index: Int) {
        if (index !in songQueue.indices || songQueue.size <= 1) return
        val updated = songQueue.toMutableList()
        updated.removeAt(index)
        songQueue = updated
        player?.removeMediaItem(index)
        onQueueChanged?.invoke(songQueue.toList(), getCurrentQueueIndex())
    }

    fun currentSong(): Song? {
        val index = player?.currentMediaItemIndex ?: return null
        return songQueue.getOrNull(index)
    }

    fun isPlaying(): Boolean = player?.isPlaying ?: false
    fun getCurrentPosition(): Long = (player?.currentPosition ?: 0L).coerceAtLeast(0L)
    fun getDuration(): Long = (player?.duration ?: 0L).takeIf { it > 0L } ?: 0L

    fun playPause(): Boolean {
        player?.let {
            return if (it.isPlaying) {
                it.pause(); false
            } else {
                it.play(); true
            }
        }
        return false
    }

    fun nextSong() {
        player?.let {
            if (it.hasNextMediaItem()) it.seekToNextMediaItem()
            else if (it.mediaItemCount > 0) it.seekTo(0, 0)
        }
    }

    fun previousSong() {
        player?.let {
            if (it.currentPosition > 3000) {
                it.seekTo(0)
            } else if (it.hasPreviousMediaItem()) {
                it.seekToPreviousMediaItem()
            } else if (it.mediaItemCount > 0) {
                it.seekTo((it.mediaItemCount - 1).coerceAtLeast(0), 0)
            }
        }
    }

    fun seekTo(position: Long) {
        player?.seekTo(position.coerceAtLeast(0L))
    }

    fun toggleShuffle(): Boolean {
        val newValue = !(player?.shuffleModeEnabled ?: false)
        player?.shuffleModeEnabled = newValue
        return newValue
    }

    fun cycleRepeatMode(): Int {
        player?.let {
            it.repeatMode = when (it.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ONE
                Player.REPEAT_MODE_ONE -> Player.REPEAT_MODE_ALL
                else -> Player.REPEAT_MODE_OFF
            }
            return it.repeatMode
        }
        return Player.REPEAT_MODE_OFF
    }

    fun getRepeatMode(): Int = player?.repeatMode ?: Player.REPEAT_MODE_OFF
    fun isShuffleEnabled(): Boolean = player?.shuffleModeEnabled ?: false

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        player?.setPlaybackSpeed(clamped)
    }

    fun getPlaybackSpeed(): Float = player?.playbackParameters?.speed ?: 1.0f

    fun startSleepTimer(minutes: Int) {
        cancelSleepTimer()
        if (minutes <= 0) return
        val durationMs = minutes * 60_000L
        sleepTimerRemainingMs = durationMs
        onSleepTimerChanged?.invoke(durationMs)
        sleepTimer = object : CountDownTimer(durationMs, 1000L) {
            override fun onTick(millisUntilFinished: Long) {
                sleepTimerRemainingMs = millisUntilFinished
                onSleepTimerChanged?.invoke(millisUntilFinished)
            }

            override fun onFinish() {
                sleepTimerRemainingMs = 0L
                sleepTimer = null
                player?.pause()
                onSleepTimerChanged?.invoke(0L)
            }
        }.start()
    }

    fun cancelSleepTimer() {
        sleepTimer?.cancel()
        sleepTimer = null
        sleepTimerRemainingMs = 0L
        onSleepTimerChanged?.invoke(0L)
    }

    fun getSleepTimerRemainingMs(): Long = sleepTimerRemainingMs

    fun getAudioEffectsManager(): AudioEffectsManager = audioEffectsManager

    fun toggleFavorite(): Boolean {
        val song = currentSong() ?: return false
        song.isFavorite = !song.isFavorite
        onFavoriteChanged?.invoke(song.filePath, song.isFavorite)
        updateNotificationFavoriteButton()
        return song.isFavorite
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val activePlayer = player
        if (activePlayer == null || !activePlayer.playWhenReady || activePlayer.mediaItemCount == 0) {
            pauseAllPlayersAndStopSelf()
        }
    }

    override fun onDestroy() {
        audioManager?.unregisterAudioDeviceCallback(audioDeviceCallback)
        audioManager = null
        sleepTimer?.cancel()
        sleepTimer = null
        onSongChanged = null
        onPlayingChanged = null
        onFavoriteChanged = null
        onRepeatModeChanged = null
        onShuffleModeChanged = null
        onSleepTimerChanged = null
        onQueueChanged = null
        player?.removeListener(playerListener)
        audioEffectsManager.release()
        serviceScope.cancel()
        mediaSession?.run {
            removeSession(this)
            player.release()
            release()
        }
        mediaSession = null
        player = null
        super.onDestroy()
    }
}
