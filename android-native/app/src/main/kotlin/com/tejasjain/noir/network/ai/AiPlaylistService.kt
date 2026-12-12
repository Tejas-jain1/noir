package com.tejasjain.noir.network.ai

import com.tejasjain.noir.domain.model.AiProviderOption
import com.tejasjain.noir.domain.model.Playlist
import com.tejasjain.noir.domain.model.Song
import com.tejasjain.noir.domain.model.UserPreferences
import com.tejasjain.noir.domain.repository.LibraryRepository
import com.tejasjain.noir.domain.repository.MusicRepository
import com.tejasjain.noir.domain.repository.PreferencesRepository
import com.tejasjain.noir.network.weather.WeatherMoodInfo
import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

@Singleton
class AiPlaylistService @Inject constructor(
    private val httpClient: HttpClient,
    private val json: Json,
    private val musicRepository: MusicRepository,
    private val libraryRepository: LibraryRepository,
    private val preferencesRepository: PreferencesRepository
) {
    suspend fun generatePlaylist(
        prompt: String,
        trackCount: Int = 12,
        weather: WeatherMoodInfo? = null,
        onStatus: (String) -> Unit = {}
    ): Result<Playlist> = withContext(Dispatchers.IO) {
        runCatching {
            val prefs = preferencesRepository.preferences.first()
            val cleanPrompt = prompt.trim().ifEmpty { weather?.moodTag ?: "Noir Late Night Mix" }

            val aiResult = if (prefs.aiProvider != AiProviderOption.FREE_TRANSLATE && prefs.aiApiKey.isNotBlank()) {
                onStatus("Asking ${prefs.aiProvider.label} to curate tracks...")
                requestAiTrackList(cleanPrompt, trackCount, weather, prefs)
            } else {
                null
            }

            if (aiResult != null) {
                val (playlistName, requestedPairs) = aiResult
                onStatus("Matching ${requestedPairs.size} tracks in NOIR catalog...")
                val matched = mutableListOf<Song>()
                for ((title, artist) in requestedPairs) {
                    val found = musicRepository.searchOnlineMusic("$title $artist", 3)
                        .getOrDefault(emptyList())
                        .firstOrNull { it.isPlayable }
                    if (found != null && matched.none { it.id == found.id }) {
                        matched.add(found)
                    }
                }
                if (matched.isNotEmpty()) {
                    onStatus("Saving \"$playlistName\"...")
                    val created = libraryRepository.createPlaylist(
                        name = playlistName,
                        description = "AI curated • $cleanPrompt"
                    )
                    matched.forEach { song -> libraryRepository.addSongToPlaylist(created.id, song) }
                    return@runCatching created.copy(trackCount = matched.size)
                }
            }

            // Built-in Smart Curator (works immediately without requiring external API keys)
            onStatus("Curating smart mix for \"$cleanPrompt\"...")
            val queries = buildSmartQueries(cleanPrompt, weather, prefs)
            val gathered = mutableListOf<Song>()
            for (q in queries) {
                val hits = musicRepository.searchOnlineMusic(q, 10).getOrDefault(emptyList())
                    .filter { it.isPlayable }
                gathered.addAll(hits)
            }
            val unique = gathered.distinctBy { it.id }.take(trackCount)
            require(unique.isNotEmpty()) { "Could not find matching tracks right now. Check internet connection." }

            val title = buildSmartTitle(cleanPrompt, weather)
            val created = libraryRepository.createPlaylist(
                name = title,
                description = "Curated for $cleanPrompt"
            )
            unique.forEach { song -> libraryRepository.addSongToPlaylist(created.id, song) }
            created.copy(trackCount = unique.size)
        }
    }

    suspend fun modifyPlaylist(
        playlistId: String,
        instruction: String,
        onStatus: (String) -> Unit = {}
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val details = libraryRepository.observePlaylistWithSongs(playlistId).first()
                ?: error("Playlist not found.")
            val prefs = preferencesRepository.preferences.first()
            val cleanInstruction = instruction.trim().ifEmpty { "Add 5 matching tracks" }

            onStatus("Analyzing \"${details.playlist.name}\" (${details.songs.size} tracks)...")
            var addedCount = 0

            if (prefs.aiProvider != AiProviderOption.FREE_TRANSLATE && prefs.aiApiKey.isNotBlank()) {
                val trackNames = details.songs.take(20).joinToString(", ") { "${it.title} by ${it.artist}" }
                val aiSuggestions = requestAiTrackList(
                    prompt = "Existing playlist '${details.playlist.name}' contains: [$trackNames]. User wants to modify it: $cleanInstruction. Suggest 6 complementary songs to add.",
                    count = 6,
                    weather = null,
                    prefs = prefs
                )
                if (aiSuggestions != null) {
                    onStatus("Resolving AI additions...")
                    for ((t, a) in aiSuggestions.second) {
                        val hit = musicRepository.searchOnlineMusic("$t $a", 3)
                            .getOrDefault(emptyList())
                            .firstOrNull { it.isPlayable && details.songs.none { ex -> ex.id == it.id } }
                        if (hit != null) {
                            libraryRepository.addSongToPlaylist(playlistId, hit)
                            addedCount++
                        }
                    }
                }
            }

            if (addedCount == 0) {
                onStatus("Finding matching additions...")
                val seedArtist = details.songs.firstOrNull()?.artist?.substringBefore(",")?.trim().orEmpty()
                val query = "$cleanInstruction $seedArtist".trim()
                val candidates = musicRepository.searchOnlineMusic(query, 10)
                    .getOrDefault(emptyList())
                    .filter { cand -> cand.isPlayable && details.songs.none { it.id == cand.id } }
                    .take(5)
                candidates.forEach { song ->
                    libraryRepository.addSongToPlaylist(playlistId, song)
                    addedCount++
                }
            }

            addedCount
        }
    }

    private suspend fun requestAiTrackList(
        prompt: String,
        count: Int,
        weather: WeatherMoodInfo?,
        prefs: UserPreferences
    ): Pair<String, List<Pair<String, String>>>? {
        val endpoint = prefs.aiBaseUrl.ifBlank { prefs.aiProvider.defaultBaseUrl }
        val model = prefs.aiModel.ifBlank { prefs.aiProvider.defaultModel }
        if (!endpoint.startsWith("https://") || prefs.aiApiKey.isBlank()) return null

        val weatherCtx = weather?.let {
            "Current weather: ${it.condition} (${it.temperatureC}°C, ${if (it.isDay) "Day" else "Night"})."
        }.orEmpty()

        val sysPrompt = """
            You are a music curator. Output ONLY raw JSON with NO markdown fences:
            {"name":"Playlist Title","songs":[{"title":"Song Name","artist":"Artist Name"}]}
            Return $count real songs matching the mood. $weatherCtx
        """.trimIndent()

        val body = buildJsonObject {
            put("model", model)
            putJsonArray("messages") {
                addJsonObject {
                    put("role", "system")
                    put("content", sysPrompt)
                }
                addJsonObject {
                    put("role", "user")
                    put("content", prompt)
                }
            }
        }.toString()

        val resp = runCatching {
            httpClient.post(endpoint) {
                header("Authorization", "Bearer ${prefs.aiApiKey.trim()}")
                contentType(ContentType.Application.Json)
                setBody(body)
            }
        }.getOrNull() ?: return null

        if (!resp.status.isSuccess()) return null
        val root = runCatching { json.parseToJsonElement(resp.bodyAsText()).jsonObject }.getOrNull() ?: return null
        val content = root["choices"]?.jsonArray?.firstOrNull()?.jsonObject
            ?.get("message")?.jsonObject?.get("content")?.jsonPrimitive?.content ?: return null

        val start = content.indexOf('{')
        val end = content.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        val parsed = runCatching { json.parseToJsonElement(content.substring(start, end + 1)).jsonObject }.getOrNull()
            ?: return null

        val name = parsed["name"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotBlank() } ?: "NOIR AI Mix"
        val songsArr = parsed["songs"]?.jsonArray ?: return null
        val pairs = songsArr.mapNotNull { el ->
            val obj = el.jsonObject
            val t = obj["title"]?.jsonPrimitive?.content?.trim().orEmpty()
            val a = obj["artist"]?.jsonPrimitive?.content?.trim().orEmpty()
            if (t.isNotBlank()) t to a else null
        }
        return if (pairs.isNotEmpty()) name to pairs else null
    }

    private fun buildSmartQueries(prompt: String, weather: WeatherMoodInfo?, prefs: UserPreferences): List<String> {
        val list = mutableListOf(prompt)
        weather?.let { list.add(it.suggestedQuery) }
        prefs.favoriteArtists.take(2).forEach { list.add("$it $prompt") }
        return list.distinct()
    }

    private fun buildSmartTitle(prompt: String, weather: WeatherMoodInfo?): String {
        val words = prompt.split(Regex("\\s+")).filter { it.isNotBlank() }.take(3)
            .joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
        return if (words.isNotBlank()) {
            if (weather != null) "$words ${weather.emoji}" else words
        } else {
            weather?.moodTag ?: "NOIR Mix"
        }
    }
}
