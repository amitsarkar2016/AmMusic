package com.codetaker.ammusic.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.codetaker.ammusic.models.Playlist
import com.codetaker.ammusic.models.PlaylistSongCrossRef
import com.codetaker.ammusic.models.Song
import kotlinx.coroutines.flow.Flow

data class PlaylistWithCount(
    val id: Long,
    val name: String,
    val createdAt: Long,
    val songCount: Int,
)

@Dao
interface PlaylistDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: Playlist): Long

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addSongToPlaylist(crossRef: PlaylistSongCrossRef)

    @Query("DELETE FROM playlist_songs WHERE playlistId = :playlistId AND filePath = :filePath")
    suspend fun removeSongFromPlaylist(playlistId: Long, filePath: String)

    @Query(
        """
        SELECT p.id, p.name, p.createdAt, COUNT(ps.filePath) AS songCount
        FROM playlists p
        LEFT JOIN playlist_songs ps ON p.id = ps.playlistId
        GROUP BY p.id
        ORDER BY p.createdAt DESC
        """
    )
    fun getPlaylistsWithCount(): Flow<List<PlaylistWithCount>>

    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    suspend fun getAllPlaylistsOnce(): List<Playlist>

    @Query(
        """
        SELECT s.* FROM songs s
        INNER JOIN playlist_songs ps ON s.filePath = ps.filePath
        WHERE ps.playlistId = :playlistId
        ORDER BY ps.addedAt ASC
        """
    )
    fun getSongsForPlaylist(playlistId: Long): Flow<List<Song>>

    @Query(
        """
        SELECT s.* FROM songs s
        INNER JOIN playlist_songs ps ON s.filePath = ps.filePath
        WHERE ps.playlistId = :playlistId
        ORDER BY ps.addedAt ASC
        """
    )
    suspend fun getSongsForPlaylistOnce(playlistId: Long): List<Song>
}
