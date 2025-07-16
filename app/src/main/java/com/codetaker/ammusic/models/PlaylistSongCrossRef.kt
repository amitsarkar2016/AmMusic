package com.codetaker.ammusic.models

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "playlist_songs",
    primaryKeys = ["playlistId", "filePath"],
    foreignKeys = [
        ForeignKey(
            entity = Playlist::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["playlistId"]),
        Index(value = ["filePath"]),
    ]
)
data class PlaylistSongCrossRef(
    val playlistId: Long,
    val filePath: String,
    val addedAt: Long = System.currentTimeMillis(),
)
