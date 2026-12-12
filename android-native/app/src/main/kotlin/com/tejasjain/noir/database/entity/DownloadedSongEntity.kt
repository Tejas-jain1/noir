package com.tejasjain.noir.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "downloaded_songs")
data class DownloadedSongEntity(
    @PrimaryKey val songId: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val durationMs: Long = 0L,
    val localFilePath: String,
    val artworkUri: String? = null,
    val fileSizeBytes: Long = 0L,
    val qualityLabel: String = "320 kbps",
    val isAutoDownload: Boolean = false,
    val downloadedAtMs: Long = System.currentTimeMillis()
)
