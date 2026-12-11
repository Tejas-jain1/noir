package com.tejasjain.noir.domain.model

data class LyricLine(
    val timestampMs: Long,
    val text: String
)

data class LyricsDocument(
    val trackId: String,
    val source: String,
    val syncedLines: List<LyricLine> = emptyList(),
    val plainLyrics: String? = null,
    val isInstrumental: Boolean = false
) {
    val hasSyncedLyrics: Boolean
        get() = syncedLines.isNotEmpty()
}
