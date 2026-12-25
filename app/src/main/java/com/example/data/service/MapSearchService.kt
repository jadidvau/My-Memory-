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

    suspend fun searchPlaces(query: String): Result<List<NominatimPlaceResult>> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return@withContext Result.success(emptyList())
        val cacheKey = trimmed.lowercase()
        synchronized(searchCache) {
            searchCache[cacheKey]?.let { return@withContext Result.success(it) }
        }

        try {
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            val url = "https://nominatim.openstreetmap.org/search?format=json&limit=6&addressdetails=1&q=$encoded"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "PerfectMemory-Android")
                .header("Accept", "application/json")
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
     * Falls back cleanly to a straight-line polyline when offline or unreachable.
     */
    suspend fun fetchRoute(
        waypoints: List<Pair<Double, Double>>
    ): RouteResult = withContext(Dispatchers.IO) {
        if (waypoints.size < 2) {
            return@withContext RouteResult(waypoints, 0.0, null, isFallback = true)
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
                    RouteResult(polyPoints, distance, duration, isFallback = false)
                } else {
                    RouteResult(waypoints, straightDist, null, isFallback = true)
                }
            }
        } catch (_: Exception) {
            RouteResult(waypoints, straightDist, null, isFallback = true)
        }
    }
}
