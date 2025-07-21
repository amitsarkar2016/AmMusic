package com.codetaker.ammusic.utils

import com.codetaker.ammusic.models.Song
import java.io.File

enum class LibraryTab {
    SONGS,
    ALBUMS,
    ARTISTS,
    FOLDERS,
    SMART,
}

data class SongGroup(
    val id: String,
    val title: String,
    val subtitle: String,
    val songs: List<Song>,
)

object LibraryGrouping {

    fun groupByAlbum(songs: List<Song>): List<SongGroup> {
        return songs
            .groupBy { it.album.ifBlank { "Unknown Album" } }
            .entries
            .sortedBy { it.key.lowercase() }
            .map { (album, items) ->
                val artist = items.firstOrNull()?.artist?.ifBlank { "Unknown Artist" } ?: "Unknown Artist"
                SongGroup(
                    id = "album:$album",
                    title = album,
                    subtitle = "$artist • ${items.size} ${if (items.size == 1) "song" else "songs"}",
                    songs = items
                )
            }
    }

    fun groupByArtist(songs: List<Song>): List<SongGroup> {
        return songs
            .groupBy { it.artist.ifBlank { "Unknown Artist" } }
            .entries
            .sortedBy { it.key.lowercase() }
            .map { (artist, items) ->
                SongGroup(
                    id = "artist:$artist",
                    title = artist,
                    subtitle = "${items.size} ${if (items.size == 1) "song" else "songs"}",
                    songs = items
                )
            }
    }

    fun groupByFolder(songs: List<Song>): List<SongGroup> {
        return songs
            .groupBy { File(it.filePath).parent ?: "Music" }
            .entries
            .sortedBy { File(it.key).name.lowercase() }
            .map { (folderPath, items) ->
                val folderName = File(folderPath).name.ifBlank { folderPath }
                SongGroup(
                    id = "folder:$folderPath",
                    title = folderName,
                    subtitle = "${items.size} ${if (items.size == 1) "song" else "songs"} • $folderPath",
                    songs = items
                )
            }
    }

    fun buildSmartGroups(songs: List<Song>): List<SongGroup> {
        val mostPlayed = songs.filter { it.playCount > 0 }
            .sortedWith(compareByDescending<Song> { it.playCount }.thenByDescending { it.lastPlayedAt })
        val recentlyPlayed = songs.filter { it.lastPlayedAt > 0L }
            .sortedByDescending { it.lastPlayedAt }
        val recentlyAdded = songs.sortedByDescending { it.dateAdded }.take(30)
        val favorites = songs.filter { it.isFavorite }

        return listOf(
            SongGroup(
                id = "smart:most_played",
                title = "Most Played",
                subtitle = "${mostPlayed.size} songs",
                songs = mostPlayed
            ),
            SongGroup(
                id = "smart:recently_played",
                title = "Recently Played",
                subtitle = "${recentlyPlayed.size} songs",
                songs = recentlyPlayed
            ),
            SongGroup(
                id = "smart:recently_added",
                title = "Recently Added",
                subtitle = "${recentlyAdded.size} songs",
                songs = recentlyAdded
            ),
            SongGroup(
                id = "smart:favorites",
                title = "Favorites",
                subtitle = "${favorites.size} songs",
                songs = favorites
            )
        )
    }
}
