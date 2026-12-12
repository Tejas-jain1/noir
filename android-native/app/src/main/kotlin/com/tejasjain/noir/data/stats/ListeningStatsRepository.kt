package com.tejasjain.noir.data.stats

import com.tejasjain.noir.database.dao.RecommendationExclusionDao
import com.tejasjain.noir.database.dao.SongPlayStatsDao
import com.tejasjain.noir.database.entity.RecommendationExclusionEntity
import com.tejasjain.noir.database.entity.SongPlayStatsEntity
import com.tejasjain.noir.domain.model.Song
import com.tejasjain.noir.domain.repository.LibraryRepository
import com.tejasjain.noir.domain.repository.MusicRepository
import com.tejasjain.noir.domain.repository.PreferencesRepository
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

enum class StatsTimeframe(val label: String, val windowMs: Long?) {
    TODAY("Today", 24L * 60 * 60 * 1000),
    WEEK("7 Days", 7L * 24 * 60 * 60 * 1000),
    MONTH("30 Days", 30L * 24 * 60 * 60 * 1000),
    ALL_TIME("All Time", null)
}

data class ArtistStat(
    val name: String,
    val playCount: Int,
    val totalListenMs: Long,
    val artworkUri: String?
)

data class StatsDashboardData(
    val timeframe: StatsTimeframe,
    val totalListenMs: Long,
    val totalPlays: Int,
    val uniqueTracks: Int,
    val topSongs: List<SongPlayStatsEntity>,
    val topArtists: List<ArtistStat>,
    val barBuckets: List<Pair<String, Float>>,
    val vibeTitle: String,
    val vibeSubtitle: String,
    val peakHourLabel: String
)

data class WrappedSummary(
    val totalMinutes: Long,
    val totalPlays: Int,
    val uniqueArtists: Int,
    val topSong: SongPlayStatsEntity?,
    val topSongs: List<SongPlayStatsEntity>,
    val topArtist: ArtistStat?,
    val topArtists: List<ArtistStat>,
    val vibeTitle: String,
    val vibeDescription: String,
    val archetype: String,
    val peakWindow: String
)

@Singleton
class ListeningStatsRepository @Inject constructor(
    private val songPlayStatsDao: SongPlayStatsDao,
    private val exclusionDao: RecommendationExclusionDao,
    private val libraryRepository: LibraryRepository,
    private val musicRepository: MusicRepository,
    private val preferencesRepository: PreferencesRepository
) {
    fun observeExclusions(): Flow<List<RecommendationExclusionEntity>> = exclusionDao.observeAll()

    suspend fun excludeSongFromRecommendations(song: Song) = withContext(Dispatchers.IO) {
        val key = "${song.title.trim().lowercase()}|${song.artist.trim().lowercase()}"
        exclusionDao.upsert(
            RecommendationExclusionEntity(
                trackKey = key,
                title = song.title,
                artist = song.artist
            )
        )
    }

    suspend fun removeExclusion(trackKey: String) = withContext(Dispatchers.IO) {
        exclusionDao.removeByKey(trackKey)
    }

    suspend fun loadStats(timeframe: StatsTimeframe): StatsDashboardData = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val sinceMs = timeframe.windowMs?.let { now - it } ?: 0L
        val records = if (sinceMs > 0L) {
            songPlayStatsDao.mostPlayedSince(sinceMs, 200)
        } else {
            songPlayStatsDao.getTopPlayed(200)
        }

        val totalListenMs = records.sumOf { it.totalListenMs }
        val totalPlays = records.sumOf { it.playCount }
        val topArtists = buildTopArtists(records)
        val (vibeTitle, vibeSubtitle) = classifyVibe(records, totalPlays)
        val peakHour = computePeakWindow(records)
        val buckets = buildBarBuckets(records, timeframe)

        StatsDashboardData(
            timeframe = timeframe,
            totalListenMs = totalListenMs,
            totalPlays = totalPlays,
            uniqueTracks = records.size,
            topSongs = records.take(15),
            topArtists = topArtists.take(10),
            barBuckets = buckets,
            vibeTitle = vibeTitle,
            vibeSubtitle = vibeSubtitle,
            peakHourLabel = peakHour
        )
    }

    suspend fun buildWrappedSummary(): WrappedSummary = withContext(Dispatchers.IO) {
        val records = songPlayStatsDao.getTopPlayed(250)
        val totalMinutes = (records.sumOf { it.totalListenMs } / 60_000L).coerceAtLeast(0L)
        val totalPlays = records.sumOf { it.playCount }
        val topArtists = buildTopArtists(records)
        val (vibeTitle, vibeDesc) = classifyVibe(records, totalPlays)
        val peakWindow = computePeakWindow(records)
        val archetype = when {
            records.size >= 35 -> "Sonic Explorer"
            totalPlays >= 40 && topArtists.firstOrNull()?.playCount ?: 0 > totalPlays / 3 -> "Devoted Loyalist"
            peakWindow.contains("Night") -> "Midnight Curator"
            else -> "Noir Audiophile"
        }
        WrappedSummary(
            totalMinutes = totalMinutes,
            totalPlays = totalPlays,
            uniqueArtists = topArtists.size,
            topSong = records.firstOrNull(),
            topSongs = records.take(5),
            topArtist = topArtists.firstOrNull(),
            topArtists = topArtists.take(5),
            vibeTitle = vibeTitle,
            vibeDescription = vibeDesc,
            archetype = archetype,
            peakWindow = peakWindow
        )
    }

    suspend fun buildMyTasteMix(limit: Int = 20): List<Song> = withContext(Dispatchers.IO) {
        val excluded = exclusionDao.getAll().mapTo(mutableSetOf()) { it.trackKey }
        val liked = runCatching { libraryRepository.observeLikedSongs().first() }.getOrDefault(emptyList())
        val topStats = songPlayStatsDao.getTopPlayed(12)
        val prefs = runCatching { preferencesRepository.preferences.first() }.getOrNull()

        val seeds = buildList {
            topStats.take(4).forEach { add(it.artist.substringBefore(",").trim()) }
            liked.take(4).forEach { add(it.artist.substringBefore(",").trim()) }
            prefs?.favoriteArtists?.forEach { add(it) }
            prefs?.favoriteGenres?.forEach { add("$it hits") }
        }.filter { it.isNotBlank() }.distinct().take(4)

        val discovered = mutableListOf<Song>()
        for (seed in seeds) {
            val found = musicRepository.searchOnlineMusic(seed, maxResults = 8).getOrDefault(emptyList())
            discovered.addAll(found)
        }
        if (discovered.isEmpty()) {
            discovered.addAll(musicRepository.observeOnlineDiscovery().value.allTracks)
        }

        (liked.take(4) + discovered)
            .distinctBy { it.id }
            .filter { s ->
                val k = "${s.title.trim().lowercase()}|${s.artist.trim().lowercase()}"
                s.isPlayable && k !in excluded
            }
            .shuffled()
            .take(limit)
    }

    private fun buildTopArtists(records: List<SongPlayStatsEntity>): List<ArtistStat> {
        val map = LinkedHashMap<String, ArtistStat>()
        for (r in records) {
            val primaryArtist = r.artist.substringBefore(",").trim().ifEmpty { "Unknown Artist" }
            val existing = map[primaryArtist]
            map[primaryArtist] = if (existing == null) {
                ArtistStat(primaryArtist, r.playCount, r.totalListenMs, r.artworkUri)
            } else {
                existing.copy(
                    playCount = existing.playCount + r.playCount,
                    totalListenMs = existing.totalListenMs + r.totalListenMs,
                    artworkUri = existing.artworkUri ?: r.artworkUri
                )
            }
        }
        return map.values.sortedByDescending { it.playCount }
    }

    private fun classifyVibe(records: List<SongPlayStatsEntity>, totalPlays: Int): Pair<String, String> {
        if (records.isEmpty() || totalPlays == 0) {
            return "Fresh Canvas" to "Play a few tracks to unlock your live listening DNA."
        }
        val titlesJoined = records.take(15).joinToString(" ") { "${it.title} ${it.album}" }.lowercase()
        val avgSkips = records.sumOf { it.skipCount }.toFloat() / totalPlays.coerceAtLeast(1)
        return when {
            listOf("lofi", "chill", "rain", "acoustic", "ambient", "slowed").any { it in titlesJoined } ->
                "Velvet Chill" to "Warm, atmospheric, and low-tempo sessions."
            listOf("phonk", "party", "club", "dance", "remix", "edm", "bass").any { it in titlesJoined } ->
                "High-Voltage Pulse" to "Heavy basslines and high-BPM energy."
            avgSkips < 0.15f && records.size >= 10 ->
                "Deep Immersion" to "Long uninterrupted listens with ultra-low skip rates."
            else ->
                "Crimson Nocturne" to "Curated melodies tuned for effortless focus and flow."
        }
    }

    private fun computePeakWindow(records: List<SongPlayStatsEntity>): String {
        if (records.isEmpty()) return "Evening"
        val counts = IntArray(4)
        val cal = Calendar.getInstance()
        records.forEach { rec ->
            cal.timeInMillis = rec.lastPlayedAtMs
            val h = cal.get(Calendar.HOUR_OF_DAY)
            when (h) {
                in 5..11 -> counts[0] += rec.playCount.coerceAtLeast(1)
                in 12..16 -> counts[1] += rec.playCount.coerceAtLeast(1)
                in 17..21 -> counts[2] += rec.playCount.coerceAtLeast(1)
                else -> counts[3] += rec.playCount.coerceAtLeast(1)
            }
        }
        val labels = listOf("Morning Glow", "Afternoon Drive", "Golden Evening", "Late Night")
        val maxIdx = counts.indices.maxByOrNull { counts[it] } ?: 2
        return labels[maxIdx]
    }

    private fun buildBarBuckets(records: List<SongPlayStatsEntity>, timeframe: StatsTimeframe): List<Pair<String, Float>> {
        if (records.isEmpty()) {
            return listOf("M", "T", "W", "T", "F", "S", "S").map { it to 0.08f }
        }
        val raw = if (timeframe == StatsTimeframe.TODAY) {
            listOf("6a", "9a", "12p", "3p", "6p", "9p", "12a").mapIndexed { i, lbl ->
                lbl to records.filter {
                    val cal = Calendar.getInstance().apply { timeInMillis = it.lastPlayedAtMs }
                    (cal.get(Calendar.HOUR_OF_DAY) / 3) % 7 == i
                }.sumOf { it.playCount.coerceAtLeast(1) }.toFloat()
            }
        } else {
            val dayNames = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
            dayNames.mapIndexed { idx, lbl ->
                val dayCode = idx + 1
                lbl to records.filter {
                    val cal = Calendar.getInstance().apply { timeInMillis = it.lastPlayedAtMs }
                    cal.get(Calendar.DAY_OF_WEEK) == dayCode
                }.sumOf { it.playCount.coerceAtLeast(1) }.toFloat()
            }
        }
        val maxVal = raw.maxOfOrNull { it.second }?.coerceAtLeast(1f) ?: 1f
        return raw.map { (lbl, v) -> lbl to (v / maxVal).coerceIn(0.08f, 1f) }
    }
}
