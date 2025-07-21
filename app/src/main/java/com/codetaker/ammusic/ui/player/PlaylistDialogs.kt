package com.codetaker.ammusic.ui.player

import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import com.codetaker.ammusic.R
import com.codetaker.ammusic.data.local.db.PlaylistWithCount
import com.codetaker.ammusic.models.Song

object PlaylistDialogs {

    fun showAddToPlaylistDialog(
        fragment: Fragment,
        song: Song,
        playlistViewModel: PlaylistViewModel,
    ) {
        showAddSongsToPlaylistDialog(fragment, listOf(song), playlistViewModel)
    }

    fun showAddSongsToPlaylistDialog(
        fragment: Fragment,
        songs: List<Song>,
        playlistViewModel: PlaylistViewModel,
    ) {
        if (songs.isEmpty()) return
        val context = fragment.requireContext()
        val playlists = playlistViewModel.playlists.value
        val filePaths = songs.map { it.filePath }
        val items = (playlists.map { "${it.name} (${it.songCount})" } +
            context.getString(R.string.create_new_playlist)).toTypedArray()

        AlertDialog.Builder(context)
            .setTitle(R.string.add_to_playlist)
            .setItems(items) { _, which ->
                if (which == playlists.size) {
                    showCreatePlaylistDialog(fragment, playlistViewModel, filePaths)
                } else {
                    val chosen = playlists[which]
                    playlistViewModel.addSongsToPlaylist(chosen.id, filePaths)
                    Toast.makeText(
                        context,
                        context.getString(R.string.added_to_playlist, chosen.name),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
            .show()
    }

    fun showPlaylistsDialog(
        fragment: Fragment,
        playlistViewModel: PlaylistViewModel,
        playerViewModel: PlayerViewModel,
        onExportPlaylist: ((PlaylistWithCount, List<Song>) -> Unit)? = null,
        onImportM3u: (() -> Unit)? = null,
    ) {
        val context = fragment.requireContext()
        val playlists = playlistViewModel.playlists.value
        val extraItems = buildList {
            add(context.getString(R.string.create_new_playlist))
            if (onImportM3u != null) add(context.getString(R.string.import_m3u))
        }
        val items = (playlists.map { "${it.name} (${it.songCount})" } + extraItems).toTypedArray()

        AlertDialog.Builder(context)
            .setTitle(R.string.playlists)
            .setItems(items) { _, which ->
                when {
                    which < playlists.size -> showPlaylistActionsDialog(
                        fragment = fragment,
                        playlist = playlists[which],
                        playlistViewModel = playlistViewModel,
                        playerViewModel = playerViewModel,
                        onExportPlaylist = onExportPlaylist
                    )
                    which == playlists.size -> showCreatePlaylistDialog(fragment, playlistViewModel)
                    else -> onImportM3u?.invoke()
                }
            }
            .show()
    }

    private fun showPlaylistActionsDialog(
        fragment: Fragment,
        playlist: PlaylistWithCount,
        playlistViewModel: PlaylistViewModel,
        playerViewModel: PlayerViewModel,
        onExportPlaylist: ((PlaylistWithCount, List<Song>) -> Unit)?,
    ) {
        val context = fragment.requireContext()
        val actions = buildList {
            add(context.getString(R.string.play_playlist))
            if (onExportPlaylist != null) add(context.getString(R.string.export_m3u))
            add(context.getString(R.string.delete_playlist))
        }.toTypedArray()

        AlertDialog.Builder(context)
            .setTitle(playlist.name)
            .setItems(actions) { _, which ->
                val chosen = actions[which]
                when (chosen) {
                    context.getString(R.string.play_playlist) -> {
                        playlistViewModel.loadPlaylistSongs(playlist.id) { songs ->
                            if (songs.isEmpty()) {
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.playlist_empty),
                                    Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                playerViewModel.setQueue(songs, 0)
                            }
                        }
                    }
                    context.getString(R.string.export_m3u) -> {
                        playlistViewModel.loadPlaylistSongs(playlist.id) { songs ->
                            onExportPlaylist?.invoke(playlist, songs)
                        }
                    }
                    else -> playlistViewModel.deletePlaylist(playlist.id)
                }
            }
            .show()
    }

    private fun showCreatePlaylistDialog(
        fragment: Fragment,
        playlistViewModel: PlaylistViewModel,
        initialSongPaths: List<String> = emptyList(),
    ) {
        val context = fragment.requireContext()
        val input = EditText(context).apply {
            hint = context.getString(R.string.playlist_name_hint)
        }
        AlertDialog.Builder(context)
            .setTitle(R.string.create_new_playlist)
            .setView(input)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                val name = input.text.toString().trim()
                if (name.isNotEmpty()) {
                    playlistViewModel.createPlaylist(name, initialSongPaths)
                    Toast.makeText(
                        context,
                        context.getString(R.string.playlist_created, name),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
}
