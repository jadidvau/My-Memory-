package com.example.data.service

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

data class LiveWeather(
    val temperatureC: Double,
    val relativeHumidity: Int,
    val weatherCode: Int,
    val windSpeedKmh: Double,
    val sunriseIso: String = "",
    val sunsetIso: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val fetchedAtMs: Long = System.currentTimeMillis()
) {
    val conditionEn: String get() = wmoConditionEn(weatherCode)
    val conditionBn: String get() = wmoConditionBn(weatherCode)

    fun sunriseClock(): String = extractClock(sunriseIso)
    fun sunsetClock(): String = extractClock(sunsetIso)

    fun formatPill(isBangla: Boolean): String {
        val temp = temperatureC.roundToInt()
        return if (isBangla) "${toBanglaDigits(temp.toString())}°C • $conditionBn"
        else "$temp°C • $conditionEn"
    }

    fun formatStamp(isBangla: Boolean): String {
        val base = formatPill(isBangla)
        val sun = buildString {
            val sr = sunriseClock()
            val ss = sunsetClock()
            if (sr.isNotBlank() && ss.isNotBlank()) {
                append(if (isBangla) " • সূর্যোদয় $sr / সূর্যাস্ত $ss" else " • ↑$sr ↓$ss")
            }
        }
        return base + sun
    }

    fun toJsonString(): String = JSONObject().apply {
        put("temperatureC", temperatureC)
        put("relativeHumidity", relativeHumidity)
        put("weatherCode", weatherCode)
        put("windSpeedKmh", windSpeedKmh)
        put("sunriseIso", sunriseIso)
        put("sunsetIso", sunsetIso)
        put("latitude", latitude)
        put("longitude", longitude)
        put("fetchedAtMs", fetchedAtMs)
    }.toString()

    companion object {
        const val CACHE_MAX_AGE_MS = 30L * 60L * 1000L // 30 minutes

        fun fromJsonString(raw: String?): LiveWeather? {
            if (raw.isNullOrBlank()) return null
            return try {
                val o = JSONObject(raw)
                LiveWeather(
                    temperatureC = o.getDouble("temperatureC"),
                    relativeHumidity = o.optInt("relativeHumidity", 0),
                    weatherCode = o.optInt("weatherCode", 0),
                    windSpeedKmh = o.optDouble("windSpeedKmh", 0.0),
                    sunriseIso = o.optString("sunriseIso", ""),
                    sunsetIso = o.optString("sunsetIso", ""),
                    latitude = o.optDouble("latitude", 0.0),
                    longitude = o.optDouble("longitude", 0.0),
                    fetchedAtMs = o.optLong("fetchedAtMs", 0L)
                )
            } catch (_: Exception) {
                null
            }
        }

        private fun extractClock(iso: String): String {
            // e.g. "2027-01-01T06:42" -> "06:42"
            val idx = iso.indexOf('T')
            if (idx < 0 || idx + 6 > iso.length) return ""
            return iso.substring(idx + 1, idx + 6)
        }

        private fun toBanglaDigits(input: String): String {
            val map = mapOf(
                '0' to '০', '1' to '১', '2' to '২', '3' to '৩', '4' to '৪',
                '5' to '৫', '6' to '৬', '7' to '৭', '8' to '৮', '9' to '৯'
            )
            return input.map { map[it] ?: it }.joinToString("")
        }

        fun wmoConditionEn(code: Int): String = when (code) {
            0 -> "Clear"
            1 -> "Mainly Clear"
            2 -> "Partly Cloudy"
            3 -> "Overcast"
            45, 48 -> "Fog"
            51, 53, 55 -> "Drizzle"
            56, 57 -> "Freezing Drizzle"
            61, 63, 65 -> "Rain"
            66, 67 -> "Freezing Rain"
            71, 73, 75, 77 -> "Snow"
            80, 81, 82 -> "Showers"
            85, 86 -> "Snow Showers"
            95, 96, 99 -> "Thunderstorm"
            else -> "Calm"
        }

        fun wmoConditionBn(code: Int): String = when (code) {
            0 -> "পরিষ্কার"
            1 -> "প্রায় পরিষ্কার"
            2 -> "আংশিক মেঘলা"
            3 -> "মেঘাচ্ছন্ন"
            45, 48 -> "কুয়াশা"
            51, 53, 55 -> "গুঁড়ি গুঁড়ি বৃষ্টি"
            56, 57 -> "শীতল গুঁড়ি বৃষ্টি"
            61, 63, 65 -> "বৃষ্টি"
            66, 67 -> "শীতল বৃষ্টি"
            71, 73, 75, 77 -> "তুষারপাত"
            80, 81, 82 -> "বর্ষণ"
            85, 86 -> "তুষার বর্ষণ"
            95, 96, 99 -> "বজ্রবৃষ্টি"
            else -> "স্বাভাবিক"
        }
    }
}

object WeatherService {
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    suspend fun fetchCurrentWeather(lat: Double, lon: Double): Result<LiveWeather> = withContext(Dispatchers.IO) {
        try {
            val url = "https://api.open-meteo.com/v1/forecast" +
                "?latitude=${"%.4f".format(java.util.Locale.US, lat)}" +
                "&longitude=${"%.4f".format(java.util.Locale.US, lon)}" +
                "&current=temperature_2m,relative_humidity_2m,weather_code,wind_speed_10m" +
                "&daily=sunrise,sunset&timezone=auto"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "PerfectMemory-Android")
                .header("Accept", "application/json")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Weather unavailable (HTTP ${response.code})"))
                }
                val body = response.body?.string() ?: return@withContext Result.failure(IllegalStateException("Empty weather response"))
                val root = JSONObject(body)
                val current = root.optJSONObject("current")
                    ?: return@withContext Result.failure(IllegalStateException("Missing current weather"))
                val daily = root.optJSONObject("daily")
                val sunrise = daily?.optJSONArray("sunrise")?.optString(0).orEmpty()
                val sunset = daily?.optJSONArray("sunset")?.optString(0).orEmpty()
                Result.success(
                    LiveWeather(
                        temperatureC = current.optDouble("temperature_2m", 0.0),
                        relativeHumidity = current.optInt("relative_humidity_2m", 0),
                        weatherCode = current.optInt("weather_code", 0),
                        windSpeedKmh = current.optDouble("wind_speed_10m", 0.0),
                        sunriseIso = sunrise,
                        sunsetIso = sunset,
                        latitude = lat,
                        longitude = lon,
                        fetchedAtMs = System.currentTimeMillis()
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
