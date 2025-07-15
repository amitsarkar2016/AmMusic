package com.codetaker.ammusic.models

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SongModelTest {

    @Test
    fun song_defaultsToNotFavoriteAndNotPlaying() {
        val song = Song(
            title = "Track 1",
            artist = "Artist",
            album = "Album",
            duration = 180_000L,
            dateAdded = 1_700_000_000L,
            albumId = 42L,
            albumArtPath = "content://media/external/audio/albumart/42",
            filePath = "/storage/emulated/0/Music/track1.mp3",
        )
        assertFalse(song.isFavorite)
        assertFalse(song.isPlaying)
    }

    @Test
    fun song_copyPreservesMetadataWhenUpdatingFavorite() {
        val original = Song(
            title = "Track 1",
            artist = "Artist",
            album = "Album",
            duration = 180_000L,
            dateAdded = 1_700_000_000L,
            albumId = 42L,
            albumArtPath = null,
            filePath = "/storage/emulated/0/Music/track1.mp3",
            isFavorite = true,
        )
        val copied = original.copy()
        assertTrue(copied.isFavorite)
        assertEquals(original, copied)
    }
}
