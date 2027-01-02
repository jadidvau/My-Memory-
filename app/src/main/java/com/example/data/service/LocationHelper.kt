package com.example.data.service

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Bundle
import android.os.Looper
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.osmdroid.util.BoundingBox
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class PickedLocation(
    val placeName: String,
    val latitude: Double,
    val longitude: Double
)

data class ReverseGeoDetail(
    val displayName: String,
    val villageOrArea: String = "",
    val upazila: String = "",
    val district: String = "",
    val division: String = ""
) {
    /** Compact District/Upazila label used for multi-district trip summaries. */
    val regionLabel: String
        get() = when {
            upazila.isNotBlank() && district.isNotBlank() -> "$upazila, $district"
            district.isNotBlank() -> district
            upazila.isNotBlank() -> upazila
            division.isNotBlank() -> division
            else -> ""
        }
}

object LocationHelper {
    // Full Bangladesh geographic bounding box (every division, district, upazila, & village)
    const val BD_MIN_LAT = 20.5
    const val BD_MAX_LAT = 26.7
    const val BD_MIN_LON = 88.0
    const val BD_MAX_LON = 92.8
    const val BD_CENTER_LAT = 23.6850
    const val BD_CENTER_LON = 90.3563
    const val BD_OVERVIEW_ZOOM = 7.0
    const val DEFAULT_FOCUS_ZOOM = 16.5

    val BANGLADESH_BOUNDS: BoundingBox
        get() = BoundingBox(BD_MAX_LAT, BD_MAX_LON, BD_MIN_LAT, BD_MIN_LON)

    // Backwards-compatible alias pointing to geographic center of Bangladesh (never Dhaka-biased)
    const val DHAKA_DEFAULT_LAT = BD_CENTER_LAT
    const val DHAKA_DEFAULT_LON = BD_CENTER_LON

    private val geoHttpClient = OkHttpClient.Builder()
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private val reverseCache = LinkedHashMap<String, ReverseGeoDetail>()
    private val rawCoordRegex = Regex("^-?\\d+\\.\\d+,\\s*-?\\d+\\.\\d+$")

    fun isRawCoordinates(label: String): Boolean = rawCoordRegex.matches(label.trim())

    fun isInsideBangladesh(lat: Double, lon: Double): Boolean {
        return lat in BD_MIN_LAT..BD_MAX_LAT && lon in BD_MIN_LON..BD_MAX_LON
    }

    @SuppressLint("MissingPermission")
    suspend fun getLastKnownLocation(context: Context): Result<PickedLocation> = withContext(Dispatchers.IO) {
        try {
            val fusedLoc = tryFetchFusedCurrentLocation(context)
            val bestLocation = fusedLoc ?: fetchLocationManagerBest(context)
            if (bestLocation == null) {
                return@withContext Result.failure(IllegalStateException("Waiting for GPS signal…"))
            }
            val label = reverseGeocodeSafe(context, bestLocation.latitude, bestLocation.longitude)
            Result.success(
                PickedLocation(
                    placeName = label,
                    latitude = bestLocation.latitude,
                    longitude = bestLocation.longitude
                )
            )
        } catch (e: SecurityException) {
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun tryFetchFusedCurrentLocation(context: Context): Location? {
        return try {
            val client = LocationServices.getFusedLocationProviderClient(context)
            val last = suspendCancellableCoroutine<Location?> { cont ->
                client.lastLocation
                    .addOnSuccessListener { loc -> if (cont.isActive) cont.resume(loc) }
                    .addOnFailureListener { if (cont.isActive) cont.resume(null) }
            }
            if (last != null && last.accuracy <= 60f) return last
            val cts = CancellationTokenSource()
            suspendCancellableCoroutine { cont ->
                cont.invokeOnCancellation { cts.cancel() }
                client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token)
                    .addOnSuccessListener { loc -> if (cont.isActive) cont.resume(loc ?: last) }
                    .addOnFailureListener { if (cont.isActive) cont.resume(last) }
            }
        } catch (_: Exception) {
            null
        }
    }

    @SuppressLint("MissingPermission")
    private fun fetchLocationManagerBest(context: Context): Location? {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )
        var best: Location? = null
        for (provider in providers) {
            val loc = try {
                if (lm.isProviderEnabled(provider)) lm.getLastKnownLocation(provider) else null
            } catch (_: Exception) {
                null
            }
            if (loc != null && (best == null || loc.accuracy < best.accuracy)) {
                best = loc
            }
        }
        return best
    }

    /**
     * Streams high-accuracy real-time GPS updates via FusedLocationProviderClient
     * with automatic fallback to platform LocationManager when Play Services is unavailable.
     */
    @SuppressLint("MissingPermission")
    fun observeLocationUpdates(context: Context): Flow<Location> = callbackFlow {
        val fusedClient = try {
            LocationServices.getFusedLocationProviderClient(context)
        } catch (_: Exception) {
            null
        }
        var fusedActive = false

        val fusedCallback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { trySend(it) }
            }
        }

        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val lmListener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                trySend(location)
            }
            @Deprecated("Deprecated in Java")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
            override fun onProviderEnabled(provider: String) {}
            override fun onProviderDisabled(provider: String) {}
        }

        if (fusedClient != null) {
            try {
                val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 2000L)
                    .setMinUpdateIntervalMillis(1000L)
                    .setMinUpdateDistanceMeters(2f)
                    .setWaitForAccurateLocation(false)
                    .build()
                fusedClient.requestLocationUpdates(request, fusedCallback, Looper.getMainLooper())
                fusedActive = true
                fusedClient.lastLocation.addOnSuccessListener { loc ->
                    if (loc != null) trySend(loc)
                }
            } catch (_: SecurityException) {
                close()
                return@callbackFlow
            } catch (_: Exception) {
                fusedActive = false
            }
        }

        if (!fusedActive) {
            try {
                if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                    lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 2000L, 2f, lmListener, Looper.getMainLooper())
                }
                if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                    lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 3500L, 5f, lmListener, Looper.getMainLooper())
                }
                fetchLocationManagerBest(context)?.let { trySend(it) }
            } catch (_: Exception) {
                close()
            }
        }

        awaitClose {
            if (fusedActive && fusedClient != null) {
                try {
                    fusedClient.removeLocationUpdates(fusedCallback)
                } catch (_: Exception) {
                }
            } else {
                try {
                    lm.removeUpdates(lmListener)
                } catch (_: Exception) {
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun getQuickLastCoordinates(context: Context): Pair<Double, Double>? = withContext(Dispatchers.IO) {
        try {
            val fused = try {
                val client = LocationServices.getFusedLocationProviderClient(context)
                suspendCancellableCoroutine<Location?> { cont ->
                    client.lastLocation
                        .addOnSuccessListener { loc -> if (cont.isActive) cont.resume(loc) }
                        .addOnFailureListener { if (cont.isActive) cont.resume(null) }
                }
            } catch (_: Exception) {
                null
            }
            val loc = fused ?: fetchLocationManagerBest(context)
            loc?.let { it.latitude to it.longitude }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * High-accuracy reverse geocoding covering all of Bangladesh (divisions, districts,
     * upazilas, unions, villages, bazars, highways). Uses Android Geocoder first, then
     * falls back to OpenStreetMap Nominatim (zoom=18&addressdetails=1) in EN+BN.
     */
    @Suppress("DEPRECATION")
    suspend fun reverseGeocodeDetailed(
        context: Context,
        lat: Double,
        lon: Double,
        preferBangla: Boolean = false
    ): ReverseGeoDetail = withContext(Dispatchers.IO) {
        val cacheKey = "${"%.4f".format(Locale.US, lat)},${"%.4f".format(Locale.US, lon)}|${if (preferBangla) "bn" else "en"}"
        synchronized(reverseCache) {
            reverseCache[cacheKey]?.let { return@withContext it }
        }

        // 1. Try Nominatim reverse API first for rural BD accuracy (union/village/upazila/district),
        //    or merge cleanly with Android Geocoder. If offline, Android Geocoder handles it cleanly.
        val geocoderDetail = tryAndroidGeocoder(context, lat, lon, preferBangla)
        val hasRichLocal = geocoderDetail != null &&
            geocoderDetail.displayName.isNotBlank() &&
            !isRawCoordinates(geocoderDetail.displayName) &&
            (geocoderDetail.upazila.isNotBlank() || geocoderDetail.district.isNotBlank()) &&
            !geocoderDetail.displayName.equals("Unknown location", ignoreCase = true)

        val finalDetail = if (hasRichLocal) {
            geocoderDetail!!
        } else {
            val nominatim = tryNominatimReverse(lat, lon, preferBangla)
            when {
                nominatim != null && nominatim.displayName.isNotBlank() -> {
                    // Merge any missing fields from Android Geocoder
                    ReverseGeoDetail(
                        displayName = nominatim.displayName,
                        villageOrArea = nominatim.villageOrArea.ifBlank { geocoderDetail?.villageOrArea.orEmpty() },
                        upazila = nominatim.upazila.ifBlank { geocoderDetail?.upazila.orEmpty() },
                        district = nominatim.district.ifBlank { geocoderDetail?.district.orEmpty() },
                        division = nominatim.division.ifBlank { geocoderDetail?.division.orEmpty() }
                    )
                }
                geocoderDetail != null && geocoderDetail.displayName.isNotBlank() -> geocoderDetail
                else -> ReverseGeoDetail(displayName = formatCoords(lat, lon))
            }
        }

        if (!isRawCoordinates(finalDetail.displayName)) {
            synchronized(reverseCache) {
                if (reverseCache.size > 160) {
                    reverseCache.keys.firstOrNull()?.let { reverseCache.remove(it) }
                }
                reverseCache[cacheKey] = finalDetail
            }
        }
        finalDetail
    }

    suspend fun reverseGeocodeSafe(context: Context, lat: Double, lon: Double): String {
        val isBn = Locale.getDefault().language.equals("bn", ignoreCase = true)
        return reverseGeocodeDetailed(context, lat, lon, preferBangla = isBn).displayName
    }

    @Suppress("DEPRECATION")
    private fun tryAndroidGeocoder(
        context: Context,
        lat: Double,
        lon: Double,
        preferBangla: Boolean
    ): ReverseGeoDetail? {
        return try {
            if (!Geocoder.isPresent()) return null
            val locale = if (preferBangla) Locale("bn", "BD") else Locale("en", "BD")
            val geocoder = Geocoder(context, locale)
            val addr = geocoder.getFromLocation(lat, lon, 1)?.firstOrNull() ?: return null

            val feature = addr.featureName?.trim()
                ?.takeIf { it.isNotBlank() && !it.matches(Regex("[0-9+\\-\\s.,°]+")) && !it.equals("Unnamed Road", ignoreCase = true) }
            val subLocality = addr.subLocality?.trim()?.takeIf { it.isNotBlank() }
            val thoroughfare = addr.thoroughfare?.trim()?.takeIf { it.isNotBlank() && !it.equals("Unnamed Road", ignoreCase = true) }
            val locality = addr.locality?.trim()?.takeIf { it.isNotBlank() }
            val subAdmin = addr.subAdminArea?.trim()?.takeIf { it.isNotBlank() }
            val admin = addr.adminArea?.trim()?.takeIf { it.isNotBlank() }

            val village = subLocality ?: feature ?: thoroughfare ?: ""
            val upazila = (if (locality != null && locality != village) locality else subAdmin) ?: ""
            val district = (subAdmin ?: admin ?: "").replace(" District", "", ignoreCase = true)
                .replace(" Division", "", ignoreCase = true).trim()
            val division = (admin ?: "").trim()

            val parts = listOfNotNull(
                village.takeIf { it.isNotBlank() },
                upazila.takeIf { it.isNotBlank() && !it.equals(village, ignoreCase = true) },
                district.takeIf { it.isNotBlank() && !it.equals(upazila, ignoreCase = true) && !it.equals(village, ignoreCase = true) }
            ).distinctBy { it.lowercase() }

            val label = parts.take(3).joinToString(", ")
            if (label.isBlank()) null
            else ReverseGeoDetail(
                displayName = label,
                villageOrArea = village,
                upazila = upazila,
                district = district,
                division = division
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun tryNominatimReverse(
        lat: Double,
        lon: Double,
        preferBangla: Boolean
    ): ReverseGeoDetail? {
        return try {
            val langHeader = if (preferBangla) "bn,en" else "en,bn"
            val latStr = "%.6f".format(Locale.US, lat)
            val lonStr = "%.6f".format(Locale.US, lon)
            val url = "https://nominatim.openstreetmap.org/reverse?format=json&lat=$latStr&lon=$lonStr&zoom=18&addressdetails=1"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "PerfectMemory-Android/1.0 (Bangladesh Field Journal)")
                .header("Accept", "application/json")
                .header("Accept-Language", langHeader)
                .build()

            geoHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string() ?: return null
                val root = JSONObject(body)
                val addr = root.optJSONObject("address")

                val name = root.optString("name", "").trim()
                    .takeIf { it.isNotBlank() && !it.equals("Unnamed Road", ignoreCase = true) }
                val village = addr?.let {
                    it.optString("village")
                        .ifBlank { it.optString("hamlet") }
                        .ifBlank { it.optString("neighbourhood") }
                        .ifBlank { it.optString("suburb") }
                        .ifBlank { it.optString("quarter") }
                        .ifBlank { it.optString("amenity") }
                        .ifBlank { it.optString("road") }
                }.orEmpty().trim()
                val unionOrTown = addr?.let {
                    it.optString("town")
                        .ifBlank { it.optString("municipality") }
                        .ifBlank { it.optString("city_district") }
                        .ifBlank { it.optString("borough") }
                        .ifBlank { it.optString("city") }
                }.orEmpty().trim()
                val upazila = addr?.let {
                    it.optString("county")
                        .ifBlank { it.optString("subdistrict") }
                        .ifBlank { it.optString("municipality") }
                        .ifBlank { unionOrTown }
                }.orEmpty().trim()
                    .replace(" Upazila", "", ignoreCase = true)
                    .replace(" Subdistrict", "", ignoreCase = true)
                    .trim()
                val district = addr?.let {
                    it.optString("state_district")
                        .ifBlank { it.optString("city") }
                        .ifBlank { it.optString("region") }
                }.orEmpty().trim()
                    .replace(" District", "", ignoreCase = true)
                    .replace(" Zila", "", ignoreCase = true)
                    .trim()
                val division = addr?.optString("state", "").orEmpty().trim()

                val primarySpot = name ?: village.ifBlank { unionOrTown }
                val parts = listOfNotNull(
                    primarySpot.takeIf { it.isNotBlank() },
                    upazila.takeIf { it.isNotBlank() && !it.equals(primarySpot, ignoreCase = true) },
                    district.takeIf { it.isNotBlank() && !it.equals(upazila, ignoreCase = true) && !it.equals(primarySpot, ignoreCase = true) }
                ).distinctBy { it.lowercase() }

                val label = when {
                    parts.isNotEmpty() -> parts.take(3).joinToString(", ")
                    else -> root.optString("display_name", "")
                        .split(",")
                        .map { it.trim() }
                        .filter { it.isNotBlank() && !it.equals("Bangladesh", ignoreCase = true) && !it.matches(Regex("^\\d{4,}$")) }
                        .take(3)
                        .joinToString(", ")
                }
                if (label.isBlank()) null
                else ReverseGeoDetail(
                    displayName = label,
                    villageOrArea = primarySpot,
                    upazila = upazila,
                    district = district,
                    division = division
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return r * c
    }

    fun formatDistance(meters: Double, isBangla: Boolean = false): String {
        return if (meters < 1000.0) {
            if (isBangla) "${meters.roundToInt()} মিটার দূরে" else "${meters.roundToInt()} m away"
        } else {
            val km = "%.1f".format(meters / 1000.0)
            if (isBangla) "$km কিমি দূরে" else "$km km away"
        }
    }

    fun estimateEtaText(meters: Double, durationSeconds: Double? = null, isBangla: Boolean = false): String {
        val totalMinutes = if (durationSeconds != null && durationSeconds > 0) {
            (durationSeconds / 60.0).roundToInt().coerceAtLeast(1)
        } else {
            // Walking estimate under 1.2 km, realistic city/highway speed otherwise
            val speedMps = if (meters < 1200.0) 1.3 else if (meters < 15000.0) 6.5 else 13.5
            (meters / speedMps / 60.0).roundToInt().coerceAtLeast(1)
        }
        return if (totalMinutes < 60) {
            if (isBangla) "আনুমানিক $totalMinutes মিনিট" else "~$totalMinutes min"
        } else {
            val h = totalMinutes / 60
            val m = totalMinutes % 60
            if (isBangla) {
                if (m == 0) "আনুমানিক $h ঘণ্টা" else "আনুমানিক $h ঘণ্টা $m মি."
            } else {
                if (m == 0) "~${h}h" else "~${h}h ${m}m"
            }
        }
    }

    fun formatCoords(lat: Double, lon: Double): String {
        return "${"%.4f".format(lat)}, ${"%.4f".format(lon)}"
    }

    fun launchTurnByTurnNavigation(context: Context, lat: Double, lon: Double, label: String): Boolean {
        val navIntent = Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=$lat,$lon")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (navIntent.resolveActivity(context.packageManager) != null) {
            context.startActivity(navIntent)
            return true
        }
        val encodedLabel = Uri.encode(label)
        val geoIntent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:$lat,$lon?q=$lat,$lon($encodedLabel)")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (geoIntent.resolveActivity(context.packageManager) != null) {
            context.startActivity(geoIntent)
            true
        } else {
            false
        }
    }
}
