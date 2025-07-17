package com.codetaker.ammusic.models

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistModelTest {

    @Test
    fun playlist_defaultsIdToZeroAndCapturesName() {
        val playlist = Playlist(name = "Road Trip", createdAt = 1_700_000_000L)
        assertEquals(0L, playlist.id)
        assertEquals("Road Trip", playlist.name)
        assertTrue(playlist.createdAt > 0L)
    }

    @Test
    fun playlistSongCrossRef_holdsCompositeKeyFields() {
        val ref = PlaylistSongCrossRef(
            playlistId = 3L,
            filePath = "/storage/emulated/0/Music/song.mp3",
            addedAt = 1_700_000_500L,
        )
        assertEquals(3L, ref.playlistId)
        assertEquals("/storage/emulated/0/Music/song.mp3", ref.filePath)
        assertEquals(1_700_000_500L, ref.addedAt)
    }
}
