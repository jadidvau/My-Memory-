package com.example.ui.screens.walk

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.AddLocationAlt
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.GpsFixed
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.data.model.WalkSession
import com.example.data.model.WalkStopKind
import com.example.data.service.FieldWalkTrackingService
import com.example.data.service.LocationHelper
import com.example.data.service.WalkTrackingState
import com.example.ui.components.DateFormatters
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalJournalPalette
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.fontForText
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import org.osmdroid.views.overlay.Polyline
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun StepTrackerScreen(
    trackingState: WalkTrackingState,
    walkHistory: List<WalkSession>,
    onBack: () -> Unit,
    onOpenWalkSummary: (String) -> Unit,
    onDeleteWalk: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val palette = LocalJournalPalette.current
    val s = LocalAppStrings.current
    val haptics = LocalHapticFeedback.current
    val numFmt = remember { NumberFormat.getIntegerInstance(Locale.getDefault()) }

    fun checkPermissionsGranted(): Boolean {
        val locOk = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val actOk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED
        } else true
        val notifOk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else true
        return locOk && actOk && notifOk
    }

    var allPermsGranted by remember { mutableStateOf(checkPermissionsGranted()) }
    var deniedBannerShown by remember { mutableStateOf(false) }
    var showManualPinDialog by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var deletingWalk by remember { mutableStateOf<WalkSession?>(null) }
    var miniMapRef by remember { mutableStateOf<MapView?>(null) }

    val requiredPermissions = remember {
        buildList {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(Manifest.permission.ACTIVITY_RECOGNITION)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
    }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        allPermsGranted = checkPermissionsGranted()
        val anyCriticalDenied = grants.values.any { !it }
        if (anyCriticalDenied) {
            deniedBannerShown = true
            onShowMessage(s.walkPermissionDeniedNotice)
        }
    }

    val sensorLabel = when (trackingState.sensorSource) {
        "STEP_COUNTER" -> s.walkSensorStepCounter
        "STEP_DETECTOR" -> s.walkSensorStepDetector
        "ACCELEROMETER" -> s.walkSensorAccelerometer
        else -> s.walkSensorGpsOnly
    }

    val pulseTransition = rememberInfiniteTransition(label = "walk_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
        label = "walk_pulse_alpha"
    )

    // Update mini live osmdroid map with route line, pulsing GPS dot & stops
    LaunchedEffect(miniMapRef, trackingState.routePoints, trackingState.currentLocation, trackingState.stops, pulseAlpha) {
        val mv = miniMapRef ?: return@LaunchedEffect
        mv.overlays.clear()

        if (trackingState.routePoints.size >= 2) {
            val casing = Polyline(mv).apply {
                setPoints(trackingState.routePoints.map { GeoPoint(it.latitude, it.longitude) })
                outlinePaint.color = AndroidColor.WHITE
                outlinePaint.strokeWidth = 14f
                outlinePaint.strokeCap = Paint.Cap.ROUND
                outlinePaint.strokeJoin = Paint.Join.ROUND
            }
            val line = Polyline(mv).apply {
                setPoints(trackingState.routePoints.map { GeoPoint(it.latitude, it.longitude) })
                outlinePaint.color = AndroidColor.parseColor("#8C6A3F")
                outlinePaint.strokeWidth = 9f
                outlinePaint.strokeCap = Paint.Cap.ROUND
                outlinePaint.strokeJoin = Paint.Join.ROUND
            }
            mv.overlays.add(casing)
            mv.overlays.add(line)
        }

        // Start pin
        trackingState.routePoints.firstOrNull()?.let { start ->
            val m = Marker(mv).apply {
                position = GeoPoint(start.latitude, start.longitude)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                title = s.walkStartPinLabel
                icon = createWalkMarkerDrawable(AndroidColor.parseColor("#2E6F4E"), "S")
            }
            mv.overlays.add(m)
        }

        // Auto & manual stops
        var stopCounter = 1
        trackingState.stops.forEach { stop ->
            val color = if (stop.kind == WalkStopKind.MANUAL) AndroidColor.parseColor("#2563EB") else AndroidColor.parseColor("#8C6A3F")
            val lbl = if (stop.kind == WalkStopKind.MANUAL) "★" else "${stopCounter++}"
            val m = Marker(mv).apply {
                position = GeoPoint(stop.latitude, stop.longitude)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                title = stop.placeName
                icon = createWalkMarkerDrawable(color, lbl)
            }
            mv.overlays.add(m)
        }

        // Live pulsing GPS dot
        val activePt = trackingState.currentLocation ?: trackingState.routePoints.lastOrNull()
        activePt?.let { pt ->
            val geo = GeoPoint(pt.latitude, pt.longitude)
            val accRadius = (pt.accuracy.coerceIn(10f, 35f)).toDouble()
            val halo = Polygon(mv).apply {
                points = Polygon.pointsAsCircle(geo, accRadius)
                fillPaint.color = AndroidColor.argb((pulseAlpha * 70).roundToInt(), 37, 99, 235)
                outlinePaint.color = AndroidColor.argb(120, 37, 99, 235)
                outlinePaint.strokeWidth = 2f
            }
            val dot = Marker(mv).apply {
                position = geo
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                icon = createWalkMarkerDrawable(AndroidColor.parseColor("#2563EB"), "")
            }
            mv.overlays.add(halo)
            mv.overlays.add(dot)
            mv.controller.animateTo(geo, mv.zoomLevelDouble.coerceAtLeast(16.5), 400L)
        }
        mv.invalidate()
    }

    DisposableEffect(Unit) {
        onDispose {
            miniMapRef?.onDetach()
            miniMapRef = null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Editorial header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("step_tracker_back_button")) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = s.back)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = s.stepTrackerTitle,
                        fontFamily = s.uiFont(LoraFontFamily),
                        fontSize = 21.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (trackingState.isTracking) {
                        val badgeColor = if (trackingState.isPaused) palette.accent else palette.positive
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = badgeColor.copy(alpha = 0.16f),
                            modifier = Modifier.border(1.dp, badgeColor.copy(alpha = 0.4f), RoundedCornerShape(50))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(badgeColor.copy(alpha = if (trackingState.isPaused) 1f else pulseAlpha))
                                )
                                Text(
                                    text = if (trackingState.isPaused) s.walkPausedBadge else s.walkLiveBadge,
                                    fontFamily = s.uiFont(InterFontFamily),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = badgeColor
                                )
                            }
                        }
                    }
                }
                Text(
                    text = s.stepTrackerSubtitle,
                    fontFamily = s.uiFont(InterFontFamily),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = palette.subtleSurface,
                modifier = Modifier
                    .padding(end = 10.dp)
                    .border(1.dp, palette.hairline, RoundedCornerShape(8.dp))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Outlined.Sensors, contentDescription = null, tint = palette.accent, modifier = Modifier.size(13.dp))
                    Text(
                        text = sensorLabel,
                        fontFamily = s.uiFont(InterFontFamily),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = palette.hairline)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Permission Request Card
            item {
                AnimatedVisibility(visible = !allPermsGranted) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.accentSoft,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, palette.accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Outlined.Security, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                                Text(
                                    text = s.walkPermissionTitle,
                                    fontFamily = s.uiFont(InterFontFamily),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = if (deniedBannerShown) s.walkPermissionDeniedNotice else s.walkPermissionBody,
                                fontFamily = s.uiFont(InterFontFamily),
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = { permLauncher.launch(requiredPermissions) },
                                colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("walk_grant_permissions_button")
                            ) {
                                Text(s.walkGrantPermissions, fontFamily = s.uiFont(InterFontFamily), fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            // Hero Animated Circular Step Ring Card
            item {
                val goalSteps = 6000f
                val targetProgress = (trackingState.steps / goalSteps).coerceIn(0f, 1f)
                val animatedProgress by animateFloatAsState(
                    targetValue = targetProgress,
                    animationSpec = tween(550, easing = FastOutSlowInEasing),
                    label = "step_ring_sweep"
                )
                val ringAccent = if (trackingState.isTracking && !trackingState.isPaused) palette.accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                val trackColor = palette.subtleSurface

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, palette.hairline, RoundedCornerShape(20.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(204.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            ComposeCanvas(modifier = Modifier.fillMaxSize()) {
                                val stroke = 14.dp.toPx()
                                val inset = stroke / 2f + 4.dp.toPx()
                                val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
                                val topLeft = Offset(inset, inset)
                                drawArc(
                                    color = trackColor,
                                    startAngle = 135f,
                                    sweepAngle = 270f,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                                )
                                drawArc(
                                    color = ringAccent,
                                    startAngle = 135f,
                                    sweepAngle = 270f * animatedProgress.coerceAtLeast(if (trackingState.isTracking) 0.03f else 0f),
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                                )
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.DirectionsWalk,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(24.dp)
                                )
                                Text(
                                    text = numFmt.format(trackingState.steps),
                                    fontFamily = LoraFontFamily,
                                    fontSize = 38.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = s.walkStepsLabel.uppercase(Locale.getDefault()),
                                    fontFamily = s.uiFont(InterFontFamily),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 1.2.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = palette.accentSoft
                                ) {
                                    Text(
                                        text = "${"%.2f".format(Locale.US, trackingState.totalDistanceKm)} km",
                                        fontFamily = InterFontFamily,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.accent,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        // Compact Live Metric Strip
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            WalkMetricTile(
                                icon = Icons.Outlined.Schedule,
                                label = s.walkTimeLabel,
                                value = FieldWalkTrackingService.formatWalkDuration(trackingState.durationSec),
                                modifier = Modifier.weight(1f)
                            )
                            WalkMetricTile(
                                icon = Icons.Outlined.Speed,
                                label = s.walkPaceLabel,
                                value = FieldWalkTrackingService.formatPace(trackingState.paceMinPerKm),
                                modifier = Modifier.weight(1f)
                            )
                            WalkMetricTile(
                                icon = Icons.Outlined.LocalFireDepartment,
                                label = s.walkCaloriesLabel,
                                value = "${trackingState.calories} kcal",
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // Mode / GPS status pill
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.GpsFixed,
                                contentDescription = null,
                                tint = if (trackingState.isIndoorsEstimate) MaterialTheme.colorScheme.onSurfaceVariant else palette.positive,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            val statusText = buildString {
                                append(if (trackingState.isIndoorsEstimate) s.walkIndoorEstimate else s.walkGpsActive)
                                trackingState.gpsAccuracyMeters?.let { acc ->
                                    append(" • ±${acc.roundToInt()}m")
                                }
                                if (trackingState.stops.isNotEmpty()) {
                                    append(" • ${trackingState.stops.size} ${s.walkStopsLabel}")
                                }
                            }
                            Text(
                                text = statusText,
                                fontFamily = s.uiFont(InterFontFamily),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        // Action Buttons
                        if (!trackingState.isTracking) {
                            Button(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    if (!checkPermissionsGranted()) {
                                        permLauncher.launch(requiredPermissions)
                                    }
                                    FieldWalkTrackingService.start(context)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("walk_start_button")
                            ) {
                                Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(s.walkStartBtn, fontFamily = s.uiFont(InterFontFamily), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            }
                        } else {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            if (trackingState.isPaused) FieldWalkTrackingService.resume(context)
                                            else FieldWalkTrackingService.pause(context)
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("walk_pause_resume_button")
                                    ) {
                                        Icon(
                                            imageVector = if (trackingState.isPaused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                                            contentDescription = null,
                                            tint = palette.accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = if (trackingState.isPaused) s.walkResumeBtn else s.walkPauseBtn,
                                            fontFamily = s.uiFont(InterFontFamily),
                                            color = palette.accent,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { showManualPinDialog = true },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("walk_drop_pin_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.AddLocationAlt,
                                            contentDescription = null,
                                            tint = palette.positive,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = s.walkDropPinBtn,
                                            fontFamily = s.uiFont(InterFontFamily),
                                            color = palette.positive,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(
                                        onClick = { showDiscardDialog = true },
                                        modifier = Modifier.testTag("walk_discard_button")
                                    ) {
                                        Text(
                                            text = s.walkDiscardBtn,
                                            fontFamily = s.uiFont(InterFontFamily),
                                            color = MaterialTheme.colorScheme.error,
                                            fontSize = 12.sp
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            FieldWalkTrackingService.finish(context)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = palette.positive),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("walk_finish_button")
                                    ) {
                                        Icon(Icons.Outlined.Flag, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = s.walkFinishBtn,
                                            fontFamily = s.uiFont(InterFontFamily),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Mini Live osmdroid Map Card
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(230.dp)
                        .border(1.dp, palette.hairline, RoundedCornerShape(18.dp))
                        .clip(RoundedCornerShape(18.dp))
                ) {
                    AndroidView(
                        factory = { ctx ->
                            MapView(ctx).apply {
                                setTileSource(TileSourceFactory.MAPNIK)
                                setMultiTouchControls(true)
                                val startCenter = trackingState.currentLocation ?: trackingState.routePoints.lastOrNull()
                                if (startCenter != null) {
                                    controller.setZoom(16.5)
                                    controller.setCenter(GeoPoint(startCenter.latitude, startCenter.longitude))
                                } else {
                                    controller.setZoom(LocationHelper.BD_OVERVIEW_ZOOM)
                                    controller.setCenter(GeoPoint(LocationHelper.BD_CENTER_LAT, LocationHelper.BD_CENTER_LON))
                                    post {
                                        runCatching { zoomToBoundingBox(LocationHelper.BANGLADESH_BOUNDS, false, 24) }
                                    }
                                }
                                miniMapRef = this
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Walk History Header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = s.walkHistoryTitle,
                        fontFamily = s.uiFont(LoraFontFamily),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${walkHistory.size}",
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.accent
                    )
                }
            }

            if (walkHistory.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, palette.hairline, RoundedCornerShape(14.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Route,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = s.walkHistoryEmpty,
                                fontFamily = s.uiFont(InterFontFamily),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(walkHistory, key = { it.id }) { session ->
                    WalkHistoryCard(
                        session = session,
                        onClick = { onOpenWalkSummary(session.id) },
                        onDelete = { deletingWalk = session }
                    )
                }
            }
        }
    }

    if (showManualPinDialog) {
        var pinLabel by remember { mutableStateOf("") }
        var pinNote by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showManualPinDialog = false },
            title = { Text(s.walkManualPinTitle, fontFamily = s.uiFont(LoraFontFamily), fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = pinLabel,
                        onValueChange = { pinLabel = it },
                        label = { Text(s.walkManualPinLabelHint, fontFamily = s.uiFont(InterFontFamily), fontSize = 12.sp) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = palette.accent),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = pinNote,
                        onValueChange = { pinNote = it },
                        label = { Text(s.walkManualPinNoteHint, fontFamily = s.uiFont(InterFontFamily), fontSize = 12.sp) },
                        minLines = 2,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = palette.accent),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        FieldWalkTrackingService.addManualPin(context, pinLabel, pinNote)
                        showManualPinDialog = false
                        onShowMessage(if (s.isBangla) "মেমরি পিন যোগ হয়েছে" else "Memory pin dropped")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent)
                ) {
                    Text(s.savePin, fontFamily = s.uiFont(InterFontFamily))
                }
            },
            dismissButton = {
                TextButton(onClick = { showManualPinDialog = false }) {
                    Text(s.cancel, fontFamily = s.uiFont(InterFontFamily))
                }
            }
        )
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text(s.walkDiscardTitle, fontFamily = s.uiFont(LoraFontFamily)) },
            text = { Text(s.walkDiscardBody, fontFamily = s.uiFont(InterFontFamily)) },
            confirmButton = {
                TextButton(onClick = {
                    FieldWalkTrackingService.discard(context)
                    showDiscardDialog = false
                }) {
                    Text(s.walkDiscardBtn, color = MaterialTheme.colorScheme.error, fontFamily = s.uiFont(InterFontFamily))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text(s.cancel, fontFamily = s.uiFont(InterFontFamily))
                }
            }
        )
    }

    deletingWalk?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingWalk = null },
            title = { Text(s.walkDeleteTitle, fontFamily = s.uiFont(LoraFontFamily)) },
            text = { Text(s.walkDeleteBody, fontFamily = s.uiFont(InterFontFamily)) },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteWalk(target.id)
                    deletingWalk = null
                }) {
                    Text(s.delete, color = MaterialTheme.colorScheme.error, fontFamily = s.uiFont(InterFontFamily))
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingWalk = null }) {
                    Text(s.cancel, fontFamily = s.uiFont(InterFontFamily))
                }
            }
        )
    }
}

@Composable
private fun WalkMetricTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalJournalPalette.current
    val s = LocalAppStrings.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = palette.subtleSurface,
        modifier = modifier.border(1.dp, palette.hairline, RoundedCornerShape(12.dp))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(icon, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
            Text(
                text = value,
                fontFamily = InterFontFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                fontFamily = s.uiFont(InterFontFamily),
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun WalkHistoryCard(
    session: WalkSession,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = LocalJournalPalette.current
    val s = LocalAppStrings.current
    val numFmt = remember { NumberFormat.getIntegerInstance(Locale.getDefault()) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, palette.hairline, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("walk_history_card_${session.id}")
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.accentSoft)
                    .border(1.dp, palette.accent.copy(alpha = 0.3f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.AutoMirrored.Outlined.DirectionsWalk, contentDescription = null, tint = palette.accent, modifier = Modifier.size(22.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = session.title,
                    fontFamily = fontForText(session.title, LoraFontFamily),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${DateFormatters.shortDate(session.startedAt)} • ${DateFormatters.time(session.startedAt)}",
                    fontFamily = InterFontFamily,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${numFmt.format(session.steps)} ${s.walkStepsUnit} • ${"%.2f".format(Locale.US, session.distanceKm)} km • ${FieldWalkTrackingService.formatWalkDuration(session.durationSec)} • ${session.stops.size} ${s.walkStopsLabel}",
                    fontFamily = s.uiFont(InterFontFamily),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = palette.accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = s.delete, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            }
            Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(end = 8.dp).size(18.dp))
        }
    }
}

internal fun createWalkMarkerDrawable(fillColor: Int, label: String): BitmapDrawable {
    val sizePx = if (label.isEmpty()) 44 else 72
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val c = sizePx / 2f
    val r = if (label.isEmpty()) 14f else 28f

    val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.argb(65, 0, 0, 0)
    }
    canvas.drawCircle(c, c + 3f, r + 4f, shadow)

    val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.WHITE }
    canvas.drawCircle(c, c, r + 4f, ring)

    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fillColor }
    canvas.drawCircle(c, c, r, fill)

    if (label.isNotEmpty()) {
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.WHITE
            textSize = if (label.length > 1) 24f else 30f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val baseline = c - ((textPaint.descent() + textPaint.ascent()) / 2f)
        canvas.drawText(label, c, baseline, textPaint)
    }
    return BitmapDrawable(null, bmp)
}
