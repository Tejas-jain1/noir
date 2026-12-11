package com.tejasjain.noir.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "songs",
    indices = [
        Index(value = ["title"]),
        Index(value = ["artist"]),
        Index(value = ["album"])
    ]
)
data class SongEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val durationMs: Long = 0L,
    val contentUri: String = "",
    val artworkUri: String? = null,
    val mimeType: String? = null,
    val dateAddedSec: Long = 0L,
    val trackNumber: Int = 0,
    val year: Int = 0,
    val source: String = "LOCAL_DEVICE",
    val updatedAtMs: Long = System.currentTimeMillis()
)
