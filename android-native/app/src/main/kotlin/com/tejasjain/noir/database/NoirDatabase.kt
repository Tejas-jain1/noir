package com.tejasjain.noir.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.tejasjain.noir.database.dao.DownloadedSongDao
import com.tejasjain.noir.database.dao.EqProfileDao
import com.tejasjain.noir.database.dao.LikedSongDao
import com.tejasjain.noir.database.dao.ListeningHistoryDao
import com.tejasjain.noir.database.dao.LyricsCacheDao
import com.tejasjain.noir.database.dao.PlaylistDao
import com.tejasjain.noir.database.dao.RecommendationExclusionDao
import com.tejasjain.noir.database.dao.SongDao
import com.tejasjain.noir.database.dao.SongPlayStatsDao
import com.tejasjain.noir.database.dao.TranslatedLyricsDao
import com.tejasjain.noir.database.entity.DownloadedSongEntity
import com.tejasjain.noir.database.entity.EqProfileEntity
import com.tejasjain.noir.database.entity.LikedSongEntity
import com.tejasjain.noir.database.entity.ListeningHistoryEntity
import com.tejasjain.noir.database.entity.LyricsCacheEntity
import com.tejasjain.noir.database.entity.PlaylistEntity
import com.tejasjain.noir.database.entity.PlaylistTrackCrossRef
import com.tejasjain.noir.database.entity.RecommendationExclusionEntity
import com.tejasjain.noir.database.entity.SongEntity
import com.tejasjain.noir.database.entity.SongPlayStatsEntity
import com.tejasjain.noir.database.entity.TranslatedLyricsEntity

@Database(
    entities = [
        SongEntity::class,
        PlaylistEntity::class,
        PlaylistTrackCrossRef::class,
        LikedSongEntity::class,
        ListeningHistoryEntity::class,
        LyricsCacheEntity::class,
        SongPlayStatsEntity::class,
        RecommendationExclusionEntity::class,
        DownloadedSongEntity::class,
        EqProfileEntity::class,
        TranslatedLyricsEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class NoirDatabase : RoomDatabase() {
    abstract fun songDao(): SongDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun likedSongDao(): LikedSongDao
    abstract fun listeningHistoryDao(): ListeningHistoryDao
    abstract fun lyricsCacheDao(): LyricsCacheDao
    abstract fun songPlayStatsDao(): SongPlayStatsDao
    abstract fun recommendationExclusionDao(): RecommendationExclusionDao
    abstract fun downloadedSongDao(): DownloadedSongDao
    abstract fun eqProfileDao(): EqProfileDao
    abstract fun translatedLyricsDao(): TranslatedLyricsDao

    companion object {
        const val DATABASE_NAME = "noir_music.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `song_play_stats` (
                        `trackKey` TEXT NOT NULL,
                        `songId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `artist` TEXT NOT NULL,
                        `album` TEXT NOT NULL,
                        `artworkUri` TEXT,
                        `playCount` INTEGER NOT NULL,
                        `totalListenMs` INTEGER NOT NULL,
                        `lastPlayedAtMs` INTEGER NOT NULL,
                        `morningPlays` INTEGER NOT NULL,
                        `afternoonPlays` INTEGER NOT NULL,
                        `eveningPlays` INTEGER NOT NULL,
                        `nightPlays` INTEGER NOT NULL,
                        `skipCount` INTEGER NOT NULL,
                        PRIMARY KEY(`trackKey`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_song_play_stats_lastPlayedAtMs` ON `song_play_stats` (`lastPlayedAtMs`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_song_play_stats_playCount` ON `song_play_stats` (`playCount`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `recommendation_exclusions` (
                        `trackKey` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `artist` TEXT NOT NULL,
                        `excludedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`trackKey`)
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `downloaded_songs` (
                        `songId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `artist` TEXT NOT NULL,
                        `album` TEXT NOT NULL,
                        `durationMs` INTEGER NOT NULL,
                        `localFilePath` TEXT NOT NULL,
                        `artworkUri` TEXT,
                        `fileSizeBytes` INTEGER NOT NULL,
                        `qualityLabel` TEXT NOT NULL,
                        `isAutoDownload` INTEGER NOT NULL,
                        `downloadedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`songId`)
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `eq_profiles` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `bandGainsCsv` TEXT NOT NULL,
                        `preampDb` REAL NOT NULL,
                        `isCustom` INTEGER NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `translated_lyrics_cache` (
                        `cacheKey` TEXT NOT NULL,
                        `trackId` TEXT NOT NULL,
                        `targetLanguage` TEXT NOT NULL,
                        `translatedLinesJson` TEXT NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`cacheKey`)
                    )
                    """.trimIndent()
                )
            }
        }
    }
}
