package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.data.service.LocationHelper
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalJournalPalette
import com.example.ui.theme.LoraFontFamily
import kotlinx.coroutines.launch
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker

@Composable
fun LocationPickerDialog(
    initialName: String?,
    initialLat: Double?,
    initialLon: Double?,
    onDismiss: () -> Unit,
    onConfirm: (placeName: String, lat: Double, lon: Double) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val palette = LocalJournalPalette.current

    var placeName by remember { mutableStateOf(initialName ?: "") }
    var selectedLat by remember { mutableStateOf(initialLat) }
    var selectedLon by remember { mutableStateOf(initialLon) }
    var statusText by remember { mutableStateOf("Tap anywhere on the map or use live GPS") }
    var isFetchingGps by remember { mutableStateOf(false) }
    var mapViewRef by remember { mutableStateOf<MapView?>(null) }
    var activeMarker by remember { mutableStateOf<Marker?>(null) }

    fun placeMarkerOnMap(lat: Double, lon: Double, center: Boolean = false) {
        selectedLat = lat
        selectedLon = lon
        val mv = mapViewRef ?: return
        val point = GeoPoint(lat, lon)
        if (activeMarker == null) {
            activeMarker = Marker(mv).apply {
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                title = placeName.ifBlank { "Selected Location" }
                mv.overlays.add(this)
            }
        }
        activeMarker?.position = point
        if (center) mv.controller.animateTo(point, 15.0, 500L)
        mv.invalidate()
    }

    fun fetchLiveGps() {
        isFetchingGps = true
        statusText = "Reading GPS…"
        scope.launch {
            val result = LocationHelper.getLastKnownLocation(context)
            isFetchingGps = false
            result.onSuccess { loc ->
                placeMarkerOnMap(loc.latitude, loc.longitude, center = true)
                if (placeName.isBlank()) placeName = loc.placeName
                statusText = LocationHelper.formatCoords(loc.latitude, loc.longitude)
            }.onFailure { err ->
                statusText = err.localizedMessage ?: "No GPS fix yet. Tap the map to place a pin."
            }
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) fetchLiveGps()
        else statusText = "Location permission denied. Tap the map to pick a spot manually."
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .border(1.dp, palette.hairline, RoundedCornerShape(16.dp))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Pick Location", fontFamily = LoraFontFamily, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, palette.hairline, RoundedCornerShape(12.dp))
                ) {
                    AndroidView(
                        factory = { ctx ->
                            MapView(ctx).apply {
                                setTileSource(TileSourceFactory.MAPNIK)
                                setMultiTouchControls(true)
                                val startLat = initialLat ?: LocationHelper.BD_CENTER_LAT
                                val startLon = initialLon ?: LocationHelper.BD_CENTER_LON
                                val startZoom = if (initialLat != null) 14.5 else LocationHelper.BD_OVERVIEW_ZOOM
                                controller.setZoom(startZoom)
                                controller.setCenter(GeoPoint(startLat, startLon))
                                if (initialLat == null) {
                                    post {
                                        runCatching { zoomToBoundingBox(LocationHelper.BANGLADESH_BOUNDS, false, 24) }
                                    }
                                }
                                mapViewRef = this

                                val tapOverlay = MapEventsOverlay(object : MapEventsReceiver {
                                    override fun singleTapConfirmedHelper(p: GeoPoint): Boolean {
                                        placeMarkerOnMap(p.latitude, p.longitude)
                                        statusText = LocationHelper.formatCoords(p.latitude, p.longitude)
                                        scope.launch {
                                            val name = LocationHelper.reverseGeocodeSafe(ctx, p.latitude, p.longitude)
                                            if (placeName.isBlank()) placeName = name
                                        }
                                        return true
                                    }

                                    override fun longPressHelper(p: GeoPoint): Boolean = singleTapConfirmedHelper(p)
                                })
                                overlays.add(0, tapOverlay)
                                if (initialLat != null && initialLon != null) {
                                    placeMarkerOnMap(initialLat, initialLon)
                                }
                            }
                        },
                        modifier = Modifier.matchParentSize()
                    )
                }

                DisposableEffect(Unit) {
                    onDispose {
                        mapViewRef?.onDetach()
                        mapViewRef = null
                    }
                }

                OutlinedButton(
                    onClick = {
                        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        if (fine || coarse) fetchLiveGps()
                        else permLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    if (isFetchingGps) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = palette.accent)
                    } else {
                        Icon(Icons.Outlined.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp), tint = palette.accent)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Use Current GPS Location", fontFamily = InterFontFamily, color = palette.accent)
                }

                Text(statusText, fontFamily = InterFontFamily, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

                OutlinedTextField(
                    value = placeName,
                    onValueChange = { placeName = it },
                    label = { Text("Place Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = palette.accent, unfocusedBorderColor = palette.hairline),
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        val la = selectedLat
                        val lo = selectedLon
                        if (la != null && lo != null) {
                            onConfirm(placeName.trim().ifBlank { LocationHelper.formatCoords(la, lo) }, la, lo)
                        }
                    },
                    enabled = selectedLat != null && selectedLon != null,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = MaterialTheme.colorScheme.onPrimary),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("Save Location", fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
