package com.codetaker.ammusic.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.codetaker.ammusic.models.Song
import kotlinx.coroutines.flow.Flow

data class SongPlaybackStats(
    val filePath: String,
    val isFavorite: Boolean,
    val playCount: Int,
    val lastPlayedAt: Long,
)

@Dao
interface SongDao {
    @Query("SELECT * FROM songs ORDER BY title ASC")
    fun getAllSongs(): Flow<List<Song>>

    @Query("SELECT * FROM songs ORDER BY dateAdded DESC")
    fun getAllSongsByDateAdded(): Flow<List<Song>>

    @Query("SELECT * FROM songs ORDER BY artist ASC")
    fun getAllSongsByArtist(): Flow<List<Song>>

    @Query("SELECT * FROM songs WHERE isFavorite = 1 ORDER BY title ASC")
    fun getFavoriteSongs(): Flow<List<Song>>

    @Query("SELECT * FROM songs WHERE playCount > 0 ORDER BY playCount DESC, lastPlayedAt DESC")
    fun getMostPlayedSongs(): Flow<List<Song>>

    @Query("SELECT * FROM songs WHERE lastPlayedAt > 0 ORDER BY lastPlayedAt DESC")
    fun getRecentlyPlayedSongs(): Flow<List<Song>>

    @Query("SELECT * FROM songs")
    suspend fun getAllSongsOnce(): List<Song>

    @Query("SELECT filePath, isFavorite, playCount, lastPlayedAt FROM songs")
    suspend fun getSongPlaybackStats(): List<SongPlaybackStats>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(songs: List<Song>)

    @Query("SELECT * FROM songs WHERE title LIKE :query OR artist LIKE :query OR album LIKE :query")
    suspend fun searchSongs(query: String): List<Song>

    @Query("UPDATE songs SET isFavorite = :isFavorite WHERE filePath = :filePath")
    suspend fun updateFavoriteStatus(filePath: String, isFavorite: Boolean)

    @Query("UPDATE songs SET playCount = playCount + 1, lastPlayedAt = :playedAt WHERE filePath = :filePath")
    suspend fun recordSongPlayed(filePath: String, playedAt: Long)

    @Query("DELETE FROM songs")
    suspend fun deleteAll()
}
