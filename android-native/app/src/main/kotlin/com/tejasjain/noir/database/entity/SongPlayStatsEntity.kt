package com.tejasjain.noir.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "song_play_stats",
    indices = [
        Index(value = ["lastPlayedAtMs"]),
        Index(value = ["playCount"])
    ]
)
data class SongPlayStatsEntity(
    @PrimaryKey val trackKey: String,
    val songId: String,
    val title: String,
    val artist: String,
    val album: String,
    val artworkUri: String? = null,
    val playCount: Int = 0,
    val totalListenMs: Long = 0L,
    val lastPlayedAtMs: Long = 0L,
    val morningPlays: Int = 0,
    val afternoonPlays: Int = 0,
    val eveningPlays: Int = 0,
    val nightPlays: Int = 0,
    val skipCount: Int = 0
)
