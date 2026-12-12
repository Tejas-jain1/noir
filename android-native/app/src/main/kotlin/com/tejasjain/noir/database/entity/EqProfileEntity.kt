package com.tejasjain.noir.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "eq_profiles")
data class EqProfileEntity(
    @PrimaryKey val id: String,
    val name: String,
    val bandGainsCsv: String,
    val preampDb: Float = 0f,
    val isCustom: Boolean = true,
    val createdAtMs: Long = System.currentTimeMillis()
)
