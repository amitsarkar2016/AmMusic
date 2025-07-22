package com.codetaker.ammusic.utils

import com.codetaker.ammusic.models.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class M3uPlaylistHelperTest {

    private fun sampleSong(title: String, path: String) = Song(
        title = title,
        artist = "Artist",
        album = "Album",
        duration = 125_000L,
        dateAdded = 100L,
        albumId = 1L,
        albumArtPath = null,
        filePath = path,
    )

    @Test
    fun exportAndParseM3u_roundTripsFilePaths() {
        val songs = listOf(
            sampleSong("One", "/storage/emulated/0/Music/one.mp3"),
            sampleSong("Two", "/storage/emulated/0/Music/two.flac")
        )
        val m3u = M3uPlaylistHelper.exportToM3u(songs)
        assertTrue(m3u.startsWith("#EXTM3U"))
        assertTrue(m3u.contains("#EXTINF:125,Artist - One"))

        val parsed = M3uPlaylistHelper.parseM3uPaths(m3u)
        assertEquals(songs.map { it.filePath }, parsed)
    }

    @Test
    fun matchLibraryPaths_matchesByExactPathAndFilenameFallback() {
        val library = listOf(
            sampleSong("One", "/storage/emulated/0/Music/one.mp3"),
            sampleSong("Two", "/storage/emulated/0/Music/two.flac")
        )
        val importedPaths = listOf(
            "/storage/emulated/0/Music/one.mp3",
            "D:\\OldBackup\\two.flac",
            "/missing/track.mp3"
        )
        val matched = M3uPlaylistHelper.matchLibraryPaths(importedPaths, library)
        assertEquals(
            listOf("/storage/emulated/0/Music/one.mp3", "/storage/emulated/0/Music/two.flac"),
            matched
        )
    }
}
