package com.tejasjain.noir.network.lyrics

import com.tejasjain.noir.domain.model.LyricLine
import com.tejasjain.noir.domain.model.LyricWord

object LrcParser {
    private val TIMESTAMP_REGEX = Regex("\\[(\\d{1,3}):(\\d{2})(?:\\.(\\d{1,3}))?]")
    private val WORD_TIMESTAMP_REGEX = Regex("<(\\d{1,3}):(\\d{2})(?:\\.(\\d{1,3}))?>([^<]*)")
    private val OFFSET_REGEX = Regex("^\\[offset:\\s*([+-]?\\d+)\\s*]", RegexOption.IGNORE_CASE)

    fun parse(rawLrc: String?, fallbackDurationMs: Long = 0L): List<LyricLine> {
        if (rawLrc.isNullOrBlank()) return emptyList()
        val lines = rawLrc.lines()
        var offsetMs = 0L
        for (raw in lines) {
            val match = OFFSET_REGEX.find(raw.trim())
            if (match != null) {
                offsetMs = match.groupValues[1].toLongOrNull() ?: 0L
                break
            }
        }

        val parsed = mutableListOf<LyricLine>()
        for (raw in lines) {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) continue
            val matches = TIMESTAMP_REGEX.findAll(trimmed).toList()
            if (matches.isEmpty()) continue

            val rawBody = trimmed.replace(TIMESTAMP_REGEX, "").trim()
            val hasWordTags = WORD_TIMESTAMP_REGEX.containsMatchIn(rawBody)
            val cleanText = rawBody.replace(Regex("<\\d{1,3}:\\d{2}(?:\\.\\d{1,3})?>"), "").trim()
            val isBg = (cleanText.startsWith("(") && cleanText.endsWith(")")) ||
                rawBody.startsWith("[bg:", ignoreCase = true)

            for (match in matches) {
                val timeMs = parseTimeParts(
                    match.groupValues[1],
                    match.groupValues[2],
                    match.groupValues[3],
                    offsetMs
                )
                val explicitWords = if (hasWordTags) {
                    parseWordTokens(rawBody, offsetMs, timeMs)
                } else {
                    emptyList()
                }
                parsed += LyricLine(
                    timestampMs = timeMs,
                    text = cleanText,
                    words = explicitWords,
                    isBackground = isBg
                )
            }
        }

        val sorted = parsed.sortedBy { it.timestampMs }
            .filterIndexed { index, line -> !(index == 0 && line.text.isBlank()) }

        return enrichMissingWordTimings(sorted, fallbackDurationMs)
    }

    private fun parseTimeParts(minStr: String, secStr: String, fracStr: String, offsetMs: Long): Long {
        val mins = minStr.toLongOrNull() ?: 0L
        val secs = secStr.toLongOrNull() ?: 0L
        val fracMs = when (fracStr.length) {
            0 -> 0L
            1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
            2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
            else -> fracStr.take(3).toLongOrNull() ?: 0L
        }
        return (mins * 60_000L + secs * 1_000L + fracMs + offsetMs).coerceAtLeast(0L)
    }

    private fun parseWordTokens(body: String, offsetMs: Long, lineStartMs: Long): List<LyricWord> {
        val matches = WORD_TIMESTAMP_REGEX.findAll(body).toList()
        if (matches.isEmpty()) return emptyList()
        val rawTimed = matches.mapNotNull { m ->
            val t = parseTimeParts(m.groupValues[1], m.groupValues[2], m.groupValues[3], offsetMs)
            val txt = m.groupValues[4].trim()
            if (txt.isEmpty()) null else t to txt
        }
        if (rawTimed.isEmpty()) return emptyList()
        return rawTimed.mapIndexed { idx, (startMs, txt) ->
            val safeStart = startMs.coerceAtLeast(lineStartMs)
            val nextStart = rawTimed.getOrNull(idx + 1)?.first ?: (safeStart + (txt.length * 95L).coerceIn(220L, 900L))
            LyricWord(
                text = txt,
                startMs = safeStart,
                endMs = nextStart.coerceAtLeast(safeStart + 120L)
            )
        }
    }

    private fun enrichMissingWordTimings(lines: List<LyricLine>, fallbackDurationMs: Long): List<LyricLine> {
        if (lines.isEmpty()) return lines
        return lines.mapIndexed { idx, line ->
            if (line.words.isNotEmpty() || line.text.isBlank()) {
                line
            } else {
                val nextLineStart = lines.getOrNull(idx + 1)?.timestampMs
                    ?: if (fallbackDurationMs > line.timestampMs) fallbackDurationMs else (line.timestampMs + 3600L)
                val lineSpan = (nextLineStart - line.timestampMs).coerceIn(650L, 6500L)
                val tokens = line.text.split(Regex("\\s+")).filter { it.isNotBlank() }
                if (tokens.isEmpty()) {
                    line
                } else {
                    val totalChars = tokens.sumOf { it.length.coerceAtLeast(1) }.coerceAtLeast(1)
                    var cursor = line.timestampMs
                    val words = tokens.mapIndexed { wIdx, word ->
                        val weight = word.length.coerceAtLeast(1).toFloat() / totalChars.toFloat()
                        val wordDur = if (wIdx == tokens.lastIndex) {
                            (line.timestampMs + lineSpan - cursor).coerceAtLeast(160L)
                        } else {
                            (lineSpan * weight).toLong().coerceAtLeast(140L)
                        }
                        val item = LyricWord(text = word, startMs = cursor, endMs = cursor + wordDur)
                        cursor += wordDur
                        item
                    }
                    line.copy(words = words)
                }
            }
        }
    }

    fun findActiveLineIndex(lines: List<LyricLine>, positionMs: Long): Int {
        if (lines.isEmpty() || positionMs < lines.first().timestampMs) return -1
        var low = 0
        var high = lines.lastIndex
        var candidate = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (lines[mid].timestampMs <= positionMs) {
                candidate = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return candidate
    }
}
