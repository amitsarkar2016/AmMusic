package com.codetaker.ammusic.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.codetaker.ammusic.models.Song
import kotlinx.coroutines.flow.Flow

@Dao
interface SongDao {
    @Query("SELECT * FROM songs ORDER BY title ASC")
    fun getAllSongs(): Flow<List<Song>>

    @Query("SELECT * FROM songs ORDER BY dateAdded DESC")
    fun getAllSongsByDateAdded(): Flow<List<Song>>

    @Query("SELECT * FROM songs ORDER BY artist ASC")
    fun getAllSongsByArtist(): Flow<List<Song>>

    @Query("SELECT * FROM songs WHERE isFavorite = 1")
    fun getFavoriteSongs(): Flow<List<Song>>

    @Query("SELECT filePath FROM songs WHERE isFavorite = 1")
    suspend fun getFavoriteFilePaths(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(songs: List<Song>)

    @Query("SELECT * FROM songs WHERE title LIKE :query OR artist LIKE :query")
    suspend fun searchSongs(query: String): List<Song>

    @Query("UPDATE songs SET isFavorite = :isFavorite WHERE filePath = :filePath")
    suspend fun updateFavoriteStatus(filePath: String, isFavorite: Boolean)

    @Query("DELETE FROM songs")
    suspend fun deleteAll()
}
