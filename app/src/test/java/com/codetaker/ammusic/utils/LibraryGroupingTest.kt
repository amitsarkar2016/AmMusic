package com.codetaker.ammusic.utils

import com.codetaker.ammusic.models.Song
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryGroupingTest {

    private val sampleSongs = listOf(
        Song("B", "Artist 2", "Album Z", 1000L, 10L, 1L, null, "/music/pop/b.mp3", isFavorite = true, playCount = 5, lastPlayedAt = 200L),
        Song("A", "Artist 1", "Album A", 1000L, 20L, 2L, null, "/music/rock/a.mp3", isFavorite = false, playCount = 12, lastPlayedAt = 100L),
        Song("C", "Artist 1", "Album A", 1000L, 30L, 2L, null, "/music/rock/c.mp3", isFavorite = true, playCount = 0, lastPlayedAt = 0L),
    )

    @Test
    fun groupByAlbumAndArtist_groupsAndSortsAlphabetically() {
        val albums = LibraryGrouping.groupByAlbum(sampleSongs)
        assertEquals(2, albums.size)
        assertEquals("Album A", albums[0].title)
        assertEquals(2, albums[0].songs.size)

        val artists = LibraryGrouping.groupByArtist(sampleSongs)
        assertEquals(2, artists.size)
        assertEquals("Artist 1", artists[0].title)
        assertEquals(2, artists[0].songs.size)
    }

    @Test
    fun buildSmartGroups_ordersMostPlayedAndRecentlyPlayed() {
        val smart = LibraryGrouping.buildSmartGroups(sampleSongs)
        val mostPlayed = smart.first { it.id == "smart:most_played" }
        assertEquals(listOf("A", "B"), mostPlayed.songs.map { it.title })

        val recentlyPlayed = smart.first { it.id == "smart:recently_played" }
        assertEquals(listOf("B", "A"), recentlyPlayed.songs.map { it.title })

        val favorites = smart.first { it.id == "smart:favorites" }
        assertEquals(2, favorites.songs.size)
    }
}
