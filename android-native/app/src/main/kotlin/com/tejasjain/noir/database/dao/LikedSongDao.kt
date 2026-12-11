package com.tejasjain.noir.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.tejasjain.noir.database.entity.LikedSongEntity
import com.tejasjain.noir.database.entity.SongEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LikedSongDao {
    @Query(
        """
        SELECT s.* FROM songs s
        INNER JOIN liked_songs l ON s.id = l.songId
        ORDER BY l.likedAtMs DESC
        """
    )
    fun observeLikedSongs(): Flow<List<SongEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM liked_songs WHERE songId = :songId)")
    fun observeIsLiked(songId: String): Flow<Boolean>

    @Query("SELECT EXISTS(SELECT 1 FROM liked_songs WHERE songId = :songId)")
    suspend fun isLiked(songId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLike(entity: LikedSongEntity)

    @Query("DELETE FROM liked_songs WHERE songId = :songId")
    suspend fun removeLike(songId: String)
}
