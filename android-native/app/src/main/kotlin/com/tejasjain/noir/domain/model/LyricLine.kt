package com.tejasjain.noir.domain.model

data class LyricWord(
    val text: String,
    val startMs: Long,
    val endMs: Long
)

data class LyricLine(
    val timestampMs: Long,
    val text: String,
    val words: List<LyricWord> = emptyList(),
    val isBackground: Boolean = false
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
