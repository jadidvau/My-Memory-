package com.example.data.service

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class NominatimPlaceResult(
    val displayName: String,
    val shortName: String,
    val latitude: Double,
    val longitude: Double
)

data class RouteResult(
    val points: List<Pair<Double, Double>>, // (lat, lon)
    val distanceMeters: Double,
    val durationSeconds: Double?,
    val isFallback: Boolean
)

object MapSearchService {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val searchCache = LinkedHashMap<String, List<NominatimPlaceResult>>()
    private val routeCache = LinkedHashMap<String, RouteResult>()

    suspend fun searchPlaces(
        query: String,
        biasLat: Double? = null,
        biasLon: Double? = null,
        preferBangladesh: Boolean = true
    ): Result<List<NominatimPlaceResult>> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return@withContext Result.success(emptyList())
        val biasKey = if (biasLat != null && biasLon != null) "${"%.1f".format(java.util.Locale.US, biasLat)},${"%.1f".format(java.util.Locale.US, biasLon)}" else "bd"
        val cacheKey = "${trimmed.lowercase()}|$preferBangladesh|$biasKey"
        synchronized(searchCache) {
            searchCache[cacheKey]?.let { return@withContext Result.success(it) }
        }

        try {
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            val countryParam = if (preferBangladesh) "&countrycodes=bd" else ""
            val viewboxParam = if (biasLat != null && biasLon != null) {
                val delta = 0.8
                val left = "%.4f".format(java.util.Locale.US, (biasLon - delta).coerceAtLeast(LocationHelper.BD_MIN_LON))
                val right = "%.4f".format(java.util.Locale.US, (biasLon + delta).coerceAtMost(LocationHelper.BD_MAX_LON))
                val top = "%.4f".format(java.util.Locale.US, (biasLat + delta).coerceAtMost(LocationHelper.BD_MAX_LAT))
                val bottom = "%.4f".format(java.util.Locale.US, (biasLat - delta).coerceAtLeast(LocationHelper.BD_MIN_LAT))
                "&viewbox=$left,$top,$right,$bottom&bounded=0"
            } else if (preferBangladesh) {
                "&viewbox=${LocationHelper.BD_MIN_LON},${LocationHelper.BD_MAX_LAT},${LocationHelper.BD_MAX_LON},${LocationHelper.BD_MIN_LAT}&bounded=0"
            } else ""
            val url = "https://nominatim.openstreetmap.org/search?format=json&limit=10&addressdetails=1&accept-language=en,bn$countryParam$viewboxParam&q=$encoded"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "PerfectMemory-Android/1.0 (Bangladesh Field Journal)")
                .header("Accept", "application/json")
                .header("Accept-Language", "en,bn")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Search error (HTTP ${response.code})"))
                }
                val body = response.body?.string() ?: return@withContext Result.success(emptyList())
                val arr = JSONArray(body)
                val results = buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val lat = obj.optString("lat").toDoubleOrNull() ?: continue
                        val lon = obj.optString("lon").toDoubleOrNull() ?: continue
                        val display = obj.optString("display_name", "")
                        val name = obj.optString("name").ifBlank {
                            display.substringBefore(",").trim()
                        }
                        if (display.isNotBlank()) {
                            add(
                                NominatimPlaceResult(
                                    displayName = display,
                                    shortName = name.ifBlank { display },
                                    latitude = lat,
                                    longitude = lon
                                )
                            )
                        }
                    }
                }
                synchronized(searchCache) {
                    if (searchCache.size > 40) {
                        val firstKey = searchCache.keys.firstOrNull()
                        if (firstKey != null) searchCache.remove(firstKey)
                    }
                    searchCache[cacheKey] = results
                }
                Result.success(results)
            }
        } catch (_: Exception) {
            Result.failure(IllegalStateException("Offline or unable to search places."))
        }
    }

    /**
     * Queries public OSRM routing API for a road polyline between waypoints.
     * Caches successful routes in memory so weak/dropped mobile data stays smooth.
     * Falls back cleanly to a straight-line polyline when offline or unreachable.
     */
    suspend fun fetchRoute(
        waypoints: List<Pair<Double, Double>>
    ): RouteResult = withContext(Dispatchers.IO) {
        if (waypoints.size < 2) {
            return@withContext RouteResult(waypoints, 0.0, null, isFallback = true)
        }
        val cacheKey = waypoints.joinToString(";") { (lat, lon) ->
            "${"%.4f".format(java.util.Locale.US, lat)},${"%.4f".format(java.util.Locale.US, lon)}"
        }
        synchronized(routeCache) {
            routeCache[cacheKey]?.let { return@withContext it }
        }
        val straightDist = waypoints.zipWithNext().sumOf { (a, b) ->
            LocationHelper.distanceMeters(a.first, a.second, b.first, b.second)
        }

        try {
            val coordsParam = waypoints.joinToString(";") { (lat, lon) -> "$lon,$lat" }
            val url = "https://router.project-osrm.org/route/v1/driving/$coordsParam?overview=full&geometries=geojson"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "PerfectMemory-Android")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext RouteResult(waypoints, straightDist, null, isFallback = true)
                }
                val body = response.body?.string() ?: return@withContext RouteResult(waypoints, straightDist, null, isFallback = true)
                val root = JSONObject(body)
                val routes = root.optJSONArray("routes")
                val route = routes?.optJSONObject(0) ?: return@withContext RouteResult(waypoints, straightDist, null, isFallback = true)
                val distance = route.optDouble("distance", straightDist)
                val duration = route.optDouble("duration", -1.0).takeIf { it > 0 }
                val coords = route.optJSONObject("geometry")?.optJSONArray("coordinates")
                val polyPoints = buildList {
                    if (coords != null) {
                        for (i in 0 until coords.length()) {
                            val pt = coords.optJSONArray(i) ?: continue
                            val lon = pt.optDouble(0, Double.NaN)
                            val lat = pt.optDouble(1, Double.NaN)
                            if (!lat.isNaN() && !lon.isNaN()) add(lat to lon)
                        }
                    }
                }
                if (polyPoints.size >= 2) {
                    val res = RouteResult(polyPoints, distance, duration, isFallback = false)
                    synchronized(routeCache) {
                        if (routeCache.size > 30) {
                            routeCache.keys.firstOrNull()?.let { routeCache.remove(it) }
                        }
                        routeCache[cacheKey] = res
                    }
                    res
                } else {
                    RouteResult(waypoints, straightDist, null, isFallback = true)
                }
            }
        } catch (_: Exception) {
            RouteResult(waypoints, straightDist, null, isFallback = true)
        }
    }

    fun formatRoadSummary(route: RouteResult, isBangla: Boolean = false): String {
        val distKm = route.distanceMeters / 1000.0
        val distLabel = if (distKm < 1.0) {
            val m = route.distanceMeters.toInt()
            if (isBangla) "$m মিটার" else "$m m"
        } else {
            val fmt = "%.1f".format(java.util.Locale.US, distKm)
            if (isBangla) "$fmt কিমি" else "$fmt km"
        }
        val eta = LocationHelper.estimateEtaText(route.distanceMeters, route.durationSeconds, isBangla)
        return "$distLabel • $eta"
    }
}
