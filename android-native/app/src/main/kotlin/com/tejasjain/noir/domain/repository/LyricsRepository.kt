package com.tejasjain.noir.domain.repository

import com.tejasjain.noir.domain.model.LyricsDocument
import com.tejasjain.noir.domain.model.Song

interface LyricsRepository {
    suspend fun getLyricsForSong(song: Song): Result<LyricsDocument?>
}
