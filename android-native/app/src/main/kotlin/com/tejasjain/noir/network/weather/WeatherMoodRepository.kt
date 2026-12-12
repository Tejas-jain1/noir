package com.tejasjain.noir.network.weather

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class WeatherMoodInfo(
    val city: String,
    val temperatureC: Double,
    val feelsLikeC: Double,
    val humidity: Int,
    val windKmh: Double,
    val isDay: Boolean,
    val condition: String,
    val emoji: String,
    val moodTag: String,
    val suggestedQuery: String
)

@Singleton
class WeatherMoodRepository @Inject constructor(
    private val httpClient: HttpClient,
    private val json: Json
) {
    @Volatile private var cached: Pair<Long, WeatherMoodInfo>? = null

    suspend fun fetchWeatherMood(forceRefresh: Boolean = false): Result<WeatherMoodInfo> =
        withContext(Dispatchers.IO) {
            val existing = cached
            if (!forceRefresh && existing != null && System.currentTimeMillis() - existing.first < 20 * 60_000L) {
                return@withContext Result.success(existing.second)
            }

            runCatching {
                val (lat, lon, city) = resolveApproxLocation()
                val resp = httpClient.get("https://api.open-meteo.com/v1/forecast") {
                    parameter("latitude", lat)
                    parameter("longitude", lon)
                    parameter(
                        "current",
                        "temperature_2m,relative_humidity_2m,apparent_temperature,is_day,weather_code,wind_speed_10m"
                    )
                }
                require(resp.status.isSuccess()) { "Weather HTTP ${resp.status.value}" }
                val root = json.parseToJsonElement(resp.bodyAsText()).jsonObject
                val cur = root["current"]?.jsonObject ?: error("Missing current weather object")

                val temp = cur["temperature_2m"]?.jsonPrimitive?.doubleOrNull ?: 24.0
                val feels = cur["apparent_temperature"]?.jsonPrimitive?.doubleOrNull ?: temp
                val humidity = cur["relative_humidity_2m"]?.jsonPrimitive?.intOrNull ?: 50
                val isDay = (cur["is_day"]?.jsonPrimitive?.intOrNull ?: 1) == 1
                val code = cur["weather_code"]?.jsonPrimitive?.intOrNull ?: 0
                val wind = cur["wind_speed_10m"]?.jsonPrimitive?.doubleOrNull ?: 8.0

                val mapped = mapWmoToMood(code, isDay, city, temp, feels, humidity, wind)
                cached = System.currentTimeMillis() to mapped
                mapped
            }.recoverCatching {
                val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                val isDay = hour in 6..18
                WeatherMoodInfo(
                    city = "Your Vibe",
                    temperatureC = 24.0,
                    feelsLikeC = 24.0,
                    humidity = 55,
                    windKmh = 6.0,
                    isDay = isDay,
                    condition = if (isDay) "Clear Skyline" else "Midnight Air",
                    emoji = if (isDay) "☀️" else "🌙",
                    moodTag = if (isDay) "Sunlit Rhythm" else "Late Night Noir",
                    suggestedQuery = if (isDay) "indie pop feel good hits" else "late night lofi chill"
                )
            }
        }

    private suspend fun resolveApproxLocation(): Triple<Double, Double, String> {
        val ipWho = runCatching {
            val resp = httpClient.get("https://ipwho.is/")
            if (!resp.status.isSuccess()) return@runCatching null
            val obj = json.parseToJsonElement(resp.bodyAsText()).jsonObject
            if (obj["success"]?.jsonPrimitive?.content == "false") return@runCatching null
            val lat = obj["latitude"]?.jsonPrimitive?.doubleOrNull ?: return@runCatching null
            val lon = obj["longitude"]?.jsonPrimitive?.doubleOrNull ?: return@runCatching null
            val city = obj["city"]?.jsonPrimitive?.content ?: "Nearby"
            Triple(lat, lon, city)
        }.getOrNull()
        if (ipWho != null) return ipWho

        val ipApi = runCatching {
            val resp = httpClient.get("https://ipapi.co/json/")
            if (!resp.status.isSuccess()) return@runCatching null
            val obj = json.parseToJsonElement(resp.bodyAsText()).jsonObject
            val lat = obj["latitude"]?.jsonPrimitive?.doubleOrNull ?: return@runCatching null
            val lon = obj["longitude"]?.jsonPrimitive?.doubleOrNull ?: return@runCatching null
            val city = obj["city"]?.jsonPrimitive?.content ?: "Nearby"
            Triple(lat, lon, city)
        }.getOrNull()
        return ipApi ?: Triple(28.6139, 77.2090, "New Delhi")
    }

    private fun mapWmoToMood(
        code: Int,
        isDay: Boolean,
        city: String,
        temp: Double,
        feels: Double,
        humidity: Int,
        wind: Double
    ): WeatherMoodInfo {
        val (condition, emoji, moodTag, query) = when (code) {
            0 -> if (isDay) {
                Quad("Clear Sky", "☀️", "Golden Hour Energy", "upbeat indie pop sunny hits")
            } else {
                Quad("Starlit Night", "🌙", "Midnight Synth & Chill", "late night synthwave chill")
            }
            in 1..3 -> if (isDay) {
                Quad("Soft Clouds", "⛅", "Cruising Clouds", "smooth r&b acoustic chill")
            } else {
                Quad("Cloudy Night", "☁️", "Nocturnal Velvet", "midnight lo-fi beats")
            }
            45, 48 -> Quad("Misty Fog", "🌫️", "Dreamy Ambient", "ambient atmospheric indie")
            in 51..67, in 80..82 -> Quad("Rain Showers", "🌧️", "Raindrop Lo-Fi", "rainy day bollywood lofi acoustic")
            in 71..77, 85, 86 -> Quad("Snowfall", "❄️", "Winter Warmth", "warm acoustic piano winter")
            in 95..99 -> Quad("Thunderstorm", "⛈️", "Storm & Bass", "dark electronic phonk bass")
            else -> Quad("Breezy", "🍃", "Easy Flow", "chillhop indie hits")
        }
        return WeatherMoodInfo(
            city = city,
            temperatureC = temp,
            feelsLikeC = feels,
            humidity = humidity,
            windKmh = wind,
            isDay = isDay,
            condition = condition,
            emoji = emoji,
            moodTag = moodTag,
            suggestedQuery = query
        )
    }

    private data class Quad(val a: String, val b: String, val c: String, val d: String)
}
