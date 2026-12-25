package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.data.service.LocationHelper
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalJournalPalette
import com.example.ui.theme.LoraFontFamily
import kotlinx.coroutines.launch

private data class PlacePreset(val name: String, val lat: Double, val lon: Double)

private val QuickPlaces = listOf(
    PlacePreset("Curzon Hall, DU", 23.7269, 90.4027),
    PlacePreset("TSC, Dhaka", 23.7327, 90.3958),
    PlacePreset("Sajek Valley", 23.3820, 92.2938),
    PlacePreset("Cox's Bazar", 21.4272, 92.0058),
    PlacePreset("Jaflong, Sylhet", 25.1636, 92.0175),
    PlacePreset("Bandarban Nilgiri", 21.9110, 92.3237)
)

// Map bounding box centered on Bangladesh & Eastern South Asia for clean offline pin picking
private const val PICKER_MIN_LAT = 20.5
private const val PICKER_MAX_LAT = 26.8
private const val PICKER_MIN_LON = 87.8
private const val PICKER_MAX_LON = 92.9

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
    val journalPalette = LocalJournalPalette.current

    var placeName by remember { mutableStateOf(initialName ?: "") }
    var lat by remember { mutableDoubleStateOf(initialLat ?: 23.7269) }
    var lon by remember { mutableDoubleStateOf(initialLon ?: 90.4027) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isFetchingGps by remember { mutableStateOf(false) }

    fun fetchCurrentGps() {
        isFetchingGps = true
        statusMessage = "Reading device GPS…"
        scope.launch {
            val result = LocationHelper.getLastKnownLocation(context)
            isFetchingGps = false
            result.onSuccess { picked ->
                lat = picked.latitude
                lon = picked.longitude
                if (placeName.isBlank()) placeName = picked.placeName
                statusMessage = "GPS locked: ${LocationHelper.formatCoords(lat, lon)}"
            }.onFailure { err ->
                statusMessage = err.localizedMessage ?: "Could not fetch GPS."
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            fetchCurrentGps()
        } else {
            statusMessage = "Location permission denied. Tap the map below to drop a pin manually!"
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp),
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .border(1.dp, journalPalette.goldAccent.copy(alpha = 0.25f), RoundedCornerShape(26.dp))
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Pin Memory Location",
                            fontFamily = LoraFontFamily,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Use GPS or tap anywhere on the atlas",
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                // Interactive tap-to-drop-pin canvas atlas
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (journalPalette.isDark) Color(0xFF0E1D31) else Color(0xFFEDE3D1))
                        .border(1.dp, journalPalette.goldAccent.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                        .pointerInput(Unit) {
                            detectTapGestures { offset ->
                                val nx = (offset.x / size.width).coerceIn(0f, 1f)
                                val ny = (offset.y / size.height).coerceIn(0f, 1f)
                                lon = PICKER_MIN_LON + nx * (PICKER_MAX_LON - PICKER_MIN_LON)
                                lat = PICKER_MAX_LAT - ny * (PICKER_MAX_LAT - PICKER_MIN_LAT)
                                statusMessage = "Pin dropped at ${LocationHelper.formatCoords(lat, lon)}"
                                scope.launch {
                                    val resolved = LocationHelper.reverseGeocodeSafe(context, lat, lon)
                                    if (placeName.isBlank() || placeName.contains(",")) {
                                        placeName = resolved
                                    }
                                }
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        val gridColor = journalPalette.goldAccent.copy(alpha = 0.14f)
                        val steps = 6
                        for (i in 1 until steps) {
                            val gx = size.width * i / steps
                            val gy = size.height * i / steps
                            drawLine(gridColor, Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 1f)
                            drawLine(gridColor, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f)
                        }

                        // Reference dots for known spots
                        QuickPlaces.forEach { preset ->
                            val px = (((preset.lon - PICKER_MIN_LON) / (PICKER_MAX_LON - PICKER_MIN_LON)).toFloat() * size.width)
                            val py = (((PICKER_MAX_LAT - preset.lat) / (PICKER_MAX_LAT - PICKER_MIN_LAT)).toFloat() * size.height)
                            drawCircle(
                                color = journalPalette.goldAccent.copy(alpha = 0.25f),
                                radius = 4.dp.toPx(),
                                center = Offset(px, py)
                            )
                        }

                        // Active golden dropped pin
                        val pinX = (((lon - PICKER_MIN_LON) / (PICKER_MAX_LON - PICKER_MIN_LON)).coerceIn(0.05, 0.95).toFloat() * size.width)
                        val pinY = (((PICKER_MAX_LAT - lat) / (PICKER_MAX_LAT - PICKER_MIN_LAT)).coerceIn(0.08, 0.92).toFloat() * size.height)
                        drawCircle(
                            color = journalPalette.goldBright.copy(alpha = 0.25f),
                            radius = 18.dp.toPx(),
                            center = Offset(pinX, pinY)
                        )
                        drawCircle(
                            color = journalPalette.goldAccent,
                            radius = 8.dp.toPx(),
                            center = Offset(pinX, pinY)
                        )
                        drawCircle(
                            color = Color.White,
                            radius = 3.dp.toPx(),
                            center = Offset(pinX, pinY)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(10.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xAA0A1320))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = journalPalette.goldBright, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = LocationHelper.formatCoords(lat, lon),
                            color = Color(0xFFF6EFE2),
                            fontFamily = InterFontFamily,
                            fontSize = 11.sp
                        )
                    }
                }

                // Quick campus/tour presets
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickPlaces.forEach { preset ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(journalPalette.goldWash)
                                .border(1.dp, journalPalette.goldAccent.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                                .clickable {
                                    placeName = preset.name
                                    lat = preset.lat
                                    lon = preset.lon
                                    statusMessage = "Selected ${preset.name}"
                                }
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = preset.name,
                                fontFamily = InterFontFamily,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = {
                        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        if (fine || coarse) {
                            fetchCurrentGps()
                        } else {
                            permissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                    Manifest.permission.ACCESS_FINE_LOCATION
                                )
                            )
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    if (isFetchingGps) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = journalPalette.goldAccent)
                    } else {
                        Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp), tint = journalPalette.goldAccent)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Use Current GPS Location", fontFamily = InterFontFamily, color = journalPalette.goldAccent)
                }

                if (statusMessage != null) {
                    Text(
                        text = statusMessage!!,
                        fontFamily = InterFontFamily,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                OutlinedTextField(
                    value = placeName,
                    onValueChange = { placeName = it },
                    label = { Text("Place Name") },
                    placeholder = { Text("e.g., Curzon Hall, Sajek Valley") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = journalPalette.goldAccent,
                        focusedLabelColor = journalPalette.goldAccent
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        val finalName = placeName.trim().ifBlank { LocationHelper.formatCoords(lat, lon) }
                        onConfirm(finalName, lat, lon)
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = journalPalette.goldAccent,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Text("Save Pin", fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
