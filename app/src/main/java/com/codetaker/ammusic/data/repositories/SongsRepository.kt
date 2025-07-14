package com.codetaker.ammusic.data.repositories

import android.app.Application
import android.provider.MediaStore
import com.codetaker.ammusic.data.local.db.AppDatabase
import com.codetaker.ammusic.models.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SongsRepository @Inject constructor(
    private val context: Application,
    private val appDatabase: AppDatabase,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    init {
        loadSongs()
    }

    val songsList: Flow<List<Song>> = appDatabase.songDao().getAllSongs()

    fun loadSongs() {
        scope.launch {
            _isScanning.value = true
            val songs = fetchSongsFromMediaStore()
            appDatabase.songDao().insertAll(songs)
            _isScanning.value = false
        }
    }

    private fun fetchSongsFromMediaStore(): List<Song> {
        val projection = arrayOf(
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.AudioColumns.ALBUM_ID,
            MediaStore.Audio.Media.DATE_ADDED,
        )
        val selection =
            "${MediaStore.Audio.Media.IS_MUSIC} = 1 AND ${MediaStore.Audio.Media.DURATION} > 10000"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} ASC"

        val uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val cursor = context.contentResolver.query(uri, projection, selection, null, sortOrder)

        val songs = mutableListOf<Song>()
        cursor?.use { c ->
            val titleCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val durationCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val dataCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
            val albumIdCol = c.getColumnIndexOrThrow(MediaStore.Audio.AudioColumns.ALBUM_ID)
            val dateAddedCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)

            while (c.moveToNext()) {
                val data = c.getString(dataCol)
                val supportedExtensions = listOf(".mp3", ".m4a", ".flac", ".wav", ".ogg", ".aac")
                if (supportedExtensions.any { data.endsWith(it, ignoreCase = true) }) {
                    val albumId = c.getLong(albumIdCol)
                    songs.add(
                        Song(
                            title = c.getString(titleCol),
                            artist = c.getString(artistCol),
                            album = c.getString(albumCol),
                            duration = c.getLong(durationCol),
                            dateAdded = c.getLong(dateAddedCol),
                            albumId = albumId,
                            albumArtPath = "content://media/external/audio/albumart/$albumId",
                            filePath = data,
                        )
                    )
                }
            }
        }
        return songs
    }

    fun refreshSongs() {
        scope.launch {
            appDatabase.songDao().deleteAll()
            loadSongs()
        }
    }

    suspend fun searchSongs(query: String): List<Song> {
        return appDatabase.songDao().searchSongs("%$query%")
    }

    suspend fun updateFavoriteStatus(filePath: String, isFavorite: Boolean) {
        appDatabase.songDao().updateFavoriteStatus(filePath, isFavorite)
    }
}
