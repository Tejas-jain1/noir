package com.tejasjain.noir.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "liked_songs",
    foreignKeys = [
        ForeignKey(
            entity = SongEntity::class,
            parentColumns = ["id"],
            childColumns = ["songId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["likedAtMs"])]
)
data class LikedSongEntity(
    @PrimaryKey val songId: String,
    val likedAtMs: Long = System.currentTimeMillis()
)
