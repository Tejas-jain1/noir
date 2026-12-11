package com.tejasjain.noir.data.mapper

import com.tejasjain.noir.database.dao.ListeningHistoryWithSong
import com.tejasjain.noir.database.dao.PlaylistSummaryRow
import com.tejasjain.noir.database.entity.PlaylistEntity
import com.tejasjain.noir.database.entity.SongEntity
import com.tejasjain.noir.domain.model.AudioSource
import com.tejasjain.noir.domain.model.ListeningHistoryItem
import com.tejasjain.noir.domain.model.Playlist
import com.tejasjain.noir.domain.model.Song

fun SongEntity.toDomain(): Song = Song(
    id = id,
    title = title,
    artist = artist,
    album = album,
    durationMs = durationMs,
    contentUri = contentUri,
    artworkUri = artworkUri,
    mimeType = mimeType,
    dateAddedSec = dateAddedSec,
    trackNumber = trackNumber,
    year = year,
    source = runCatching { AudioSource.valueOf(source) }.getOrDefault(AudioSource.IMPORTED_METADATA)
)

fun Song.toEntity(nowMs: Long = System.currentTimeMillis()): SongEntity = SongEntity(
    id = id,
    title = title,
    artist = artist,
    album = album,
    durationMs = durationMs,
    contentUri = contentUri,
    artworkUri = artworkUri,
    mimeType = mimeType,
    dateAddedSec = dateAddedSec,
    trackNumber = trackNumber,
    year = year,
    source = source.name,
    updatedAtMs = nowMs
)

fun PlaylistSummaryRow.toDomain(): Playlist = Playlist(
    id = id,
    name = name,
    description = description,
    coverUri = coverUri,
    sourceType = sourceType,
    trackCount = trackCount,
    createdAtMs = createdAtMs,
    updatedAtMs = updatedAtMs
)

fun PlaylistEntity.toDomain(trackCount: Int = 0): Playlist = Playlist(
    id = id,
    name = name,
    description = description,
    coverUri = coverUri,
    sourceType = sourceType,
    trackCount = trackCount,
    createdAtMs = createdAtMs,
    updatedAtMs = updatedAtMs
)

fun ListeningHistoryWithSong.toDomain(): ListeningHistoryItem = ListeningHistoryItem(
    id = historyId,
    song = song.toDomain(),
    playedAtMs = playedAtMs,
    progressMs = progressMs
)
