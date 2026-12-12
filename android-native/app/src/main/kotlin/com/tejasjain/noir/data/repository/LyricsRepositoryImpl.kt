package com.tejasjain.noir.data.repository

import com.tejasjain.noir.database.dao.LyricsCacheDao
import com.tejasjain.noir.database.entity.LyricsCacheEntity
import com.tejasjain.noir.domain.model.LyricsDocument
import com.tejasjain.noir.domain.model.Song
import com.tejasjain.noir.domain.repository.LyricsRepository
import com.tejasjain.noir.network.lyrics.LrcLibApi
import com.tejasjain.noir.network.lyrics.LrcParser
import com.tejasjain.noir.network.lyrics.MultiProviderLyricsApi
import com.tejasjain.noir.network.saavn.SaavnApi
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LyricsRepositoryImpl @Inject constructor(
    private val lrcLibApi: LrcLibApi,
    private val multiProviderLyricsApi: MultiProviderLyricsApi,
    private val saavnApi: SaavnApi,
    private val lyricsCacheDao: LyricsCacheDao
) : LyricsRepository {

    override suspend fun getLyricsForSong(song: Song): Result<LyricsDocument?> = runCatching {
        val cached = lyricsCacheDao.getByTrackId(song.id)
        if (cached != null) {
            return@runCatching LyricsDocument(
                trackId = song.id,
                source = cached.source,
                syncedLines = LrcParser.parse(cached.rawLrc, song.durationMs),
                plainLyrics = cached.plainLyrics,
                isInstrumental = cached.isInstrumental
            )
        }

        val remoteLrc = runCatching {
            lrcLibApi.fetchLyrics(
                title = song.title,
                artist = song.artist,
                durationMs = song.durationMs
            )
        }.getOrNull()

        if (remoteLrc != null &&
            (!remoteLrc.syncedLyrics.isNullOrBlank() || !remoteLrc.plainLyrics.isNullOrBlank() || remoteLrc.instrumental)
        ) {
            lyricsCacheDao.upsert(
                LyricsCacheEntity(
                    trackId = song.id,
                    source = "lrclib",
                    rawLrc = remoteLrc.syncedLyrics,
                    plainLyrics = remoteLrc.plainLyrics,
                    isInstrumental = remoteLrc.instrumental
                )
            )
            return@runCatching LyricsDocument(
                trackId = song.id,
                source = "lrclib",
                syncedLines = LrcParser.parse(remoteLrc.syncedLyrics, song.durationMs),
                plainLyrics = remoteLrc.plainLyrics,
                isInstrumental = remoteLrc.instrumental
            )
        }

        val waterfall = runCatching {
            multiProviderLyricsApi.fetchFromWaterfall(
                title = song.title,
                artist = song.artist,
                album = song.album,
                durationMs = song.durationMs
            )
        }.getOrNull()

        if (waterfall != null) {
            lyricsCacheDao.upsert(
                LyricsCacheEntity(
                    trackId = song.id,
                    source = waterfall.source,
                    rawLrc = waterfall.syncedLrc,
                    plainLyrics = waterfall.plainLyrics,
                    isInstrumental = waterfall.isInstrumental
                )
            )
            return@runCatching LyricsDocument(
                trackId = song.id,
                source = waterfall.source,
                syncedLines = LrcParser.parse(waterfall.syncedLrc, song.durationMs),
                plainLyrics = waterfall.plainLyrics,
                isInstrumental = waterfall.isInstrumental
            )
        }

        if (song.isStreaming) {
            val saavnPlain = runCatching { saavnApi.getLyrics(song.id) }.getOrNull()
            if (!saavnPlain.isNullOrBlank()) {
                lyricsCacheDao.upsert(
                    LyricsCacheEntity(
                        trackId = song.id,
                        source = "jiosaavn",
                        rawLrc = null,
                        plainLyrics = saavnPlain,
                        isInstrumental = false
                    )
                )
                return@runCatching LyricsDocument(
                    trackId = song.id,
                    source = "jiosaavn",
                    syncedLines = emptyList(),
                    plainLyrics = saavnPlain,
                    isInstrumental = false
                )
            }
        }

        null
    }
}
