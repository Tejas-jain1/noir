package com.tejasjain.noir.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "translated_lyrics_cache")
data class TranslatedLyricsEntity(
    @PrimaryKey val cacheKey: String,
    val trackId: String,
    val targetLanguage: String,
    val translatedLinesJson: String,
    val updatedAtMs: Long = System.currentTimeMillis()
)
