package com.tejasjain.noir.core.di

import android.content.Context
import androidx.room.Room
import com.tejasjain.noir.database.NoirDatabase
import com.tejasjain.noir.database.dao.LikedSongDao
import com.tejasjain.noir.database.dao.ListeningHistoryDao
import com.tejasjain.noir.database.dao.LyricsCacheDao
import com.tejasjain.noir.database.dao.PlaylistDao
import com.tejasjain.noir.database.dao.SongDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideNoirDatabase(@ApplicationContext context: Context): NoirDatabase =
        Room.databaseBuilder(
            context,
            NoirDatabase::class.java,
            NoirDatabase.DATABASE_NAME
        )
            .setJournalMode(androidx.room.RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            .build()

    @Provides
    fun provideSongDao(database: NoirDatabase): SongDao = database.songDao()

    @Provides
    fun providePlaylistDao(database: NoirDatabase): PlaylistDao = database.playlistDao()

    @Provides
    fun provideLikedSongDao(database: NoirDatabase): LikedSongDao = database.likedSongDao()

    @Provides
    fun provideListeningHistoryDao(database: NoirDatabase): ListeningHistoryDao = database.listeningHistoryDao()

    @Provides
    fun provideLyricsCacheDao(database: NoirDatabase): LyricsCacheDao = database.lyricsCacheDao()
}
