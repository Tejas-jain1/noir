package com.tejasjain.noir.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.tejasjain.noir.database.entity.TranslatedLyricsEntity

@Dao
interface TranslatedLyricsDao {
    @Query("SELECT * FROM translated_lyrics_cache WHERE cacheKey = :cacheKey LIMIT 1")
    suspend fun getByKey(cacheKey: String): TranslatedLyricsEntity?

    @Upsert
    suspend fun upsert(entity: TranslatedLyricsEntity)
}
