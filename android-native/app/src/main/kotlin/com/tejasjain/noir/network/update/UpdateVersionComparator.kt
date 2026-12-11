package com.tejasjain.noir.network.update

object UpdateVersionComparator {

    private sealed interface PreToken {
        data class Num(val value: Long) : PreToken
        data class Text(val value: String) : PreToken
    }

    private data class ParsedVersion(
        val coreParts: List<Long>,
        val preRelease: List<PreToken>
    )

    private val BUILD_SUFFIX_REGEX = Regex("-(debug|release)$", RegexOption.IGNORE_CASE)
    private val TOKEN_CHUNK_REGEX = Regex("[0-9]+|[a-zA-Z]+")
    private val PLUS_BUILD_REGEX = Regex("\\+(\\d+)(?:\\D|$)")
    private val BODY_VERSION_CODE_REGEX = Regex(
        """(?im)(?:version[\s_-]*code|build(?:\s*number)?)\s*[:=#]\s*(\d+)"""
    )
    private val SHA256_LINE_REGEX = Regex(
        """(?im)sha[\s_-]*256\s*[:=]\s*([a-f0-9]{64})"""
    )

    fun normalizeVersion(raw: String): String {
        return raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore("+")
            .replace(BUILD_SUFFIX_REGEX, "")
            .trim()
    }

    fun extractVersionCode(tagName: String, releaseName: String?, body: String?): Long? {
        PLUS_BUILD_REGEX.find(tagName)?.groupValues?.getOrNull(1)?.toLongOrNull()
            ?.takeIf { it > 0L }?.let { return it }

        if (!body.isNullOrBlank()) {
            BODY_VERSION_CODE_REGEX.find(body)?.groupValues?.getOrNull(1)?.toLongOrNull()
                ?.takeIf { it > 0L }?.let { return it }
        }

        if (!releaseName.isNullOrBlank()) {
            PLUS_BUILD_REGEX.find(releaseName)?.groupValues?.getOrNull(1)?.toLongOrNull()
                ?.takeIf { it > 0L }?.let { return it }
        }

        return null
    }

    fun extractSha256FromText(text: String?): String? {
        if (text.isNullOrBlank()) return null
        return SHA256_LINE_REGEX.find(text)?.groupValues?.getOrNull(1)?.lowercase()
    }

    /**
     * Compares release [releaseVersionCode] against [installedVersionCode] whenever the release
     * provides a versionCode; falls back to SemVer comparison of [releaseVersionName] vs
     * [installedVersionName] when no explicit versionCode is published on the GitHub Release.
     */
    fun isUpdateAvailable(
        releaseVersionName: String,
        releaseVersionCode: Long?,
        installedVersionName: String,
        installedVersionCode: Long
    ): Boolean {
        if (releaseVersionCode != null && releaseVersionCode > 0L) {
            return releaseVersionCode > installedVersionCode
        }
        return isNewerVersion(releaseVersionName, installedVersionName)
    }

    fun isNewerVersion(candidateVersion: String, installedVersion: String): Boolean {
        return compareVersions(candidateVersion, installedVersion) > 0
    }

    fun compareVersions(left: String, right: String): Int {
        val a = parseVersion(left)
        val b = parseVersion(right)

        val maxCore = maxOf(a.coreParts.size, b.coreParts.size)
        for (i in 0 until maxCore) {
            val av = a.coreParts.getOrElse(i) { 0L }
            val bv = b.coreParts.getOrElse(i) { 0L }
            if (av != bv) return av.compareTo(bv)
        }

        val aStable = a.preRelease.isEmpty()
        val bStable = b.preRelease.isEmpty()
        if (aStable && bStable) return 0
        if (aStable) return 1
        if (bStable) return -1

        val minPre = minOf(a.preRelease.size, b.preRelease.size)
        for (i in 0 until minPre) {
            val ta = a.preRelease[i]
            val tb = b.preRelease[i]
            val cmp = when {
                ta is PreToken.Num && tb is PreToken.Num -> ta.value.compareTo(tb.value)
                ta is PreToken.Num && tb is PreToken.Text -> -1
                ta is PreToken.Text && tb is PreToken.Num -> 1
                ta is PreToken.Text && tb is PreToken.Text -> ta.value.compareTo(tb.value)
                else -> 0
            }
            if (cmp != 0) return cmp
        }
        return a.preRelease.size.compareTo(b.preRelease.size)
    }

    private fun parseVersion(raw: String): ParsedVersion {
        val normalized = normalizeVersion(raw)
        if (normalized.isEmpty()) return ParsedVersion(listOf(0L), emptyList())

        val parts = normalized.split("-", limit = 2)
        val core = parts[0]
            .split(".")
            .map { seg -> seg.filter(Char::isDigit).toLongOrNull() ?: 0L }
            .ifEmpty { listOf(0L) }

        val preTokens = if (parts.size > 1 && parts[1].isNotBlank()) {
            parts[1]
                .split(".", "-", "_")
                .filter { it.isNotBlank() }
                .flatMap { segment ->
                    TOKEN_CHUNK_REGEX.findAll(segment).map { match ->
                        val chunk = match.value
                        val num = chunk.toLongOrNull()
                        if (num != null) PreToken.Num(num) else PreToken.Text(chunk.lowercase())
                    }.toList()
                }
        } else {
            emptyList()
        }

        return ParsedVersion(coreParts = core, preRelease = preTokens)
    }
}
