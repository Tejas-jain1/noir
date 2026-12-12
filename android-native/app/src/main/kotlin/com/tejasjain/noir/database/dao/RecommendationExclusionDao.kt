package com.tejasjain.noir.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.tejasjain.noir.database.entity.RecommendationExclusionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RecommendationExclusionDao {
    @Query("SELECT * FROM recommendation_exclusions ORDER BY excludedAtMs DESC")
    fun observeAll(): Flow<List<RecommendationExclusionEntity>>

    @Query("SELECT * FROM recommendation_exclusions")
    suspend fun getAll(): List<RecommendationExclusionEntity>

    @Upsert
    suspend fun upsert(entity: RecommendationExclusionEntity)

    @Query("DELETE FROM recommendation_exclusions WHERE trackKey = :trackKey")
    suspend fun removeByKey(trackKey: String)
}
