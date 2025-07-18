package com.codetaker.ammusic.data.repositories

import android.app.Application
import android.provider.MediaStore
import androidx.room.withTransaction
import com.codetaker.ammusic.data.local.db.AppDatabase
import com.codetaker.ammusic.data.local.db.SongPlaybackStats
import com.codetaker.ammusic.models.Song
import com.codetaker.ammusic.utils.PreferencesManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SongsRepository @Inject constructor(
    private val context: Application,
    private val appDatabase: AppDatabase,
    private val preferencesManager: PreferencesManager,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncMutex = Mutex()
    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    init {
        loadSongs()
    }

    val songsList: Flow<List<Song>> = appDatabase.songDao().getAllSongs()

    fun loadSongs() {
        scope.launch {
            syncSongs(replaceAll = false)
        }
    }

    fun refreshSongs() {
        scope.launch {
            syncSongs(replaceAll = true)
        }
    }

    private suspend fun syncSongs(replaceAll: Boolean) {
        syncMutex.withLock {
            _isScanning.value = true
            try {
                val dao = appDatabase.songDao()
                val statsByPath = dao.getSongPlaybackStats().associateBy { it.filePath }
                val minDurationMs = preferencesManager.getMinDurationSecOnce() * 1000L
                val excludedFolders = preferencesManager.getExcludedFoldersOnce()
                val songs = fetchSongsFromMediaStore(statsByPath, minDurationMs, excludedFolders)
                appDatabase.withTransaction {
                    if (replaceAll) {
                        dao.deleteAll()
                    }
                    dao.insertAll(songs)
                }
            } finally {
                _isScanning.value = false
            }
        }
    }

    private fun fetchSongsFromMediaStore(
        statsByPath: Map<String, SongPlaybackStats>,
        minDurationMs: Long,
        excludedFolders: Set<String>,
    ): List<Song> {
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
            "${MediaStore.Audio.Media.IS_MUSIC} = 1 AND ${MediaStore.Audio.Media.DURATION} >= ?"
        val selectionArgs = arrayOf(minDurationMs.toString())
        val sortOrder = "${MediaStore.Audio.Media.TITLE} ASC"

        val uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val cursor = try {
            context.contentResolver.query(uri, projection, selection, selectionArgs, sortOrder)
        } catch (_: SecurityException) {
            return emptyList()
        }

        val songs = mutableListOf<Song>()
        val supportedExtensions = listOf(".mp3", ".m4a", ".flac", ".wav", ".ogg", ".aac")
        cursor?.use { c ->
            val titleCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val durationCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val dataCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
            val albumIdCol = c.getColumnIndexOrThrow(MediaStore.Audio.AudioColumns.ALBUM_ID)
            val dateAddedCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)

            while (c.moveToNext()) {
                val data = c.getString(dataCol) ?: continue
                if (!supportedExtensions.any { data.endsWith(it, ignoreCase = true) }) continue
                val parentPath = File(data).parent.orEmpty()
                if (excludedFolders.any { excluded ->
                        parentPath.equals(excluded, ignoreCase = true) ||
                            parentPath.startsWith("$excluded${File.separator}", ignoreCase = true)
                    }
                ) continue

                val albumId = c.getLong(albumIdCol)
                val stats = statsByPath[data]
                songs.add(
                    Song(
                        title = c.getString(titleCol).orEmpty(),
                        artist = c.getString(artistCol).orEmpty(),
                        album = c.getString(albumCol).orEmpty(),
                        duration = c.getLong(durationCol),
                        dateAdded = c.getLong(dateAddedCol),
                        albumId = albumId,
                        albumArtPath = "content://media/external/audio/albumart/$albumId",
                        filePath = data,
                        isFavorite = stats?.isFavorite ?: false,
                        playCount = stats?.playCount ?: 0,
                        lastPlayedAt = stats?.lastPlayedAt ?: 0L,
                    )
                )
            }
        }
        return songs
    }

    suspend fun getAllSongsOnce(): List<Song> = appDatabase.songDao().getAllSongsOnce()

    suspend fun searchSongs(query: String): List<Song> {
        return appDatabase.songDao().searchSongs("%$query%")
    }

    suspend fun updateFavoriteStatus(filePath: String, isFavorite: Boolean) {
        appDatabase.songDao().updateFavoriteStatus(filePath, isFavorite)
    }

    suspend fun recordSongPlayed(filePath: String) {
        appDatabase.songDao().recordSongPlayed(filePath, System.currentTimeMillis())
    }
}
