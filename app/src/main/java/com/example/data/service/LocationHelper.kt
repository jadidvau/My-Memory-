package com.example.data.service

import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

data class PickedLocation(
    val placeName: String,
    val latitude: Double,
    val longitude: Double
)

object LocationHelper {

    @SuppressLint("MissingPermission")
    suspend fun getLastKnownLocation(context: Context): Result<PickedLocation> = withContext(Dispatchers.IO) {
        try {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            val providers = listOf(
                LocationManager.GPS_PROVIDER,
                LocationManager.NETWORK_PROVIDER,
                LocationManager.PASSIVE_PROVIDER
            )
            var bestLocation: Location? = null
            for (provider in providers) {
                val loc = try {
                    if (lm.isProviderEnabled(provider)) lm.getLastKnownLocation(provider) else null
                } catch (_: SecurityException) {
                    return@withContext Result.failure(SecurityException("Location permission denied."))
                } catch (_: Exception) {
                    null
                }
                if (loc != null && (bestLocation == null || loc.accuracy < bestLocation.accuracy)) {
                    bestLocation = loc
                }
            }
            if (bestLocation == null) {
                return@withContext Result.failure(
                    IllegalStateException("GPS signal not cached yet. Tap anywhere on the map to drop a pin!")
                )
            }
            val label = reverseGeocodeSafe(context, bestLocation.latitude, bestLocation.longitude)
            Result.success(
                PickedLocation(
                    placeName = label,
                    latitude = bestLocation.latitude,
                    longitude = bestLocation.longitude
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    @Suppress("DEPRECATION")
    suspend fun reverseGeocodeSafe(context: Context, lat: Double, lon: Double): String = withContext(Dispatchers.IO) {
        try {
            if (!Geocoder.isPresent()) {
                return@withContext formatCoords(lat, lon)
            }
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

    fun formatCoords(lat: Double, lon: Double): String {
        return "${"%.4f".format(lat)}, ${"%.4f".format(lon)}"
    }
}
