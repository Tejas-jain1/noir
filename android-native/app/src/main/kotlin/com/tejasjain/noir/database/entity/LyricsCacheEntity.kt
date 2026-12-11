package com.tejasjain.noir.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "lyrics_cache")
data class LyricsCacheEntity(
    @PrimaryKey val trackId: String,
    val source: String,
    val rawLrc: String? = null,
    val plainLyrics: String? = null,
    val isInstrumental: Boolean = false,
    val cachedAtMs: Long = System.currentTimeMillis()
)
