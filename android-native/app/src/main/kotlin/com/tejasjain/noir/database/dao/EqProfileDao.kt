package com.tejasjain.noir.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.tejasjain.noir.database.entity.EqProfileEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface EqProfileDao {
    @Query("SELECT * FROM eq_profiles ORDER BY isCustom ASC, createdAtMs DESC")
    fun observeAll(): Flow<List<EqProfileEntity>>

    @Upsert
    suspend fun upsert(entity: EqProfileEntity)

    @Query("DELETE FROM eq_profiles WHERE id = :id")
    suspend fun deleteById(id: String)
}
