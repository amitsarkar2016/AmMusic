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
        val context = fragment.requireContext()
        val playlists = playlistViewModel.playlists.value
        val items = (playlists.map { "${it.name} (${it.songCount})" } +
            context.getString(R.string.create_new_playlist)).toTypedArray()

        AlertDialog.Builder(context)
            .setTitle(R.string.add_to_playlist)
            .setItems(items) { _, which ->
                if (which == playlists.size) {
                    showCreatePlaylistDialog(fragment, playlistViewModel, song.filePath)
                } else {
                    val chosen = playlists[which]
                    playlistViewModel.addSongToPlaylist(chosen.id, song.filePath)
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
    ) {
        val context = fragment.requireContext()
        val playlists = playlistViewModel.playlists.value
        val items = (playlists.map { "${it.name} (${it.songCount})" } +
            context.getString(R.string.create_new_playlist)).toTypedArray()

        AlertDialog.Builder(context)
            .setTitle(R.string.playlists)
            .setItems(items) { _, which ->
                if (which == playlists.size) {
                    showCreatePlaylistDialog(fragment, playlistViewModel)
                } else {
                    showPlaylistActionsDialog(
                        fragment = fragment,
                        playlist = playlists[which],
                        playlistViewModel = playlistViewModel,
                        playerViewModel = playerViewModel
                    )
                }
            }
            .show()
    }

    private fun showPlaylistActionsDialog(
        fragment: Fragment,
        playlist: PlaylistWithCount,
        playlistViewModel: PlaylistViewModel,
        playerViewModel: PlayerViewModel,
    ) {
        val context = fragment.requireContext()
        val actions = arrayOf(
            context.getString(R.string.play_playlist),
            context.getString(R.string.delete_playlist)
        )
        AlertDialog.Builder(context)
            .setTitle(playlist.name)
            .setItems(actions) { _, which ->
                when (which) {
                    0 -> playlistViewModel.loadPlaylistSongs(playlist.id) { songs ->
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
                    1 -> playlistViewModel.deletePlaylist(playlist.id)
                }
            }
            .show()
    }

    private fun showCreatePlaylistDialog(
        fragment: Fragment,
        playlistViewModel: PlaylistViewModel,
        initialSongPath: String? = null,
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
                    playlistViewModel.createPlaylist(name, initialSongPath)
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
