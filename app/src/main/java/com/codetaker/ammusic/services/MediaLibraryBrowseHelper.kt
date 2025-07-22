package com.codetaker.ammusic.services

import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CommandButton
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionError
import androidx.media3.session.SessionResult
import com.codetaker.ammusic.data.local.db.PlaylistDao
import com.codetaker.ammusic.data.repositories.SongsRepository
import com.codetaker.ammusic.models.Song
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@UnstableApi
object MediaLibraryBrowseHelper {
    const val ROOT_ID = "ammusic_root"
    const val ALL_SONGS_ID = "ammusic_all_songs"
    const val FAVORITES_ID = "ammusic_favorites"
    const val PLAYLISTS_ID = "ammusic_playlists"
    const val PLAYLIST_PREFIX = "playlist:"

    fun createLibraryCallback(
        scope: CoroutineScope,
        songsRepository: SongsRepository,
        playlistDao: PlaylistDao,
        favoriteAction: String,
        buildFavoriteButton: () -> CommandButton,
        onToggleFavorite: () -> Unit,
    ): MediaLibraryService.MediaLibrarySession.Callback {
        return object : MediaLibraryService.MediaLibrarySession.Callback {
            override fun onConnect(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
            ): MediaSession.ConnectionResult {
                val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS
                    .buildUpon()
                    .add(SessionCommand(favoriteAction, Bundle.EMPTY))
                    .build()
                return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                    .setAvailableSessionCommands(sessionCommands)
                    .setCustomLayout(listOf(buildFavoriteButton()))
                    .build()
            }

            override fun onCustomCommand(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
                customCommand: SessionCommand,
                args: Bundle,
            ): ListenableFuture<SessionResult> {
                if (customCommand.customAction == favoriteAction) {
                    onToggleFavorite()
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
                return super.onCustomCommand(session, controller, customCommand, args)
            }

            override fun onGetLibraryRoot(
                session: MediaLibraryService.MediaLibrarySession,
                browser: MediaSession.ControllerInfo,
                params: MediaLibraryService.LibraryParams?,
            ): ListenableFuture<LibraryResult<MediaItem>> {
                return Futures.immediateFuture(LibraryResult.ofItem(buildRootItem(), params))
            }

            override fun onGetChildren(
                session: MediaLibraryService.MediaLibrarySession,
                browser: MediaSession.ControllerInfo,
                parentId: String,
                page: Int,
                pageSize: Int,
                params: MediaLibraryService.LibraryParams?,
            ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
                val future = SettableFuture.create<LibraryResult<ImmutableList<MediaItem>>>()
                scope.launch {
                    val children = getChildren(parentId, songsRepository, playlistDao)
                    future.set(LibraryResult.ofItemList(children, params))
                }
                return future
            }

            override fun onGetItem(
                session: MediaLibraryService.MediaLibrarySession,
                browser: MediaSession.ControllerInfo,
                mediaId: String,
            ): ListenableFuture<LibraryResult<MediaItem>> {
                val future = SettableFuture.create<LibraryResult<MediaItem>>()
                scope.launch {
                    val item = getItem(mediaId, songsRepository)
                    if (item != null) {
                        future.set(LibraryResult.ofItem(item, null))
                    } else {
                        future.set(LibraryResult.ofError(SessionError.ERROR_BAD_VALUE))
                    }
                }
                return future
            }

            override fun onAddMediaItems(
                mediaSession: MediaSession,
                controller: MediaSession.ControllerInfo,
                mediaItems: MutableList<MediaItem>,
            ): ListenableFuture<MutableList<MediaItem>> {
                val future = SettableFuture.create<MutableList<MediaItem>>()
                scope.launch {
                    val resolved = resolveMediaItems(mediaItems, songsRepository).toMutableList()
                    future.set(resolved)
                }
                return future
            }
        }
    }

    fun buildRootItem(): MediaItem = browsableFolder(ROOT_ID, "AmMusic Library")

    suspend fun getChildren(
        parentId: String,
        songsRepository: SongsRepository,
        playlistDao: PlaylistDao,
    ): ImmutableList<MediaItem> {
        val items = when {
            parentId == ROOT_ID -> listOf(
                browsableFolder(ALL_SONGS_ID, "All Songs"),
                browsableFolder(FAVORITES_ID, "Favorites"),
                browsableFolder(PLAYLISTS_ID, "Playlists")
            )
            parentId == ALL_SONGS_ID -> {
                songsRepository.getAllSongsOnce().map { it.toPlayableMediaItem() }
            }
            parentId == FAVORITES_ID -> {
                songsRepository.getAllSongsOnce()
                    .filter { it.isFavorite }
                    .map { it.toPlayableMediaItem() }
            }
            parentId == PLAYLISTS_ID -> {
                playlistDao.getAllPlaylistsOnce().map { playlist ->
                    browsableFolder("$PLAYLIST_PREFIX${playlist.id}", playlist.name)
                }
            }
            parentId.startsWith(PLAYLIST_PREFIX) -> {
                val id = parentId.removePrefix(PLAYLIST_PREFIX).toLongOrNull()
                if (id != null) {
                    playlistDao.getSongsForPlaylistOnce(id).map { it.toPlayableMediaItem() }
                } else {
                    emptyList()
                }
            }
            else -> emptyList()
        }
        return ImmutableList.copyOf(items)
    }

    suspend fun getItem(
        mediaId: String,
        songsRepository: SongsRepository,
    ): MediaItem? {
        if (mediaId == ROOT_ID) return buildRootItem()
        val song = songsRepository.getAllSongsOnce().firstOrNull { it.filePath == mediaId }
        return song?.toPlayableMediaItem()
    }

    suspend fun resolveMediaItems(
        requested: List<MediaItem>,
        songsRepository: SongsRepository,
    ): List<MediaItem> {
        val allByPath = songsRepository.getAllSongsOnce().associateBy { it.filePath }
        return requested.mapNotNull { item ->
            allByPath[item.mediaId]?.toPlayableMediaItem()
                ?: item.takeIf { it.localConfiguration != null }
        }
    }

    fun browsableFolder(id: String, title: String): MediaItem {
        return MediaItem.Builder()
            .setMediaId(id)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setIsBrowsable(true)
                    .setIsPlayable(false)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
                    .build()
            )
            .build()
    }

    fun Song.toPlayableMediaItem(): MediaItem {
        return MediaItem.Builder()
            .setUri(filePath)
            .setMediaId(filePath)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist(artist)
                    .setAlbumTitle(album)
                    .setArtworkUri(albumArtPath?.let { Uri.parse(it) })
                    .setIsBrowsable(false)
                    .setIsPlayable(true)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                    .build()
            )
            .build()
    }
}
