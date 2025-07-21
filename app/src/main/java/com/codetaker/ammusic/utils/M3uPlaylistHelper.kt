package com.codetaker.ammusic.utils

import com.codetaker.ammusic.models.Song
import java.io.File

object M3uPlaylistHelper {

    fun exportToM3u(songs: List<Song>): String {
        val builder = StringBuilder("#EXTM3U\n")
        for (song in songs) {
            val seconds = (song.duration / 1000L).coerceAtLeast(0L)
            val label = listOf(song.artist, song.title)
                .filter { it.isNotBlank() }
                .joinToString(" - ")
                .ifBlank { File(song.filePath).nameWithoutExtension }
            builder.append("#EXTINF:$seconds,$label\n")
            builder.append(song.filePath).append('\n')
        }
        return builder.toString()
    }

    fun parseM3uPaths(content: String): List<String> {
        return content.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .toList()
    }

    fun matchLibraryPaths(m3uPaths: List<String>, librarySongs: List<Song>): List<String> {
        if (m3uPaths.isEmpty() || librarySongs.isEmpty()) return emptyList()
        val exactSet = librarySongs.map { it.filePath }.toHashSet()
        val byFileName = librarySongs.associateBy { File(it.filePath).name.lowercase() }
        val matched = LinkedHashSet<String>()
        for (raw in m3uPaths) {
            if (raw in exactSet) {
                matched.add(raw)
            } else {
                val fileName = File(raw.replace('\\', '/')).name.lowercase()
                byFileName[fileName]?.let { matched.add(it.filePath) }
            }
        }
        return matched.toList()
    }
}
