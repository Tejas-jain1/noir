package com.tejasjain.noir.core.util

object MetadataCleaner {
    private val PAREN_NOISE = Regex(
        "(?i)\\s*[(\\[](official\\s*(video|audio|music\\s*video|lyric\\s*video)|lyrics?|hd|4k|visualizer|remaster(ed)?(\\s+\\d{4})?|audio|video|from\\s+[^)\\]]+)[)\\]]"
    )
    private val FEAT_NOISE = Regex("(?i)\\s*[(\\[]?(feat\\.|ft\\.|featuring)\\s+[^)\\]-]+")
    private val DASH_NOISE = Regex("(?i)\\s*-\\s*(official\\s*(video|audio)|lyric\\s*video|audio|video|topic).*")
    private val TOPIC_SUFFIX = Regex("(?i)\\s*-\\s*topic$")
    private val MULTI_SPACE = Regex("\\s+")

    fun cleanTitle(rawTitle: String): String =
        rawTitle
            .replace(PAREN_NOISE, "")
            .replace(FEAT_NOISE, "")
            .replace(DASH_NOISE, "")
            .replace(MULTI_SPACE, " ")
            .trim()
            .ifEmpty { rawTitle.trim() }

    fun cleanArtist(rawArtist: String): String =
        rawArtist
            .substringBefore(",")
            .substringBefore("&")
            .replace(TOPIC_SUFFIX, "")
            .replace(Regex("\\s*\\(.*\\)"), "")
            .replace(MULTI_SPACE, " ")
            .trim()
            .ifEmpty { rawArtist.trim() }

    fun extractSoundtrackName(rawTitle: String): String? {
        val match = Regex("(?i)\\(From\\s+[\"']?([^)\"']+)[\"']?\\)").find(rawTitle)
        return match?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
    }
}
