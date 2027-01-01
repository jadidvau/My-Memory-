package com.example.data.service

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit

enum class PoiCategory(
    val id: String,
    val labelEn: String,
    val labelBn: String,
    val markerHex: String
) {
    MARKETS("markets", "Markets", "বাজার", "#B45309"),
    FOOD("food", "Food", "খাবার", "#DC2626"),
    FUEL("fuel", "Fuel", "জ্বালানি", "#0F766E"),
    HOSPITALS("hospitals", "Hospitals", "হাসপাতাল", "#BE123C"),
    MOSQUE_LANDMARK("mosque", "Mosque / Landmark", "মসজিদ / স্থাপনা", "#4338CA");

    fun label(isBangla: Boolean): String = if (isBangla) labelBn else labelEn

    fun overpassFilter(): String = when (this) {
        MARKETS -> """
            nwr["amenity"="marketplace"](around:{R},{LAT},{LON});
            nwr["shop"="supermarket"](around:{R},{LAT},{LON});
        """.trimIndent()
        FOOD -> """
            nwr["amenity"~"restaurant|cafe|fast_food"](around:{R},{LAT},{LON});
        """.trimIndent()
        FUEL -> """
            nwr["amenity"="fuel"](around:{R},{LAT},{LON});
        """.trimIndent()
        HOSPITALS -> """
            nwr["amenity"~"hospital|clinic|pharmacy"](around:{R},{LAT},{LON});
        """.trimIndent()
        MOSQUE_LANDMARK -> """
            nwr["amenity"="place_of_worship"]["religion"="muslim"](around:{R},{LAT},{LON});
            nwr["tourism"~"attraction|viewpoint|monument"](around:{R},{LAT},{LON});
            nwr["historic"](around:{R},{LAT},{LON});
        """.trimIndent()
    }
}

data class PoiResult(
    val id: String,
    val name: String,
    val category: PoiCategory,
    val subtitle: String,
    val latitude: Double,
    val longitude: Double
)

object PoiSearchService {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS)
        .build()

    private val cache = LinkedHashMap<String, Pair<Long, List<PoiResult>>>()
    private const val CACHE_TTL_MS = 10L * 60L * 1000L

    suspend fun fetchNearbyPois(
        latitude: Double,
        longitude: Double,
        category: PoiCategory,
        radiusMeters: Int = 3000
    ): Result<List<PoiResult>> = withContext(Dispatchers.IO) {
        val key = "${category.id}_${"%.2f".format(Locale.US, latitude)}_${"%.2f".format(Locale.US, longitude)}_$radiusMeters"
        val now = System.currentTimeMillis()
        synchronized(cache) {
            cache[key]?.let { (ts, items) ->
                if (now - ts < CACHE_TTL_MS) return@withContext Result.success(items)
            }
        }

        try {
            val latStr = "%.5f".format(Locale.US, latitude)
            val lonStr = "%.5f".format(Locale.US, longitude)
            val bodyFilters = category.overpassFilter()
                .replace("{R}", radiusMeters.toString())
                .replace("{LAT}", latStr)
                .replace("{LON}", lonStr)
            val query = "[out:json][timeout:12];(\n$bodyFilters\n);out center 25;"

            val reqBody = "data=${java.net.URLEncoder.encode(query, "UTF-8")}"
                .toRequestBody("application/x-www-form-urlencoded".toMediaType())

            val request = Request.Builder()
                .url("https://overpass-api.de/api/interpreter")
                .header("User-Agent", "PerfectMemory-Android")
                .header("Accept", "application/json")
                .post(reqBody)
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Nearby search unavailable (HTTP ${response.code})"))
                }
                val body = response.body?.string() ?: return@withContext Result.success(emptyList())
                val root = JSONObject(body)
                val elements = root.optJSONArray("elements") ?: return@withContext Result.success(emptyList())
                val items = buildList {
                    for (i in 0 until elements.length()) {
                        val el = elements.optJSONObject(i) ?: continue
                        val lat = el.optDouble("lat", Double.NaN).takeIf { !it.isNaN() }
                            ?: el.optJSONObject("center")?.optDouble("lat", Double.NaN)?.takeIf { !it.isNaN() }
                            ?: continue
                        val lon = el.optDouble("lon", Double.NaN).takeIf { !it.isNaN() }
                            ?: el.optJSONObject("center")?.optDouble("lon", Double.NaN)?.takeIf { !it.isNaN() }
                            ?: continue
                        val tags = el.optJSONObject("tags")
                        val name = tags?.optString("name:en")?.ifBlank { null }
                            ?: tags?.optString("name")?.ifBlank { null }
                            ?: tags?.optString("name:bn")?.ifBlank { null }
                            ?: category.labelEn
                        val typeLabel = tags?.optString("amenity")?.ifBlank { null }
                            ?: tags?.optString("shop")?.ifBlank { null }
                            ?: tags?.optString("tourism")?.ifBlank { null }
                            ?: tags?.optString("historic")?.ifBlank { null }
                            ?: category.id
                        val road = tags?.optString("addr:street")?.ifBlank { null }
                            ?: tags?.optString("addr:city")?.ifBlank { null }
                        val subtitle = listOfNotNull(
                            typeLabel.replace('_', ' ').replaceFirstChar { it.uppercase() },
                            road
                        ).joinToString(" • ")

                        add(
                            PoiResult(
                                id = "${el.optString("type", "n")}_${el.optLong("id", i.toLong())}",
                                name = name,
                                category = category,
                                subtitle = subtitle,
                                latitude = lat,
                                longitude = lon
                            )
                        )
                    }
                }.sortedBy {
                    LocationHelper.distanceMeters(latitude, longitude, it.latitude, it.longitude)
                }

                synchronized(cache) {
                    if (cache.size > 30) {
                        cache.keys.firstOrNull()?.let { cache.remove(it) }
                    }
                    cache[key] = now to items
                }
                Result.success(items)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
