package com.tejasjain.noir.network.lyrics

import com.tejasjain.noir.database.dao.TranslatedLyricsDao
import com.tejasjain.noir.database.entity.TranslatedLyricsEntity
import com.tejasjain.noir.domain.model.AiProviderOption
import com.tejasjain.noir.domain.model.UserPreferences
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

@Singleton
class LyricsTranslationService @Inject constructor(
    private val httpClient: HttpClient,
    private val json: Json,
    private val translatedLyricsDao: TranslatedLyricsDao
) {
    suspend fun translateLines(
        trackId: String,
        lines: List<String>,
        targetLanguageCode: String,
        prefs: UserPreferences
    ): Result<List<String>> = withContext(Dispatchers.IO) {
        if (lines.isEmpty()) return@withContext Result.success(emptyList())
        val lang = targetLanguageCode.ifBlank { "en" }.lowercase()
        val cacheKey = "${trackId}_$lang"

        translatedLyricsDao.getByKey(cacheKey)?.let { cached ->
            val decoded = runCatching {
                json.decodeFromString(ListSerializer(String.serializer()), cached.translatedLinesJson)
            }.getOrNull()
            if (decoded != null && decoded.size == lines.size) {
                return@withContext Result.success(decoded)
            }
        }

        val translated = if (prefs.aiProvider != AiProviderOption.FREE_TRANSLATE && prefs.aiApiKey.isNotBlank()) {
            translateWithAi(lines, lang, prefs).getOrElse {
                translateWithFreeEndpoint(lines, lang)
            }
        } else {
            translateWithFreeEndpoint(lines, lang)
        }

        if (translated.isNotEmpty()) {
            val serialized = json.encodeToString(ListSerializer(String.serializer()), translated)
            translatedLyricsDao.upsert(
                TranslatedLyricsEntity(
                    cacheKey = cacheKey,
                    trackId = trackId,
                    targetLanguage = lang,
                    translatedLinesJson = serialized
                )
            )
        }
        Result.success(translated)
    }

    private suspend fun translateWithFreeEndpoint(lines: List<String>, targetLang: String): List<String> {
        val indexed = lines.mapIndexedNotNull { idx, text -> if (text.isNotBlank()) idx to text else null }
        if (indexed.isEmpty()) return lines

        val results = lines.toMutableList()
        val chunkSize = 20
        for (chunk in indexed.chunked(chunkSize)) {
            val joined = chunk.joinToString("\n") { it.second.replace("\n", " ") }
            val resp = runCatching {
                httpClient.get("https://translate.googleapis.com/translate_a/single") {
                    parameter("client", "gtx")
                    parameter("sl", "auto")
                    parameter("tl", targetLang)
                    parameter("dt", "t")
                    parameter("q", joined)
                }
            }.getOrNull()

            if (resp != null && resp.status.isSuccess()) {
                val root = runCatching { json.parseToJsonElement(resp.bodyAsText()).jsonArray }.getOrNull()
                val segments = root?.firstOrNull() as? JsonArray
                val rebuilt = buildString {
                    segments?.forEach { seg ->
                        val textPart = seg.jsonArray.firstOrNull()?.jsonPrimitive?.content
                        if (!textPart.isNullOrEmpty()) append(textPart)
                    }
                }
                val splitLines = rebuilt.split('\n')
                chunk.forEachIndexed { localIdx, (origIdx, origText) ->
                    results[origIdx] = splitLines.getOrNull(localIdx)?.trim()?.takeIf { it.isNotEmpty() } ?: origText
                }
            }
        }
        return results
    }

    private suspend fun translateWithAi(
        lines: List<String>,
        targetLang: String,
        prefs: UserPreferences
    ): Result<List<String>> = runCatching {
        val endpoint = prefs.aiBaseUrl.ifBlank { prefs.aiProvider.defaultBaseUrl }
        val model = prefs.aiModel.ifBlank { prefs.aiProvider.defaultModel }
        require(endpoint.startsWith("https://")) { "Invalid AI endpoint" }

        val inputJson = json.encodeToString(ListSerializer(String.serializer()), lines)
        val body = buildJsonObject {
            put("model", model)
            putJsonArray("messages") {
                addJsonObject {
                    put("role", "system")
                    put(
                        "content",
                        "Translate each lyric line naturally into language code '$targetLang'. Return ONLY a raw JSON array of strings with the EXACT same length (${lines.size}). Preserve empty strings as empty strings."
                    )
                }
                addJsonObject {
                    put("role", "user")
                    put("content", inputJson)
                }
            }
        }.toString()

        val resp = httpClient.post(endpoint) {
            header("Authorization", "Bearer ${prefs.aiApiKey.trim()}")
            contentType(ContentType.Application.Json)
            setBody(body)
        }
        require(resp.status.isSuccess()) { "AI translation HTTP ${resp.status.value}" }
        val root = json.parseToJsonElement(resp.bodyAsText()).jsonObject
        val content = root["choices"]?.jsonArray?.firstOrNull()?.jsonObject
            ?.get("message")?.jsonObject?.get("content")?.jsonPrimitive?.content.orEmpty()
        val start = content.indexOf('[')
        val end = content.lastIndexOf(']')
        require(start >= 0 && end > start) { "Malformed JSON array" }
        val arr = json.decodeFromString(ListSerializer(String.serializer()), content.substring(start, end + 1))
        require(arr.size == lines.size) { "Line count mismatch" }
        arr
    }
}
