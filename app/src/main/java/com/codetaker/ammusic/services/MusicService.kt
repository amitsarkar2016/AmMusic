package com.codetaker.ammusic.services

import android.content.Intent
import android.os.Binder
import android.os.IBinder
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.codetaker.ammusic.R
import com.codetaker.ammusic.models.Song

@UnstableApi
class MusicService : MediaSessionService() {
    private val binder = MusicBinder()
    private var player: ExoPlayer? = null
    private var mediaSession: MediaSession? = null
    private var songQueue: List<Song> = emptyList()

    // Callbacks
    var onSongChanged: ((Song) -> Unit)? = null
    var onPlayingChanged: ((Boolean) -> Unit)? = null
    var onFavoriteChanged: ((String, Boolean) -> Unit)? = null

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

        player = ExoPlayer.Builder(this)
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

        mediaSession = MediaSession.Builder(this, player!!).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onBind(intent: Intent?): IBinder? {
        // For plain intents from our UI, return custom binder
        if (intent?.action == null) return binder
        // For MediaController / system connections, use MediaSessionService binder
        return super.onBind(intent)
    }

    private val playerListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            currentSong()?.let { onSongChanged?.invoke(it) }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            onPlayingChanged?.invoke(isPlaying)
        }
    }

    fun setQueue(queue: List<Song>, startIndex: Int) {
        songQueue = queue
        val mediaItems = queue.map { song ->
            MediaItem.Builder()
                .setUri(song.filePath)
                .setMediaId(song.filePath)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(song.title)
                        .setArtist(song.artist)
                        .setAlbumTitle(song.album)
                        .build()
                )
                .build()
        }
        player?.setMediaItems(mediaItems, startIndex, 0)
        player?.prepare()
        player?.play()
    }

    fun currentSong(): Song? {
        val index = player?.currentMediaItemIndex ?: return null
        return songQueue.getOrNull(index)
    }

    fun isPlaying(): Boolean = player?.isPlaying ?: false
    fun getCurrentPosition(): Long = player?.currentPosition ?: 0
    fun getDuration(): Long = player?.duration ?: 0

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
            else it.seekTo(0, 0)
        }
    }

    fun previousSong() {
        player?.let {
            if ((it.currentPosition) > 3000) {
                it.seekTo(0)
            } else if (it.hasPreviousMediaItem()) {
                it.seekToPreviousMediaItem()
            } else {
                it.seekTo((it.mediaItemCount - 1).coerceAtLeast(0), 0)
            }
        }
    }

    fun seekTo(position: Long) {
        player?.seekTo(position)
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

    fun toggleFavorite(): Boolean {
        val song = currentSong() ?: return false
        song.isFavorite = !song.isFavorite
        onFavoriteChanged?.invoke(song.filePath, song.isFavorite)
        return song.isFavorite
    }

    override fun onDestroy() {
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        player = null
        super.onDestroy()
    }
}
