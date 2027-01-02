package com.example.ui.screens.map

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.GradientDrawable
import android.location.Location
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.AddLocationAlt
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.AltRoute
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Directions
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Navigation
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.VideoCall
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.data.model.Journey
import com.example.data.model.JourneyNode
import com.example.data.model.JourneyNodeRole
import com.example.data.model.MapPin
import com.example.data.model.MemoryEntry
import com.example.data.model.Notebook
import com.example.data.service.AudioRecorderManager
import com.example.data.service.LocationHelper
import com.example.data.service.MapSearchService
import com.example.data.service.NominatimPlaceResult
import com.example.data.service.PoiCategory
import com.example.data.service.PoiResult
import com.example.data.service.PoiSearchService
import com.example.data.service.RouteResult
import com.example.ui.components.DateFormatters
import com.example.ui.screens.journey.CreateEditJourneyDialog
import com.example.ui.screens.journey.JourneyNodeEditorDialog
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalJournalPalette
import com.example.ui.theme.LoraFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import org.osmdroid.views.overlay.Polyline
import kotlin.math.roundToInt

@Composable
fun TourMapScreen(
    mapPins: List<MapPin>,
    entriesWithLocation: List<MemoryEntry>,
    notebooks: List<Notebook>,
    journeys: List<Journey>,
    activeRouteJourneyId: String?,
    focusLatLon: Pair<Double, Double>?,
    audioRecorder: AudioRecorderManager,
    onClearFocus: () -> Unit,
    onClearJourneyRoute: () -> Unit,
    onSavePin: (title: String, note: String, placeName: String, lat: Double, lon: Double, notebookId: String?) -> Unit,
    onDeletePin: (String) -> Unit,
    onSaveJourney: (title: String, subtitle: String, startLabel: String, destLabel: String, coverHex: String, onCreated: (Journey) -> Unit) -> Unit,
    onSaveJourneyNode: (JourneyNode) -> Unit,
    onCopyMedia: suspend (Uri, Boolean) -> Result<String>,
    onOpenMemory: (notebookId: String, entryId: String) -> Unit,
    onShowMessage: (String) -> Unit,
    onOpenStepTracker: () -> Unit = {},
    isWalkTracking: Boolean = false
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val palette = LocalJournalPalette.current
    val s = LocalAppStrings.current

    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        )
    }

    var liveLocation by remember { mutableStateOf<Location?>(null) }
    var hasAutoCenteredOnGps by remember { mutableStateOf(false) }
    var mapViewRef by remember { mutableStateOf<MapView?>(null) }

    var selectedPin by remember { mutableStateOf<MapPin?>(null) }
    var selectedEntry by remember { mutableStateOf<MemoryEntry?>(null) }
    var draftPinCoords by remember { mutableStateOf<Triple<Double, Double, String>?>(null) }

    // Search state (Nominatim)
    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<NominatimPlaceResult>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }
    var selectedSearchPlace by remember { mutableStateOf<NominatimPlaceResult?>(null) }

    // Active OSRM route state (from live GPS to tapped pin or multi-stop Journey)
    var activeNavRoute by remember { mutableStateOf<RouteResult?>(null) }
    var activeJourneyRoute by remember { mutableStateOf<RouteResult?>(null) }
    var isFetchingRoute by remember { mutableStateOf(false) }

    // Nearby POI Discovery (Overpass API)
    var activePoiCategory by remember { mutableStateOf<PoiCategory?>(null) }
    var poiResults by remember { mutableStateOf<List<PoiResult>>(emptyList()) }
    var isLoadingPois by remember { mutableStateOf(false) }
    var selectedPoi by remember { mutableStateOf<PoiResult?>(null) }

    // Animated pin drop feedback
    var showPinDropAnim by remember { mutableStateOf(false) }
    val dropOffsetY = remember { Animatable(-120f) }
    val rippleProgress = remember { Animatable(0f) }

    // Start Journey Node flow from Map
    var showPickJourneyForNode by remember { mutableStateOf(false) }
    var showCreateJourneyDialog by remember { mutableStateOf(false) }
    var nodeDraftTargetJourney by remember { mutableStateOf<Journey?>(null) }
    var nodeDraftCoords by remember { mutableStateOf<Triple<Double, Double, String>?>(null) }

    val activeJourney = remember(journeys, activeRouteJourneyId) {
        activeRouteJourneyId?.let { id -> journeys.firstOrNull { it.id == id } }
    }

    val pulseTransition = rememberInfiniteTransition(label = "gps_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
        label = "gps_pulse_alpha"
    )

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        hasLocationPermission = granted
        if (!granted) {
            onShowMessage(s.locationDeniedMsg)
        }
    }

    // Request foreground location permission once on entering Map if not granted
    LaunchedEffect(Unit) {
        if (!hasLocationPermission) {
            permissionLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
        }
    }

    // Stream high-accuracy real-time GPS updates
    LaunchedEffect(hasLocationPermission) {
        if (hasLocationPermission) {
            LocationHelper.observeLocationUpdates(context).collect { loc ->
                liveLocation = loc
                val mv = mapViewRef
                if (mv != null && !hasAutoCenteredOnGps && focusLatLon == null && activeRouteJourneyId == null) {
                    hasAutoCenteredOnGps = true
                    mv.controller.animateTo(GeoPoint(loc.latitude, loc.longitude), LocationHelper.DEFAULT_FOCUS_ZOOM, 650L)
                }
            }
        }
    }

    // Debounced Nominatim place search (Bangladesh-biased around live GPS)
    LaunchedEffect(searchQuery) {
        val q = searchQuery.trim()
        if (q.length < 2) {
            searchResults = emptyList()
            isSearching = false
            return@LaunchedEffect
        }
        isSearching = true
        delay(380L)
        val biasLat = liveLocation?.latitude
        val biasLon = liveLocation?.longitude
        MapSearchService.searchPlaces(q, biasLat = biasLat, biasLon = biasLon, preferBangladesh = true)
            .onSuccess { searchResults = it }
            .onFailure {
                searchResults = emptyList()
            }
        isSearching = false
    }

    // Real OSRM road route for active Journal Tree (replaces straight dashed line)
    LaunchedEffect(activeJourney?.id, activeJourney?.nodes?.size) {
        val j = activeJourney
        if (j == null) {
            activeJourneyRoute = null
            return@LaunchedEffect
        }
        val waypoints = j.nodes.mapNotNull { n ->
            if (n.latitude != null && n.longitude != null) n.latitude to n.longitude else null
        }
        if (waypoints.size >= 2) {
            activeJourneyRoute = MapSearchService.fetchRoute(waypoints)
        } else {
            activeJourneyRoute = null
        }
    }

    fun togglePoiCategory(cat: PoiCategory) {
        if (activePoiCategory == cat) {
            activePoiCategory = null
            poiResults = emptyList()
            selectedPoi = null
            return
        }
        activePoiCategory = cat
        selectedPoi = null
        isLoadingPois = true
        val centerLat = liveLocation?.latitude ?: mapViewRef?.mapCenter?.latitude ?: LocationHelper.BD_CENTER_LAT
        val centerLon = liveLocation?.longitude ?: mapViewRef?.mapCenter?.longitude ?: LocationHelper.BD_CENTER_LON
        scope.launch {
            PoiSearchService.fetchNearbyPois(centerLat, centerLon, cat, radiusMeters = 3500)
                .onSuccess { list ->
                    poiResults = list
                    if (list.isEmpty()) {
                        onShowMessage(s.noNearbyPoisFound)
                    }
                }
                .onFailure {
                    poiResults = emptyList()
                    onShowMessage(s.poiOfflineError)
                }
            isLoadingPois = false
        }
    }

    fun triggerAnimatedPinDrop(lat: Double, lon: Double) {
        scope.launch {
            showPinDropAnim = true
            dropOffsetY.snapTo(-110f)
            rippleProgress.snapTo(0f)
            launch {
                dropOffsetY.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
                )
            }
            rippleProgress.animateTo(targetValue = 1f, animationSpec = tween(550))
            showPinDropAnim = false
        }
        draftPinCoords = Triple(lat, lon, "")
        scope.launch {
            val place = LocationHelper.reverseGeocodeSafe(context, lat, lon)
            draftPinCoords = Triple(lat, lon, place)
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
            mv.controller.animateTo(GeoPoint(loc.latitude, loc.longitude), LocationHelper.DEFAULT_FOCUS_ZOOM, 600L)
        } else {
            scope.launch {
                LocationHelper.getLastKnownLocation(context)
                    .onSuccess {
                        mv.controller.animateTo(GeoPoint(it.latitude, it.longitude), LocationHelper.DEFAULT_FOCUS_ZOOM, 600L)
                    }
                    .onFailure { onShowMessage(s.waitingForGps) }
            }
        }
    }

    fun startJourneyNodeFlow() {
        val mv = mapViewRef
        val lat = liveLocation?.latitude ?: mv?.mapCenter?.latitude ?: LocationHelper.BD_CENTER_LAT
        val lon = liveLocation?.longitude ?: mv?.mapCenter?.longitude ?: LocationHelper.BD_CENTER_LON
        nodeDraftCoords = Triple(lat, lon, "")
        scope.launch {
            val place = LocationHelper.reverseGeocodeSafe(context, lat, lon)
            nodeDraftCoords = Triple(lat, lon, place)
        }
        if (journeys.isEmpty()) {
            showCreateJourneyDialog = true
        } else if (activeJourney != null) {
            nodeDraftTargetJourney = activeJourney
        } else {
            showPickJourneyForNode = true
        }
    }

    fun requestRouteTo(destLat: Double, destLon: Double) {
        val originLat = liveLocation?.latitude ?: run {
            onShowMessage(s.waitingForGps)
            return
        }
        val originLon = liveLocation?.longitude ?: return
        scope.launch {
            isFetchingRoute = true
            val route = MapSearchService.fetchRoute(listOf(originLat to originLon, destLat to destLon))
            activeNavRoute = route
            if (route.isFallback) {
                onShowMessage(s.routeOfflineFallback)
            }
            mapViewRef?.let { mv ->
                val pts = route.points.map { GeoPoint(it.first, it.second) }
                if (pts.size >= 2) {
                    val bb = BoundingBox.fromGeoPoints(pts)
                    mv.zoomToBoundingBox(bb.increaseByScale(1.28f), true, 90)
                }
            }
            isFetchingRoute = false
        }
    }

    // Refresh overlays cleanly whenever pins, entries, GPS dot, search spot, POIs, or routes change
    LaunchedEffect(
        mapPins,
        entriesWithLocation,
        activeJourney,
        activeJourneyRoute,
        activeNavRoute,
        selectedSearchPlace,
        poiResults,
        liveLocation,
        mapViewRef,
        pulseAlpha
    ) {
        val mv = mapViewRef ?: return@LaunchedEffect
        // Preserve index 0 (MapEventsOverlay)
        val eventsOverlay = mv.overlays.firstOrNull { it is MapEventsOverlay }
        mv.overlays.clear()
        if (eventsOverlay != null) mv.overlays.add(eventsOverlay)

        // 1. Live GPS accuracy circle + pulsing dot
        liveLocation?.let { loc ->
            val center = GeoPoint(loc.latitude, loc.longitude)
            val accMeters = loc.accuracy.toDouble().coerceIn(8.0, 250.0)
            val accuracyCircle = Polygon(mv).apply {
                points = Polygon.pointsAsCircle(center, accMeters)
                fillPaint.color = AndroidColor.argb((28 + (pulseAlpha * 24)).toInt(), 38, 118, 224)
                outlinePaint.color = AndroidColor.argb(120, 38, 118, 224)
                outlinePaint.strokeWidth = 2f
            }
            mv.overlays.add(accuracyCircle)

            val dotMarker = Marker(mv).apply {
                position = center
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                icon = createLiveGpsDotDrawable(pulseAlpha)
                setInfoWindow(null)
            }
            mv.overlays.add(dotMarker)
        }

        // 2. Active Journey Road Route Polyline (OSRM real turn-by-turn road geometry)
        activeJourney?.let { journey ->
            val geoNodes = journey.nodes.filter { it.latitude != null && it.longitude != null }
            val roadPts = activeJourneyRoute?.points?.takeIf { it.size >= 2 }
            if (roadPts != null) {
                val poly = Polyline(mv).apply {
                    setPoints(roadPts.map { GeoPoint(it.first, it.second) })
                    outlinePaint.color = AndroidColor.parseColor("#8C6A3F")
                    outlinePaint.strokeWidth = 10f
                    if (activeJourneyRoute?.isFallback == true) {
                        outlinePaint.pathEffect = android.graphics.DashPathEffect(floatArrayOf(20f, 12f), 0f)
                    }
                    outlinePaint.strokeCap = Paint.Cap.ROUND
                    outlinePaint.strokeJoin = Paint.Join.ROUND
                }
                mv.overlays.add(poly)
            } else if (geoNodes.size >= 2) {
                val poly = Polyline(mv).apply {
                    setPoints(geoNodes.map { GeoPoint(it.latitude!!, it.longitude!!) })
                    outlinePaint.color = AndroidColor.parseColor("#8C6A3F")
                    outlinePaint.strokeWidth = 8f
                    outlinePaint.pathEffect = android.graphics.DashPathEffect(floatArrayOf(18f, 12f), 0f)
                    outlinePaint.strokeCap = Paint.Cap.ROUND
                    outlinePaint.strokeJoin = Paint.Join.ROUND
                }
                mv.overlays.add(poly)
            }
            geoNodes.forEachIndexed { idx, node ->
                val marker = Marker(mv).apply {
                    position = GeoPoint(node.latitude!!, node.longitude!!)
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    title = node.title
                    icon = createNumberedStopDrawable(
                        number = idx + 1,
                        bgColor = when (node.role) {
                            JourneyNodeRole.DESTINATION -> AndroidColor.parseColor("#3E6B52")
                            else -> AndroidColor.parseColor("#8C6A3F")
                        }
                    )
                }
                mv.overlays.add(marker)
            }
        }

        // 3. Active "Route Here" navigation polyline (OSRM or straight dashed fallback)
        activeNavRoute?.let { route ->
            if (route.points.size >= 2) {
                val poly = Polyline(mv).apply {
                    setPoints(route.points.map { GeoPoint(it.first, it.second) })
                    outlinePaint.color = if (route.isFallback) AndroidColor.parseColor("#8C6A3F") else AndroidColor.parseColor("#2563EB")
                    outlinePaint.strokeWidth = 10f
                    if (route.isFallback) {
                        outlinePaint.pathEffect = android.graphics.DashPathEffect(floatArrayOf(22f, 14f), 0f)
                    }
                    outlinePaint.strokeCap = Paint.Cap.ROUND
                }
                mv.overlays.add(poly)
            }
        }

        // 4. Saved custom MapPins
        mapPins.forEach { pin ->
            val marker = Marker(mv).apply {
                position = GeoPoint(pin.latitude, pin.longitude)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                title = pin.title
                icon = createPinDrawable(AndroidColor.parseColor("#8C6A3F"))
                setOnMarkerClickListener { _, _ ->
                    selectedEntry = null
                    selectedSearchPlace = null
                    selectedPin = pin
                    activeNavRoute = null
                    mv.controller.animateTo(position, mv.zoomLevelDouble.coerceAtLeast(14.5), 400L)
                    true
                }
            }
            mv.overlays.add(marker)
        }

        // 5. Memory entries with GPS coordinates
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
                    selectedSearchPlace = null
                    selectedEntry = entry
                    activeNavRoute = null
                    mv.controller.animateTo(position, mv.zoomLevelDouble.coerceAtLeast(14.5), 400L)
                    true
                }
            }
            mv.overlays.add(marker)
        }

        // 6. Selected Nominatim search result marker
        selectedSearchPlace?.let { spot ->
            val marker = Marker(mv).apply {
                position = GeoPoint(spot.latitude, spot.longitude)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                title = spot.shortName
                icon = createPinDrawable(AndroidColor.parseColor("#2563EB"))
            }
            mv.overlays.add(marker)
        }

        // 7. Nearby Overpass POI discovery markers
        poiResults.forEach { poi ->
            val marker = Marker(mv).apply {
                position = GeoPoint(poi.latitude, poi.longitude)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                title = poi.name
                icon = createPinDrawable(AndroidColor.parseColor(poi.category.markerHex))
                setOnMarkerClickListener { _, _ ->
                    selectedPin = null
                    selectedEntry = null
                    selectedSearchPlace = null
                    selectedPoi = poi
                    activeNavRoute = null
                    mv.controller.animateTo(position, mv.zoomLevelDouble.coerceAtLeast(15.0), 400L)
                    true
                }
            }
            mv.overlays.add(marker)
        }

        mv.invalidate()
    }

    // Fit map camera cleanly to active Journey route when opened from Journal Tree
    LaunchedEffect(activeJourney?.id, mapViewRef) {
        val mv = mapViewRef ?: return@LaunchedEffect
        val j = activeJourney ?: return@LaunchedEffect
        val pts = j.nodes.mapNotNull {
            if (it.latitude != null && it.longitude != null) GeoPoint(it.latitude, it.longitude) else null
        }
        if (pts.isEmpty()) {
            onShowMessage(s.noRouteCoords)
        } else if (pts.size == 1) {
            mv.controller.animateTo(pts.first(), LocationHelper.DEFAULT_FOCUS_ZOOM, 600L)
        } else {
            val bb = BoundingBox.fromGeoPoints(pts)
            mv.post { mv.zoomToBoundingBox(bb.increaseByScale(1.32f), true, 100) }
        }
    }

    LaunchedEffect(focusLatLon, mapViewRef) {
        val mv = mapViewRef ?: return@LaunchedEffect
        focusLatLon?.let { (lat, lon) ->
            hasAutoCenteredOnGps = true
            mv.controller.animateTo(GeoPoint(lat, lon), LocationHelper.DEFAULT_FOCUS_ZOOM, 550L)
            onClearFocus()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            mapViewRef?.onDetach()
            mapViewRef = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Full-bleed OpenStreetMap covering all of Bangladesh (auto-centers on live GPS immediately when available)
        AndroidView(
            factory = { ctx ->
                MapView(ctx).apply {
                    setTileSource(TileSourceFactory.MAPNIK)
                    setMultiTouchControls(true)
                    val initialFocus = focusLatLon
                    if (initialFocus != null) {
                        controller.setZoom(LocationHelper.DEFAULT_FOCUS_ZOOM)
                        controller.setCenter(GeoPoint(initialFocus.first, initialFocus.second))
                    } else {
                        controller.setZoom(LocationHelper.BD_OVERVIEW_ZOOM)
                        controller.setCenter(GeoPoint(LocationHelper.BD_CENTER_LAT, LocationHelper.BD_CENTER_LON))
                        post {
                            runCatching { zoomToBoundingBox(LocationHelper.BANGLADESH_BOUNDS, false, 36) }
                        }
                    }

                    val eventsOverlay = MapEventsOverlay(object : MapEventsReceiver {
                        override fun singleTapConfirmedHelper(p: GeoPoint): Boolean {
                            selectedPin = null
                            selectedEntry = null
                            selectedPoi = null
                            searchResults = emptyList()
                            return false
                        }

                        override fun longPressHelper(p: GeoPoint): Boolean {
                            triggerAnimatedPinDrop(p.latitude, p.longitude)
                            return true
                        }
                    })
                    overlays.add(0, eventsOverlay)
                    mapViewRef = this
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Spring-bounce pin drop animation + expanding ripple ring at center
        if (showPinDropAnim) {
            val accentColor = palette.accent
            ComposeCanvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val r = 12f + rippleProgress.value * 95f
                drawCircle(
                    color = accentColor.copy(alpha = (1f - rippleProgress.value) * 0.6f),
                    radius = r,
                    center = center,
                    style = Stroke(width = 4f)
                )
                val pinCenter = Offset(center.x, center.y + dropOffsetY.value)
                drawCircle(color = accentColor, radius = 16f, center = pinCenter)
                drawCircle(color = Color.White, radius = 6f, center = pinCenter)
            }
        }

        // Top floating Nominatim Search Bar + Accuracy badge + Active Journey banner
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, palette.hairline, RoundedCornerShape(14.dp))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.Search, contentDescription = null, tint = palette.accent, modifier = Modifier.size(20.dp))
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(s.mapSearchPlaceholder, fontFamily = s.uiFont(InterFontFamily), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent
                        ),
                        modifier = Modifier.weight(1f).testTag("map_search_input")
                    )
                    if (isSearching) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = palette.accent)
                    } else if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = ""; searchResults = emptyList() }) {
                            Icon(Icons.Outlined.Close, contentDescription = s.clear, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // Autocomplete results dropdown
            if (searchResults.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp)
                        .border(1.dp, palette.hairline, RoundedCornerShape(12.dp))
                ) {
                    Column {
                        searchResults.forEachIndexed { idx, res ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedSearchPlace = res
                                        selectedPin = null
                                        selectedEntry = null
                                        searchResults = emptyList()
                                        searchQuery = res.shortName
                                        hasAutoCenteredOnGps = true
                                        mapViewRef?.controller?.animateTo(
                                            GeoPoint(res.latitude, res.longitude),
                                            LocationHelper.DEFAULT_FOCUS_ZOOM,
                                            650L
                                        )
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text(res.shortName, fontFamily = s.uiFont(InterFontFamily), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(res.displayName, fontFamily = s.uiFont(InterFontFamily), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (idx < searchResults.lastIndex) HorizontalDivider(thickness = 0.5.dp, color = palette.hairline)
                        }
                    }
                }
            }

            // Quick one-tap Nearby POI Filter Chips (Overpass API)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PoiCategory.entries.forEach { cat ->
                    val active = activePoiCategory == cat
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (active) palette.accent else MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .border(
                                1.dp,
                                if (active) palette.accent else palette.hairline,
                                RoundedCornerShape(50)
                            )
                            .clickable { togglePoiCategory(cat) }
                            .testTag("poi_chip_${cat.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (active && isLoadingPois) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(11.dp),
                                    strokeWidth = 1.6.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(if (active) Color.White else Color(AndroidColor.parseColor(cat.markerHex)))
                                )
                            }
                            Text(
                                text = cat.label(s.isBangla),
                                fontFamily = s.uiFont(InterFontFamily),
                                fontSize = 11.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Small GPS accuracy badge + Active Journey Route banner (with real OSRM km/ETA)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                liveLocation?.let { loc ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.border(1.dp, palette.hairline, RoundedCornerShape(8.dp))
                    ) {
                        Text(
                            text = "${s.gpsAccuracyPrefix}${loc.accuracy.roundToInt()}m",
                            fontFamily = InterFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (loc.accuracy <= 20f) palette.positive else palette.accent,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }
                }
                activeJourney?.let { journey ->
                    val roadSummary = activeJourneyRoute?.let { MapSearchService.formatRoadSummary(it, s.isBangla) }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = palette.accent,
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Outlined.AltRoute, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                            Text(
                                text = if (roadSummary != null) "${journey.title} • $roadSummary" else journey.title,
                                color = Color.White,
                                fontFamily = s.uiFont(InterFontFamily),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            IconButton(
                                onClick = onClearJourneyRoute,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Outlined.Close, contentDescription = s.clear, tint = Color.White, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }
        }

        // Right-side Floating Action Buttons stack: Start Journey Node, Drop Pin Here, Locate Me
        val sheetVisible = selectedPin != null || selectedEntry != null || selectedSearchPlace != null || selectedPoi != null
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 14.dp, bottom = if (sheetVisible) 248.dp else 94.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.End
        ) {
            Surface(
                shape = CircleShape,
                color = if (isWalkTracking) palette.positive else MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .size(48.dp)
                    .border(1.dp, if (isWalkTracking) palette.positive else palette.hairline, CircleShape)
                    .clickable { onOpenStepTracker() }
                    .testTag("map_step_tracker_fab")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.DirectionsWalk,
                        contentDescription = s.stepTrackerTitle,
                        tint = if (isWalkTracking) Color.White else palette.accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .size(48.dp)
                    .border(1.dp, palette.hairline, CircleShape)
                    .clickable { startJourneyNodeFlow() }
                    .testTag("start_journey_node_fab")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.AltRoute, contentDescription = s.startJourneyNode, tint = palette.accent, modifier = Modifier.size(22.dp))
                }
            }

            Surface(
                shape = CircleShape,
                color = palette.accent,
                modifier = Modifier
                    .size(48.dp)
                    .clickable {
                        val center = mapViewRef?.mapCenter
                        val lat = liveLocation?.latitude ?: center?.latitude ?: LocationHelper.BD_CENTER_LAT
                        val lon = liveLocation?.longitude ?: center?.longitude ?: LocationHelper.BD_CENTER_LON
                        triggerAnimatedPinDrop(lat, lon)
                    }
                    .testTag("drop_pin_here_fab")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.AddLocationAlt, contentDescription = s.dropPinHere, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(22.dp))
                }
            }

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .size(48.dp)
                    .border(1.dp, palette.hairline, CircleShape)
                    .clickable { centerOnUser() }
                    .testTag("locate_me_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.MyLocation, contentDescription = s.locateMe, tint = palette.accent, modifier = Modifier.size(22.dp))
                }
            }
        }

        // One-tap "Pin This Spot" card for selected Nominatim search result
        androidx.compose.animation.AnimatedVisibility(
            visible = selectedSearchPlace != null,
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 14.dp, end = 14.dp, bottom = 78.dp)
        ) {
            selectedSearchPlace?.let { spot ->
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
                                Text(spot.shortName, fontFamily = s.uiFont(LoraFontFamily), fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(spot.displayName, fontFamily = s.uiFont(InterFontFamily), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(onClick = { selectedSearchPlace = null }) {
                                Icon(Icons.Outlined.Close, contentDescription = s.close, modifier = Modifier.size(18.dp))
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { requestRouteTo(spot.latitude, spot.longitude) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Outlined.Directions, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(s.routeHere, fontFamily = s.uiFont(InterFontFamily), fontSize = 12.sp, color = palette.accent)
                            }
                            Button(
                                onClick = {
                                    draftPinCoords = Triple(spot.latitude, spot.longitude, spot.shortName)
                                    selectedSearchPlace = null
                                },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = MaterialTheme.colorScheme.onPrimary),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("pin_search_spot_button")
                            ) {
                                Text(s.pinThisSpot, fontFamily = s.uiFont(InterFontFamily), fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }

        // Bottom Sheet Card for selected saved MapPin
        androidx.compose.animation.AnimatedVisibility(
            visible = selectedPin != null,
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 14.dp, end = 14.dp, bottom = 78.dp)
        ) {
            selectedPin?.let { pin ->
                val rawDist = activeNavRoute?.distanceMeters ?: liveLocation?.let {
                    LocationHelper.distanceMeters(it.latitude, it.longitude, pin.latitude, pin.longitude)
                }
                val distText = rawDist?.let { LocationHelper.formatDistance(it, s.isBangla) }
                val etaText = rawDist?.let { LocationHelper.estimateEtaText(it, activeNavRoute?.durationSeconds, s.isBangla) }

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
                                Text(pin.title, fontFamily = s.uiFont(LoraFontFamily), fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = buildString {
                                        append(pin.placeName)
                                        if (distText != null) append(" • $distText")
                                        if (etaText != null) append(" • $etaText")
                                    },
                                    fontFamily = s.uiFont(InterFontFamily),
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { onDeletePin(pin.id); selectedPin = null; activeNavRoute = null }) {
                                Icon(Icons.Outlined.Delete, contentDescription = s.delete, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
                            }
                            IconButton(onClick = { selectedPin = null; activeNavRoute = null }) {
                                Icon(Icons.Outlined.Close, contentDescription = s.close, modifier = Modifier.size(19.dp))
                            }
                        }
                        if (pin.note.isNotBlank()) {
                            Text(pin.note, fontFamily = s.uiFont(InterFontFamily), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface, maxLines = 2)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { requestRouteTo(pin.latitude, pin.longitude) },
                                enabled = !isFetchingRoute,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("route_here_button")
                            ) {
                                if (isFetchingRoute) {
                                    CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp, color = palette.accent)
                                } else {
                                    Icon(Icons.Outlined.Directions, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
                                }
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(s.routeHere, fontFamily = s.uiFont(InterFontFamily), fontSize = 12.sp, color = palette.accent, maxLines = 1)
                            }
                            Button(
                                onClick = {
                                    val ok = LocationHelper.launchTurnByTurnNavigation(context, pin.latitude, pin.longitude, pin.title)
                                    if (!ok) onShowMessage("No navigation app installed.")
                                },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = MaterialTheme.colorScheme.onPrimary),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("navigate_pin_button")
                            ) {
                                Icon(Icons.Outlined.Navigation, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(s.turnByTurn, fontFamily = s.uiFont(InterFontFamily), fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 1)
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
                .padding(start = 14.dp, end = 14.dp, bottom = 78.dp)
        ) {
            selectedEntry?.let { entry ->
                val lat = entry.latitude ?: return@let
                val lon = entry.longitude ?: return@let
                val rawDist = liveLocation?.let {
                    LocationHelper.distanceMeters(it.latitude, it.longitude, lat, lon)
                }
                val distText = rawDist?.let { LocationHelper.formatDistance(it, s.isBangla) }
                val etaText = rawDist?.let { LocationHelper.estimateEtaText(it, isBangla = s.isBangla) }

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
                                Text(entry.title, fontFamily = s.uiFont(LoraFontFamily), fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                Text(
                                    text = buildString {
                                        append(entry.locationName ?: LocationHelper.formatCoords(lat, lon))
                                        if (distText != null) append(" • $distText")
                                        if (etaText != null) append(" • $etaText")
                                    },
                                    fontFamily = s.uiFont(InterFontFamily),
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { selectedEntry = null }) {
                                Icon(Icons.Outlined.Close, contentDescription = s.close)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { requestRouteTo(lat, lon) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Text(s.routeHere, fontFamily = s.uiFont(InterFontFamily), fontSize = 12.sp, color = palette.accent)
                            }
                            Button(
                                onClick = { onOpenMemory(entry.notebookId, entry.id) },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = palette.subtleSurface, contentColor = MaterialTheme.colorScheme.onSurface),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Text(s.openEntry, fontFamily = s.uiFont(InterFontFamily), fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }

        // Bottom Sheet Card for selected Nearby Overpass POI
        androidx.compose.animation.AnimatedVisibility(
            visible = selectedPoi != null,
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 14.dp, end = 14.dp, bottom = 78.dp)
        ) {
            selectedPoi?.let { poi ->
                val rawDist = activeNavRoute?.distanceMeters ?: liveLocation?.let {
                    LocationHelper.distanceMeters(it.latitude, it.longitude, poi.latitude, poi.longitude)
                }
                val distText = rawDist?.let { LocationHelper.formatDistance(it, s.isBangla) }
                val etaText = rawDist?.let { LocationHelper.estimateEtaText(it, activeNavRoute?.durationSeconds, s.isBangla) }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, palette.hairline, RoundedCornerShape(14.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(Color(AndroidColor.parseColor(poi.category.markerHex)))
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(poi.name, fontFamily = s.uiFont(LoraFontFamily), fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = buildString {
                                        append(poi.category.label(s.isBangla))
                                        if (poi.subtitle.isNotBlank()) append(" • ${poi.subtitle}")
                                        if (distText != null) append(" • $distText")
                                        if (etaText != null) append(" • $etaText")
                                    },
                                    fontFamily = s.uiFont(InterFontFamily),
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { selectedPoi = null; activeNavRoute = null }) {
                                Icon(Icons.Outlined.Close, contentDescription = s.close, modifier = Modifier.size(18.dp))
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { requestRouteTo(poi.latitude, poi.longitude) },
                                enabled = !isFetchingRoute,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Outlined.Directions, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(s.routeHere, fontFamily = s.uiFont(InterFontFamily), fontSize = 12.sp, color = palette.accent, maxLines = 1)
                            }
                            Button(
                                onClick = {
                                    val ok = LocationHelper.launchTurnByTurnNavigation(context, poi.latitude, poi.longitude, poi.name)
                                    if (!ok) onShowMessage("No navigation app installed.")
                                },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = MaterialTheme.colorScheme.onPrimary),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Outlined.Navigation, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(s.turnByTurn, fontFamily = s.uiFont(InterFontFamily), fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 1)
                            }
                        }
                        TextButton(
                            onClick = {
                                draftPinCoords = Triple(poi.latitude, poi.longitude, poi.name)
                                selectedPoi = null
                            },
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Text(s.pinThisSpot, fontFamily = s.uiFont(InterFontFamily), color = palette.accent, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }

    // Save dropped pin dialog (with optional link to Notebook OR Journal Tree + photo/video)
    draftPinCoords?.let { (lat, lon, initialPlace) ->
        var pinTitle by remember(lat, lon) { mutableStateOf("") }
        var pinNote by remember(lat, lon) { mutableStateOf("") }
        var placeName by remember(initialPlace) { mutableStateOf(initialPlace) }
        var selectedNbId by remember { mutableStateOf<String?>(null) }
        var selectedJourneyId by remember { mutableStateOf<String?>(null) }
        var attachedPhoto by remember { mutableStateOf<String?>(null) }
        var attachedVideo by remember { mutableStateOf<String?>(null) }

        val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                scope.launch { onCopyMedia(uri, false).onSuccess { attachedPhoto = it } }
            }
        }
        val pickVideo = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                scope.launch { onCopyMedia(uri, true).onSuccess { attachedVideo = it } }
            }
        }

        AlertDialog(
            onDismissRequest = { draftPinCoords = null },
            title = { Text(s.savePinTitle, fontFamily = s.uiFont(LoraFontFamily)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(LocationHelper.formatCoords(lat, lon), fontFamily = InterFontFamily, fontSize = 11.sp, color = palette.accent)
                    OutlinedTextField(
                        value = pinTitle,
                        onValueChange = { pinTitle = it },
                        label = { Text(s.pinTitleLabel, fontFamily = s.uiFont(InterFontFamily)) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = palette.accent, unfocusedBorderColor = palette.hairline),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = placeName,
                        onValueChange = { placeName = it },
                        label = { Text(s.placeNameLabel, fontFamily = s.uiFont(InterFontFamily)) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = palette.accent, unfocusedBorderColor = palette.hairline),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = pinNote,
                        onValueChange = { pinNote = it },
                        label = { Text(s.noteOptionalLabel, fontFamily = s.uiFont(InterFontFamily)) },
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = palette.accent, unfocusedBorderColor = palette.hairline),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f).height(44.dp)
                        ) {
                            Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp), tint = palette.accent)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (attachedPhoto != null) "${s.photosLabel} ✓" else s.photosLabel, fontSize = 11.sp, color = palette.accent)
                        }
                        OutlinedButton(
                            onClick = { pickVideo.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f).height(44.dp)
                        ) {
                            Icon(Icons.Outlined.VideoCall, contentDescription = null, modifier = Modifier.size(16.dp), tint = palette.accent)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (attachedVideo != null) "${s.videosLabel} ✓" else s.videosLabel, fontSize = 11.sp, color = palette.accent)
                        }
                    }
                    if (journeys.isNotEmpty()) {
                        Text(s.linkToJourney, fontFamily = s.uiFont(InterFontFamily), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            journeys.forEach { j ->
                                val active = selectedJourneyId == j.id
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (active) palette.accentSoft else MaterialTheme.colorScheme.surfaceVariant)
                                        .border(1.dp, if (active) palette.accent else palette.hairline, RoundedCornerShape(8.dp))
                                        .clickable { selectedJourneyId = if (active) null else j.id }
                                        .padding(horizontal = 9.dp, vertical = 6.dp)
                                ) {
                                    Text(j.title, fontSize = 11.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                    if (notebooks.isNotEmpty()) {
                        Text(s.linkToNotebook, fontFamily = s.uiFont(InterFontFamily), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            notebooks.take(4).forEach { nb ->
                                val active = selectedNbId == nb.id
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (active) palette.accentSoft else MaterialTheme.colorScheme.surfaceVariant)
                                        .border(1.dp, if (active) palette.accent else palette.hairline, RoundedCornerShape(8.dp))
                                        .clickable { selectedNbId = if (active) null else nb.id }
                                        .padding(horizontal = 9.dp, vertical = 6.dp)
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
                    selectedJourneyId?.let { jId ->
                        onSaveJourneyNode(
                            JourneyNode(
                                id = "",
                                journeyId = jId,
                                role = JourneyNodeRole.STOP,
                                title = pinTitle.ifBlank { placeName.ifBlank { s.roleStop } },
                                placeName = placeName,
                                latitude = lat,
                                longitude = lon,
                                arrivedAt = System.currentTimeMillis(),
                                notes = pinNote,
                                photoPaths = listOfNotNull(attachedPhoto),
                                videoPaths = listOfNotNull(attachedVideo),
                                sortOrder = -1
                            )
                        )
                    }
                    draftPinCoords = null
                }) { Text(s.savePin, fontFamily = s.uiFont(InterFontFamily), color = palette.accent, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { draftPinCoords = null }) { Text(s.cancel, fontFamily = s.uiFont(InterFontFamily)) }
            }
        )
    }

    // Pick Journey dialog when tapping "Start Journey Node"
    if (showPickJourneyForNode) {
        AlertDialog(
            onDismissRequest = { showPickJourneyForNode = false },
            title = { Text(s.journalTreeTab, fontFamily = s.uiFont(LoraFontFamily)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    journeys.forEach { j ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = palette.subtleSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showPickJourneyForNode = false
                                    nodeDraftTargetJourney = j
                                }
                        ) {
                            Text(
                                text = j.title,
                                fontFamily = s.uiFont(InterFontFamily),
                                fontSize = 14.sp,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                    TextButton(onClick = {
                        showPickJourneyForNode = false
                        showCreateJourneyDialog = true
                    }) {
                        Text("+ ${s.newJourney}", color = palette.accent, fontFamily = s.uiFont(InterFontFamily))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPickJourneyForNode = false }) { Text(s.cancel) }
            }
        )
    }

    if (showCreateJourneyDialog) {
        CreateEditJourneyDialog(
            onDismiss = { showCreateJourneyDialog = false },
            onSave = { title, subtitle, startLabel, destLabel, coverHex ->
                showCreateJourneyDialog = false
                onSaveJourney(title, subtitle, startLabel, destLabel, coverHex) { created ->
                    nodeDraftTargetJourney = created
                }
            }
        )
    }

    nodeDraftTargetJourney?.let { journey ->
        val coords = nodeDraftCoords
        JourneyNodeEditorDialog(
            journeyId = journey.id,
            existingNode = null,
            defaultRole = if (journey.nodes.isEmpty()) JourneyNodeRole.START else JourneyNodeRole.STOP,
            defaultSortOrder = journey.nodes.size,
            initialPlaceName = coords?.third.orEmpty(),
            initialLat = coords?.first,
            initialLon = coords?.second,
            audioRecorder = audioRecorder,
            onCopyMedia = onCopyMedia,
            onShowMessage = onShowMessage,
            onDismiss = { nodeDraftTargetJourney = null },
            onSave = { node ->
                onSaveJourneyNode(node)
                nodeDraftTargetJourney = null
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

private fun createLiveGpsDotDrawable(pulseAlpha: Float): GradientDrawable {
    return GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(AndroidColor.rgb(37, 99, 235))
        setStroke(7, AndroidColor.argb((180 + (pulseAlpha * 70)).toInt().coerceAtMost(255), 255, 255, 255))
        setSize(38, 38)
    }
}

private fun createNumberedStopDrawable(number: Int, bgColor: Int): BitmapDrawable {
    val size = 64
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 5f
    }
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        textSize = 28f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    val cx = size / 2f
    val cy = size / 2f
    canvas.drawCircle(cx, cy, 24f, fillPaint)
    canvas.drawCircle(cx, cy, 24f, strokePaint)
    val textY = cy - (textPaint.descent() + textPaint.ascent()) / 2f
    canvas.drawText(number.toString(), cx, textY, textPaint)
    return BitmapDrawable(null, bmp)
}
