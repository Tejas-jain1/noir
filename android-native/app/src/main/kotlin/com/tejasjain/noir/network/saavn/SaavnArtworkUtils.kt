package com.tejasjain.noir.network.saavn

import java.util.concurrent.ConcurrentHashMap
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull

data class CanonicalArtworkResult(
    val thumbnail: String,
    val album: String,
    val albumId: String = ""
)

data class FeaturedArtistEntry(
    val id: String,
    val name: String,
    val monthlyListeners: String,
    val genre: String,
    val portraitUrl: String
)

object SaavnArtworkUtils {

    private val canonicalPosterCache = ConcurrentHashMap<String, CanonicalArtworkResult>()
    private val trackArtworkCache = ConcurrentHashMap<String, String>()

    private val HTML_NAMED_ENTITIES = mapOf(
        "&amp;" to "&",
        "&lt;" to "<",
        "&gt;" to ">",
        "&quot;" to "\"",
        "&#039;" to "'",
        "&#39;" to "'",
        "&apos;" to "'",
        "&hellip;" to "...",
        "&nbsp;" to " "
    )

    private val NUMERIC_ENTITY_REGEX = Regex("&#(\\d+);")
    private val HEX_ENTITY_REGEX = Regex("&#x([0-9a-fA-F]+);")

    private val FILM_MARKER_REGEX = Regex(
        """[(\[](?:(?:feat\.?|ft\.?)[^)"'\u201c\u201d\u2018\u2019\]]*\s+)?from\s+["'\u201c\u2018]?([^)"'\u201d\u2019\]]+)["'\u201d\u2019]?[)\]]""",
        RegexOption.IGNORE_CASE
    )

    private val COMPILATION_ALBUM_REGEX = Regex(
        """\b(?:best\s+of|hits\s+of|top\s+(?:bollywood\s+)?hits|romantic\s+(?:classics\s+)?hits|collection\s+of|collection|classics?\s+hits|bollywood\s+hits|world\s+music\s+day|valentines?|anniversary|celebration|mashup|remix\s+collection|winter\s+diaries|heartbeats|trending\s+love|thodi\s+dhoop|super\s+hits|greatest\s+hits|love\s+hits|romantic\s+collection)\b""",
        RegexOption.IGNORE_CASE
    )

    val FEATURED_ARTISTS_POOL = listOf(
        FeaturedArtistEntry(
            id = "art-arijit",
            name = "Arijit Singh",
            monthlyListeners = "52.7M",
            genre = "Bollywood / Romantic",
            portraitUrl = "https://c.saavncdn.com/artists/Arijit_Singh_004_20241118063717_500x500.jpg"
        ),
        FeaturedArtistEntry(
            id = "art-diljit",
            name = "Diljit Dosanjh",
            monthlyListeners = "31.4M",
            genre = "Punjabi / Pop",
            portraitUrl = "https://c.saavncdn.com/artists/Diljit_Dosanjh_005_20231025073054_500x500.jpg"
        ),
        FeaturedArtistEntry(
            id = "art-ap-dhillon",
            name = "AP Dhillon",
            monthlyListeners = "22.8M",
            genre = "Punjabi / Hip-Hop",
            portraitUrl = "https://c.saavncdn.com/artists/AP_Dhillon_004_20251023102150_500x500.jpg"
        ),
        FeaturedArtistEntry(
            id = "art-taylor-swift",
            name = "Taylor Swift",
            monthlyListeners = "98.5M",
            genre = "Pop / Country",
            portraitUrl = "https://c.saavncdn.com/artists/Taylor_Swift_003_20200226074119_500x500.jpg"
        ),
        FeaturedArtistEntry(
            id = "art-the-weeknd",
            name = "The Weeknd",
            monthlyListeners = "112.4M",
            genre = "R&B / Synthwave",
            portraitUrl = "https://c.saavncdn.com/artists/The_Weeknd_002_20241003071400_500x500.jpg"
        ),
        FeaturedArtistEntry(
            id = "art-sidhu",
            name = "Sidhu Moose Wala",
            monthlyListeners = "26.9M",
            genre = "Punjabi / Hip-Hop",
            portraitUrl = "https://c.saavncdn.com/artists/Sidhu_Moose_Wala_004_20250617183705_500x500.jpg"
        ),
        FeaturedArtistEntry(
            id = "art-shreya",
            name = "Shreya Ghoshal",
            monthlyListeners = "38.2M",
            genre = "Bollywood / Classical",
            portraitUrl = "https://c.saavncdn.com/artists/Shreya_Ghoshal_007_20241101074144_500x500.jpg"
        ),
        FeaturedArtistEntry(
            id = "art-pritam",
            name = "Pritam",
            monthlyListeners = "44.1M",
            genre = "Bollywood / Composer",
            portraitUrl = "https://c.saavncdn.com/artists/Pritam_Chakraborty-20170711073326_500x500.jpg"
        ),
        FeaturedArtistEntry(
            id = "art-billie",
            name = "Billie Eilish",
            monthlyListeners = "104.9M",
            genre = "Alt-Pop / Indie",
            portraitUrl = "https://c.saavncdn.com/artists/Billie_Eilish_20190211151539_500x500.jpg"
        ),
        FeaturedArtistEntry(
            id = "art-dua-lipa",
            name = "Dua Lipa",
            monthlyListeners = "88.1M",
            genre = "Dance-Pop",
            portraitUrl = "https://c.saavncdn.com/artists/Dua_Lipa_004_20231120090922_500x500.jpg"
        ),
        FeaturedArtistEntry(
            id = "art-anuv-jain",
            name = "Anuv Jain",
            monthlyListeners = "18.6M",
            genre = "Indie / Acoustic",
            portraitUrl = "https://c.saavncdn.com/artists/Anuv_Jain_001_20231206073013_500x500.jpg"
        ),
        FeaturedArtistEntry(
            id = "art-atif-aslam",
            name = "Atif Aslam",
            monthlyListeners = "35.2M",
            genre = "Sufi / Romantic",
            portraitUrl = "https://c.saavncdn.com/artists/Atif_Aslam_500x500.jpg"
        ),
        FeaturedArtistEntry(
            id = "art-karan-aujla",
            name = "Karan Aujla",
            monthlyListeners = "21.5M",
            genre = "Punjabi / Rap",
            portraitUrl = "https://c.saavncdn.com/artists/Karan_Aujla_002_20230818073541_500x500.jpg"
        ),
        FeaturedArtistEntry(
            id = "art-badshah",
            name = "Badshah",
            monthlyListeners = "29.4M",
            genre = "Commercial / Hip-Hop",
            portraitUrl = "https://c.saavncdn.com/artists/Badshah_005_20230609074026_500x500.jpg"
        ),
        FeaturedArtistEntry(
            id = "art-coldplay",
            name = "Coldplay",
            monthlyListeners = "84.3M",
            genre = "Alt-Rock / Pop",
            portraitUrl = "https://c.saavncdn.com/artists/Coldplay_002_20241003070447_500x500.jpg"
        )
    )

    fun decodeHtml(html: String?): String {
        if (html.isNullOrBlank()) return ""
        var out: String = html
        HTML_NAMED_ENTITIES.forEach { (entity, replacement) ->
            out = out.replace(entity, replacement)
        }
        out = NUMERIC_ENTITY_REGEX.replace(out) { match ->
            val code = match.groupValues[1].toIntOrNull()
            if (code != null && code in 32..65535) code.toChar().toString() else match.value
        }
        out = HEX_ENTITY_REGEX.replace(out) { match ->
            val code = match.groupValues[1].toIntOrNull(16)
            if (code != null && code in 32..65535) code.toChar().toString() else match.value
        }
        return out.trim()
    }

    /**
     * Normalizes an artwork URL to 500x500 high-resolution HTTPS poster artwork.
     * Filters out generic JioSaavn placeholder graphics.
     */
    fun getHighResArtworkUrl(rawUrl: String?): String? {
        if (rawUrl.isNullOrBlank()) return null
        val trimmed = rawUrl.replace("&amp;", "&").trim()
        if (trimmed.isEmpty()) return null
        val lower = trimmed.lowercase()
        if (lower.contains("default") ||
            lower.contains("artist_150x150.png") ||
            lower.contains("artist-default") ||
            lower.contains("album-default")
        ) {
            return null
        }
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) return null

        return trimmed
            .replaceFirst("http://", "https://", ignoreCase = true)
            .replace("150x150", "500x500")
            .replace("50x50", "500x500")
    }

    /**
     * Collects the authentic high-resolution thumbnail poster URL from a JioSaavn song JSON item.
     */
    fun extractOfficialArtwork(item: JsonObject): String {
        val moreInfo = item["more_info"] as? JsonObject
        val candidates = listOfNotNull(
            item.str("image"),
            moreInfo?.str("image"),
            item.str("album_image"),
            moreInfo?.str("album_image")
        )
        for (candidate in candidates) {
            val highRes = getHighResArtworkUrl(candidate)
            if (!highRes.isNullOrBlank()) return highRes
        }
        return ""
    }

    fun extractOriginalFilmOrAlbum(title: String): String? {
        if (title.isBlank()) return null
        val match = FILM_MARKER_REGEX.find(title) ?: return null
        val film = match.groupValues.getOrNull(1)?.trim() ?: return null
        return film.takeIf { it.length > 1 }
    }

    fun isCompilationAlbum(album: String, title: String = ""): Boolean {
        val albumStr = album.trim()
        if (albumStr.isEmpty()) return false

        val originalFilm = extractOriginalFilmOrAlbum(title)
        if (!originalFilm.isNullOrBlank()) {
            val normAlbum = albumStr.lowercase().replace(Regex("[^a-z0-9]"), "")
            val normFilm = originalFilm.lowercase().replace(Regex("[^a-z0-9]"), "")
            if (normAlbum.isNotEmpty() &&
                normFilm.isNotEmpty() &&
                !normAlbum.contains(normFilm) &&
                !normFilm.contains(normAlbum)
            ) {
                return true
            }
        }
        return COMPILATION_ALBUM_REGEX.containsMatchIn(albumStr)
    }

    fun cleanCanonicalTrackTitle(title: String): String {
        if (title.isBlank()) return ""
        return FILM_MARKER_REGEX.replace(title, "")
            .replace(Regex("""\s{2,}"""), " ")
            .trim()
    }

    fun getDeterministicTrackId(item: JsonObject): String {
        val rawId = item.str("id")?.trim()
        if (!rawId.isNullOrEmpty() && !rawId.startsWith("saavn-0.")) {
            return rawId
        }
        val moreInfo = item["more_info"] as? JsonObject
        val permaUrl = item.str("perma_url").orEmpty()
        val title = item.str("song") ?: item.str("title").orEmpty()
        val artist = item.str("primary_artists")
            ?: item.str("singers")
            ?: moreInfo?.str("primary_artists")
            ?: ""
        val album = item.str("album") ?: moreInfo?.str("album").orEmpty()
        val rawKey = "${permaUrl}__${title}__${artist}__${album}".lowercase()
        var hash = 0
        for (ch in rawKey) {
            hash = (hash shl 5) - hash + ch.code
        }
        val absHash = kotlin.math.abs(hash.toLong()).toString(36)
        return "saavn-track-$absHash"
    }

    fun getCachedCanonicalPoster(targetKey: String): CanonicalArtworkResult? =
        canonicalPosterCache[normalizeCacheKey(targetKey)]

    fun putCachedCanonicalPoster(targetKey: String, result: CanonicalArtworkResult) {
        if (targetKey.isBlank() || result.thumbnail.isBlank()) return
        if (canonicalPosterCache.size > 400) canonicalPosterCache.clear()
        canonicalPosterCache[normalizeCacheKey(targetKey)] = result
    }

    fun cacheTrackArtwork(songId: String, artworkUrl: String) {
        if (songId.isBlank() || artworkUrl.isBlank()) return
        if (trackArtworkCache.size > 800) trackArtworkCache.clear()
        trackArtworkCache[songId] = artworkUrl
    }

    fun findFeaturedArtistPortrait(artistName: String): String? {
        val primary = artistName.split(",").firstOrNull()?.trim().orEmpty()
        if (primary.isEmpty()) return null
        val norm = primary.lowercase().replace(Regex("[^a-z0-9]"), "")
        return FEATURED_ARTISTS_POOL.firstOrNull {
            it.name.lowercase().replace(Regex("[^a-z0-9]"), "") == norm
        }?.portraitUrl
    }

    private fun normalizeCacheKey(raw: String): String =
        raw.lowercase().replace(Regex("[^a-z0-9]"), "_")

    private fun JsonObject.str(key: String): String? =
        (this[key] as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull
}
