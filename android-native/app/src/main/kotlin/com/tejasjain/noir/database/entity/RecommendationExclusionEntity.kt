package com.tejasjain.noir.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "recommendation_exclusions")
data class RecommendationExclusionEntity(
    @PrimaryKey val trackKey: String,
    val title: String,
    val artist: String,
    val excludedAtMs: Long = System.currentTimeMillis()
)
