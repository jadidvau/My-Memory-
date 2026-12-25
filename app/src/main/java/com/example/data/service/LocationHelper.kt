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
import java.util.Locale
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

object LocationHelper {
    const val DHAKA_DEFAULT_LAT = 23.8103
    const val DHAKA_DEFAULT_LON = 90.4125
    const val DEFAULT_FOCUS_ZOOM = 16.5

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

    @Suppress("DEPRECATION")
    suspend fun reverseGeocodeSafe(context: Context, lat: Double, lon: Double): String = withContext(Dispatchers.IO) {
        try {
            if (!Geocoder.isPresent()) return@withContext formatCoords(lat, lon)
            val geocoder = Geocoder(context, Locale.getDefault())
            val addresses = geocoder.getFromLocation(lat, lon, 1)
            val addr = addresses?.firstOrNull()
            if (addr != null) {
                val parts = listOfNotNull(
                    addr.featureName?.takeIf { !it.matches(Regex("[0-9+\\-\\s]+")) },
                    addr.subLocality ?: addr.locality,
                    addr.adminArea
                ).distinct()
                if (parts.isNotEmpty()) return@withContext parts.take(2).joinToString(", ")
            }
            formatCoords(lat, lon)
        } catch (_: Exception) {
            formatCoords(lat, lon)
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
