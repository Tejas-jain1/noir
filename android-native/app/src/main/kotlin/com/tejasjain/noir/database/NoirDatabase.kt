package com.tejasjain.noir.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.tejasjain.noir.database.dao.LikedSongDao
import com.tejasjain.noir.database.dao.ListeningHistoryDao
import com.tejasjain.noir.database.dao.LyricsCacheDao
import com.tejasjain.noir.database.dao.PlaylistDao
import com.tejasjain.noir.database.dao.SongDao
import com.tejasjain.noir.database.entity.LikedSongEntity
import com.tejasjain.noir.database.entity.ListeningHistoryEntity
import com.tejasjain.noir.database.entity.LyricsCacheEntity
import com.tejasjain.noir.database.entity.PlaylistEntity
import com.tejasjain.noir.database.entity.PlaylistTrackCrossRef
import com.tejasjain.noir.database.entity.SongEntity

@Database(
    entities = [
        SongEntity::class,
        PlaylistEntity::class,
        PlaylistTrackCrossRef::class,
        LikedSongEntity::class,
        ListeningHistoryEntity::class,
        LyricsCacheEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class NoirDatabase : RoomDatabase() {
    abstract fun songDao(): SongDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun likedSongDao(): LikedSongDao
    abstract fun listeningHistoryDao(): ListeningHistoryDao
    abstract fun lyricsCacheDao(): LyricsCacheDao

    companion object {
        const val DATABASE_NAME = "noir_music.db"
    }
}
