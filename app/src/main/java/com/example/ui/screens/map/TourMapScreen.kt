package com.example.ui.screens.map

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.graphics.drawable.GradientDrawable
import android.location.Location
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddLocationAlt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Navigation
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.data.model.MapPin
import com.example.data.model.MemoryEntry
import com.example.data.model.Notebook
import com.example.data.service.LocationHelper
import com.example.ui.components.DateFormatters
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
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay

@Composable
fun TourMapScreen(
    mapPins: List<MapPin>,
    entriesWithLocation: List<MemoryEntry>,
    notebooks: List<Notebook>,
    focusLatLon: Pair<Double, Double>?,
    onSavePin: (title: String, note: String, placeName: String, lat: Double, lon: Double, notebookId: String?) -> Unit,
    onDeletePin: (String) -> Unit,
    onOpenMemory: (notebookId: String, entryId: String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val palette = LocalJournalPalette.current

    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        )
    }

    var liveLocation by remember { mutableStateOf<Location?>(null) }
    var mapViewRef by remember { mutableStateOf<MapView?>(null) }
    var myLocationOverlay by remember { mutableStateOf<MyLocationNewOverlay?>(null) }
    var selectedPin by remember { mutableStateOf<MapPin?>(null) }
    var selectedEntry by remember { mutableStateOf<MemoryEntry?>(null) }
    var draftPinCoords by remember { mutableStateOf<Triple<Double, Double, String>?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        hasLocationPermission = granted
        if (!granted) {
            onShowMessage("Location permission denied. Long-press anywhere on the map to drop a pin.")
        }
    }

    // Observe real-time GPS location when permission is granted
    LaunchedEffect(hasLocationPermission) {
        if (hasLocationPermission) {
            LocationHelper.observeLocationUpdates(context).collect { loc ->
                liveLocation = loc
            }
        }
    }

    fun enableLocationOverlay(mv: MapView) {
        if (!hasLocationPermission || myLocationOverlay != null) return
        try {
            val provider = GpsMyLocationProvider(context)
            val overlay = MyLocationNewOverlay(provider, mv).apply {
                enableMyLocation()
            }
            mv.overlays.add(overlay)
            myLocationOverlay = overlay
        } catch (_: Exception) {
        }
    }

    fun centerOnUser() {
        if (!hasLocationPermission) {
            permissionLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
            return
        }
        val mv = mapViewRef ?: return
        val loc = liveLocation
        if (loc != null) {
            mv.controller.animateTo(GeoPoint(loc.latitude, loc.longitude), 15.5, 600L)
        } else {
            scope.launch {
                LocationHelper.getLastKnownLocation(context)
                    .onSuccess {
                        mv.controller.animateTo(GeoPoint(it.latitude, it.longitude), 15.5, 600L)
                    }
                    .onFailure {
                        onShowMessage("Waiting for GPS signal…")
                    }
            }
        }
    }

    fun openDraftPin(lat: Double, lon: Double) {
        draftPinCoords = Triple(lat, lon, "")
        scope.launch {
            val place = LocationHelper.reverseGeocodeSafe(context, lat, lon)
            draftPinCoords = Triple(lat, lon, place)
        }
    }

    // Refresh markers cleanly whenever saved pins or entry locations change
    LaunchedEffect(mapPins, entriesWithLocation, mapViewRef, hasLocationPermission) {
        val mv = mapViewRef ?: return@LaunchedEffect
        enableLocationOverlay(mv)

        // Remove previous Marker overlays while preserving MapEventsOverlay & MyLocationNewOverlay
        mv.overlays.removeAll { it is Marker }

        mapPins.forEach { pin ->
            val marker = Marker(mv).apply {
                position = GeoPoint(pin.latitude, pin.longitude)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                title = pin.title
                icon = createPinDrawable(AndroidColor.parseColor("#8C6A3F"))
                setOnMarkerClickListener { _, _ ->
                    selectedEntry = null
                    selectedPin = pin
                    mv.controller.animateTo(position, mv.zoomLevelDouble.coerceAtLeast(13.0), 400L)
                    true
                }
            }
            mv.overlays.add(marker)
        }

        entriesWithLocation.forEach { entry ->
            val lat = entry.latitude ?: return@forEach
            val lon = entry.longitude ?: return@forEach
            val marker = Marker(mv).apply {
                position = GeoPoint(lat, lon)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                title = entry.title
                icon = createPinDrawable(AndroidColor.parseColor("#3E6B52"))
                setOnMarkerClickListener { _, _ ->
                    selectedPin = null
                    selectedEntry = entry
                    mv.controller.animateTo(position, mv.zoomLevelDouble.coerceAtLeast(13.0), 400L)
                    true
                }
            }
            mv.overlays.add(marker)
        }

        mv.invalidate()
    }

    LaunchedEffect(focusLatLon, mapViewRef) {
        val mv = mapViewRef ?: return@LaunchedEffect
        focusLatLon?.let { (lat, lon) ->
            mv.controller.animateTo(GeoPoint(lat, lon), 15.0, 500L)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            myLocationOverlay?.disableMyLocation()
            mapViewRef?.onDetach()
            mapViewRef = null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        // Minimal editorial top header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Map",
                    fontFamily = LoraFontFamily,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                val totalPins = mapPins.size + entriesWithLocation.size
                Text(
                    text = if (totalPins == 0) "Long-press map to drop a pin" else "$totalPins saved ${if (totalPins == 1) "place" else "places"}",
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .border(1.dp, palette.hairline, RoundedCornerShape(10.dp))
                        .clickable {
                            val loc = liveLocation
                            if (loc != null) {
                                openDraftPin(loc.latitude, loc.longitude)
                            } else if (!hasLocationPermission) {
                                permissionLauncher.launch(
                                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                                )
                            } else {
                                onShowMessage("Waiting for live GPS fix. Or long-press directly on the map.")
                            }
                        }
                        .testTag("drop_gps_pin_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Outlined.AddLocationAlt, contentDescription = "Pin current GPS", tint = palette.accent, modifier = Modifier.size(18.dp))
                        Text("Pin", fontFamily = InterFontFamily, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.accent)
                    }
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = palette.hairline)

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            AndroidView(
                factory = { ctx ->
                    MapView(ctx).apply {
                        setTileSource(TileSourceFactory.MAPNIK)
                        setMultiTouchControls(true)
                        controller.setZoom(3.0)
                        controller.setCenter(GeoPoint(23.685, 90.356))

                        val eventsOverlay = MapEventsOverlay(object : MapEventsReceiver {
                            override fun singleTapConfirmedHelper(p: GeoPoint): Boolean {
                                selectedPin = null
                                selectedEntry = null
                                return false
                            }

                            override fun longPressHelper(p: GeoPoint): Boolean {
                                openDraftPin(p.latitude, p.longitude)
                                return true
                            }
                        })
                        overlays.add(0, eventsOverlay)
                        mapViewRef = this
                        enableLocationOverlay(this)
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            // Locate Me button
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = if (selectedPin != null || selectedEntry != null) 196.dp else 20.dp)
                    .size(48.dp)
                    .border(1.dp, palette.hairline, CircleShape)
                    .clickable { centerOnUser() }
                    .testTag("locate_me_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.MyLocation,
                        contentDescription = "Locate me",
                        tint = palette.accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            // Bottom Sheet Card for selected custom MapPin
            androidx.compose.animation.AnimatedVisibility(
                visible = selectedPin != null,
                enter = slideInVertically { it },
                exit = slideOutVertically { it },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(14.dp)
            ) {
                selectedPin?.let { pin ->
                    val distText = liveLocation?.let {
                        LocationHelper.formatDistance(
                            LocationHelper.distanceMeters(it.latitude, it.longitude, pin.latitude, pin.longitude)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, palette.hairline, RoundedCornerShape(14.dp))
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Place, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(pin.title, fontFamily = LoraFontFamily, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        text = buildString {
                                            append(pin.placeName)
                                            if (distText != null) append(" • $distText")
                                        },
                                        fontFamily = InterFontFamily,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = { onDeletePin(pin.id); selectedPin = null }) {
                                    Icon(Icons.Outlined.Delete, contentDescription = "Delete pin", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
                                }
                                IconButton(onClick = { selectedPin = null }) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Dismiss", modifier = Modifier.size(19.dp))
                                }
                            }
                            if (pin.note.isNotBlank()) {
                                Text(pin.note, fontFamily = InterFontFamily, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface, maxLines = 2)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${DateFormatters.shortDate(pin.createdAt)} • ${LocationHelper.formatCoords(pin.latitude, pin.longitude)}",
                                    fontFamily = InterFontFamily,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    onClick = {
                                        val ok = LocationHelper.launchTurnByTurnNavigation(context, pin.latitude, pin.longitude, pin.title)
                                        if (!ok) onShowMessage("No navigation app installed.")
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = MaterialTheme.colorScheme.onPrimary),
                                    modifier = Modifier.height(48.dp).testTag("navigate_pin_button")
                                ) {
                                    Icon(Icons.Outlined.Navigation, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Navigate", fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Sheet Card for selected MemoryEntry location
            androidx.compose.animation.AnimatedVisibility(
                visible = selectedEntry != null,
                enter = slideInVertically { it },
                exit = slideOutVertically { it },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(14.dp)
            ) {
                selectedEntry?.let { entry ->
                    val lat = entry.latitude ?: return@let
                    val lon = entry.longitude ?: return@let
                    val distText = liveLocation?.let {
                        LocationHelper.formatDistance(
                            LocationHelper.distanceMeters(it.latitude, it.longitude, lat, lon)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, palette.hairline, RoundedCornerShape(14.dp))
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(entry.title, fontFamily = LoraFontFamily, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    Text(
                                        text = buildString {
                                            append(entry.locationName ?: LocationHelper.formatCoords(lat, lon))
                                            if (distText != null) append(" • $distText")
                                        },
                                        fontFamily = InterFontFamily,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { selectedEntry = null }) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Dismiss")
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = { onOpenMemory(entry.notebookId, entry.id) },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = palette.subtleSurface, contentColor = MaterialTheme.colorScheme.onSurface),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Text("Open Entry", fontFamily = InterFontFamily, fontSize = 12.sp)
                                }
                                Button(
                                    onClick = {
                                        val ok = LocationHelper.launchTurnByTurnNavigation(context, lat, lon, entry.title)
                                        if (!ok) onShowMessage("No navigation app installed.")
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = MaterialTheme.colorScheme.onPrimary),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(Icons.Outlined.Navigation, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Navigate", fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Save dropped pin dialog
    draftPinCoords?.let { (lat, lon, initialPlace) ->
        var pinTitle by remember(lat, lon) { mutableStateOf("") }
        var pinNote by remember(lat, lon) { mutableStateOf("") }
        var placeName by remember(initialPlace) { mutableStateOf(initialPlace) }
        var selectedNbId by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { draftPinCoords = null },
            title = { Text("Save Map Pin", fontFamily = LoraFontFamily) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = LocationHelper.formatCoords(lat, lon),
                        fontFamily = InterFontFamily,
                        fontSize = 11.sp,
                        color = palette.accent
                    )
                    OutlinedTextField(
                        value = pinTitle,
                        onValueChange = { pinTitle = it },
                        label = { Text("Title") },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = palette.accent, unfocusedBorderColor = palette.hairline),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = placeName,
                        onValueChange = { placeName = it },
                        label = { Text("Place Name") },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = palette.accent, unfocusedBorderColor = palette.hairline),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = pinNote,
                        onValueChange = { pinNote = it },
                        label = { Text("Note (optional)") },
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = palette.accent, unfocusedBorderColor = palette.hairline),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (notebooks.isNotEmpty()) {
                        Text("Link to notebook (optional)", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            notebooks.take(3).forEach { nb ->
                                val active = selectedNbId == nb.id
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (active) palette.accentSoft else MaterialTheme.colorScheme.surfaceVariant)
                                        .border(1.dp, if (active) palette.accent else palette.hairline, RoundedCornerShape(8.dp))
                                        .clickable { selectedNbId = if (active) null else nb.id }
                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    Text(nb.title, fontSize = 11.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onSavePin(pinTitle, pinNote, placeName, lat, lon, selectedNbId)
                    draftPinCoords = null
                }) { Text("Save Pin", color = palette.accent, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { draftPinCoords = null }) { Text("Cancel") }
            }
        )
    }
}

private fun createPinDrawable(fillColor: Int): GradientDrawable {
    return GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(fillColor)
        setStroke(6, AndroidColor.WHITE)
        setSize(42, 42)
    }
}
