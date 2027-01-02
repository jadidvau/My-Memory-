package com.example.ui.screens.walk

import android.graphics.Color as AndroidColor
import android.graphics.Paint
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AltRoute
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.model.FieldSession
import com.example.data.model.Journey
import com.example.data.model.Notebook
import com.example.data.model.WalkSession
import com.example.data.model.WalkStop
import com.example.data.model.WalkStopKind
import com.example.data.service.FieldWalkTrackingService
import com.example.data.service.LfeScheduleTemplate
import com.example.data.service.LocationHelper
import com.example.data.service.WalkSnapshotGenerator
import com.example.ui.components.DateFormatters
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalJournalPalette
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.fontForText
import kotlinx.coroutines.launch
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalkSummaryScreen(
    session: WalkSession,
    notebooks: List<Notebook>,
    journeys: List<Journey>,
    fieldSessions: List<FieldSession>,
    onBack: () -> Unit,
    onRenameWalk: (WalkSession, String) -> Unit,
    onDeleteWalk: (String) -> Unit,
    onSnapshotCaptured: (sessionId: String, path: String) -> Unit,
    onSaveToNotebook: (WalkSession, String) -> Unit,
    onSaveToJourney: (WalkSession, String) -> Unit,
    onSaveToFieldSession: (WalkSession, String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val palette = LocalJournalPalette.current
    val s = LocalAppStrings.current
    val numFmt = remember { NumberFormat.getIntegerInstance(Locale.getDefault()) }

    var mapViewRef by remember { mutableStateOf<MapView?>(null) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }

    // Configure full interactive osmdroid route map & auto-fit boundingBox
    LaunchedEffect(mapViewRef, session.id, session.routePoints, session.stops) {
        val mv = mapViewRef ?: return@LaunchedEffect
        mv.overlays.clear()

        if (session.routePoints.size >= 2) {
            val casing = Polyline(mv).apply {
                setPoints(session.routePoints.map { GeoPoint(it.latitude, it.longitude) })
                outlinePaint.color = AndroidColor.WHITE
                outlinePaint.strokeWidth = 15f
                outlinePaint.strokeCap = Paint.Cap.ROUND
                outlinePaint.strokeJoin = Paint.Join.ROUND
            }
            val line = Polyline(mv).apply {
                setPoints(session.routePoints.map { GeoPoint(it.latitude, it.longitude) })
                outlinePaint.color = AndroidColor.parseColor("#8C6A3F")
                outlinePaint.strokeWidth = 9f
                outlinePaint.strokeCap = Paint.Cap.ROUND
                outlinePaint.strokeJoin = Paint.Join.ROUND
            }
            mv.overlays.add(casing)
            mv.overlays.add(line)
        }

        // Numbered Bronze Auto-Stop Pins & Blue Manual Memory Pins
        var autoIdx = 1
        session.stops.forEach { stop ->
            val isManual = stop.kind == WalkStopKind.MANUAL
            val color = if (isManual) AndroidColor.parseColor("#2563EB") else AndroidColor.parseColor("#8C6A3F")
            val lbl = if (isManual) "★" else "${autoIdx++}"
            val stayMin = (stop.durationSec / 60L).coerceAtLeast(1L)
            val snip = buildString {
                append(DateFormatters.time(stop.arrivedAt))
                if (stop.durationSec >= 60L) append(" • $stayMin ${s.walkMinStaySuffix}")
                if (stop.note.isNotBlank()) append("\n${stop.note}")
            }
            val marker = Marker(mv).apply {
                position = GeoPoint(stop.latitude, stop.longitude)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                title = stop.placeName
                snippet = snip
                icon = createWalkMarkerDrawable(color, lbl)
            }
            mv.overlays.add(marker)
        }

        // Start Pin (Forest Green)
        session.routePoints.firstOrNull()?.let { start ->
            mv.overlays.add(
                Marker(mv).apply {
                    position = GeoPoint(start.latitude, start.longitude)
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    title = "${s.walkStartPinLabel} • ${DateFormatters.time(start.timestamp)}"
                    icon = createWalkMarkerDrawable(AndroidColor.parseColor("#2E6F4E"), "S")
                }
            )
        }

        // Finish Pin (Terracotta / Gold)
        if (session.routePoints.size >= 2) {
            val end = session.routePoints.last()
            mv.overlays.add(
                Marker(mv).apply {
                    position = GeoPoint(end.latitude, end.longitude)
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    title = "${s.walkFinishPinLabel} • ${DateFormatters.time(end.timestamp)}"
                    icon = createWalkMarkerDrawable(AndroidColor.parseColor("#B85A3A"), "F")
                }
            )
        }

        val allPts = buildList {
            session.routePoints.forEach { add(GeoPoint(it.latitude, it.longitude)) }
            session.stops.forEach { add(GeoPoint(it.latitude, it.longitude)) }
        }
        if (allPts.size == 1) {
            mv.controller.setZoom(17.0)
            mv.controller.setCenter(allPts.first())
        } else if (allPts.size >= 2) {
            val bb = BoundingBox.fromGeoPoints(allPts)
            mv.post {
                try {
                    mv.zoomToBoundingBox(bb.increaseByScale(1.35f), true, 80)
                } catch (_: Exception) {
                    mv.controller.setCenter(bb.centerWithDateLine)
                }
            }
        }
        mv.invalidate()
    }

    DisposableEffect(Unit) {
        onDispose {
            mapViewRef?.onDetach()
            mapViewRef = null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Editorial Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("walk_summary_back_button")) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = s.back)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = session.title,
                    fontFamily = fontForText(session.title, LoraFontFamily),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${DateFormatters.fullDate(session.startedAt)} • ${DateFormatters.time(session.startedAt)}",
                    fontFamily = InterFontFamily,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = { showRenameDialog = true }, modifier = Modifier.testTag("walk_rename_button")) {
                Icon(Icons.Outlined.Edit, contentDescription = s.edit, tint = palette.accent)
            }
            IconButton(onClick = { showDeleteDialog = true }, modifier = Modifier.testTag("walk_summary_delete_button")) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = s.delete, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        HorizontalDivider(thickness = 1.dp, color = palette.hairline)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Full Interactive Route Map Card
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                        .border(1.dp, palette.hairline, RoundedCornerShape(18.dp))
                        .clip(RoundedCornerShape(18.dp))
                ) {
                    AndroidView(
                        factory = { ctx ->
                            MapView(ctx).apply {
                                setTileSource(TileSourceFactory.MAPNIK)
                                setMultiTouchControls(true)
                                controller.setZoom(16.0)
                                val fallback = session.routePoints.firstOrNull()?.let { GeoPoint(it.latitude, it.longitude) }
                                    ?: GeoPoint(LocationHelper.DHAKA_DEFAULT_LAT, LocationHelper.DHAKA_DEFAULT_LON)
                                controller.setCenter(fallback)
                                mapViewRef = this
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Indoor note if no GPS fixes were recorded
            if (session.routePoints.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = palette.subtleSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, palette.hairline, RoundedCornerShape(10.dp))
                    ) {
                        Text(
                            text = s.walkNoRouteGpsNote,
                            fontFamily = s.uiFont(InterFontFamily),
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            // Marker Legend
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LegendDot(Color(0xFF2E6F4E), s.walkStartPinLabel)
                    LegendDot(Color(0xFF8C6A3F), s.walkAutoStopLabel)
                    LegendDot(Color(0xFF2563EB), s.walkManualPinBadge)
                    LegendDot(Color(0xFFB85A3A), s.walkFinishPinLabel)
                }
            }

            // Summary Stat Strip
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, palette.hairline, RoundedCornerShape(16.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SummaryStatCell(
                                label = s.walkStepsLabel,
                                value = numFmt.format(session.steps),
                                icon = Icons.Outlined.Explore,
                                modifier = Modifier.weight(1f)
                            )
                            SummaryStatCell(
                                label = s.walkDistanceLabel,
                                value = "${"%.2f".format(Locale.US, session.distanceKm)} km",
                                icon = Icons.Outlined.Straighten,
                                modifier = Modifier.weight(1f)
                            )
                            SummaryStatCell(
                                label = s.walkTimeLabel,
                                value = FieldWalkTrackingService.formatWalkDuration(session.durationSec),
                                icon = Icons.Outlined.Schedule,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SummaryStatCell(
                                label = s.walkStopsLabel,
                                value = "${session.stops.size}",
                                icon = Icons.Outlined.Place,
                                modifier = Modifier.weight(1f)
                            )
                            SummaryStatCell(
                                label = s.walkCaloriesLabel,
                                value = "${session.calories} kcal",
                                icon = Icons.Outlined.LocalFireDepartment,
                                modifier = Modifier.weight(1f)
                            )
                            SummaryStatCell(
                                label = s.walkPaceLabel,
                                value = FieldWalkTrackingService.formatPace(session.avgPaceMinPerKm),
                                icon = Icons.Outlined.Flag,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // One-Tap Add to Journal / LFE Day CTA
            item {
                Button(
                    onClick = {
                        // Capture live rendered osmdroid MapView with real tiles & pins before opening export sheet
                        val mv = mapViewRef
                        if (mv != null && session.routePoints.isNotEmpty()) {
                            scope.launch {
                                WalkSnapshotGenerator.captureMapViewSnapshot(context, mv, session)
                                    .onSuccess { path -> onSnapshotCaptured(session.id, path) }
                            }
                        }
                        showExportSheet = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("walk_add_to_journal_button")
                ) {
                    Icon(Icons.Outlined.BookmarkAdd, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = s.walkAddToJournalBtn,
                        fontFamily = s.uiFont(InterFontFamily),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Chronological Stops List
            if (session.stops.isNotEmpty()) {
                item {
                    Text(
                        text = "${s.walkStopsLabel} (${session.stops.size})",
                        fontFamily = s.uiFont(LoraFontFamily),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                itemsIndexed(session.stops, key = { _, st -> st.id }) { idx, stop ->
                    WalkStopRow(index = idx + 1, stop = stop)
                }
            }
        }
    }

    if (showExportSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showExportSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = s.walkExportSheetTitle,
                    fontFamily = s.uiFont(LoraFontFamily),
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold
                )
                HorizontalDivider(color = palette.hairline)

                // Notebooks section
                Text(
                    text = s.walkExportNotebook,
                    fontFamily = s.uiFont(InterFontFamily),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.accent
                )
                if (notebooks.isEmpty()) {
                    Text(s.walkNoNotebooksHint, fontFamily = s.uiFont(InterFontFamily), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    notebooks.take(4).forEach { nb ->
                        ExportOptionRow(
                            icon = Icons.Outlined.AutoStories,
                            title = nb.title,
                            subtitle = nb.subtitle.ifBlank { "${nb.entryCount} ${if (nb.entryCount == 1) s.entrySingular else s.entryPlural}" },
                            onClick = {
                                onSaveToNotebook(session, nb.id)
                                showExportSheet = false
                            }
                        )
                    }
                }

                // Journal Trees section
                Text(
                    text = s.walkExportJourney,
                    fontFamily = s.uiFont(InterFontFamily),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.accent,
                    modifier = Modifier.padding(top = 4.dp)
                )
                if (journeys.isEmpty()) {
                    Text(s.walkNoJourneysHint, fontFamily = s.uiFont(InterFontFamily), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    journeys.take(3).forEach { j ->
                        ExportOptionRow(
                            icon = Icons.Outlined.AltRoute,
                            title = j.title,
                            subtitle = j.subtitle.ifBlank { "${j.nodes.size} ${if (j.nodes.size == 1) s.stopsSingular else s.stopsPlural}" },
                            onClick = {
                                onSaveToJourney(session, j.id)
                                showExportSheet = false
                            }
                        )
                    }
                }

                // Today's LFE 201 session
                Text(
                    text = s.walkExportLfeDay,
                    fontFamily = s.uiFont(InterFontFamily),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.accent,
                    modifier = Modifier.padding(top = 4.dp)
                )
                if (fieldSessions.isEmpty()) {
                    Text(s.walkNoLfeHint, fontFamily = s.uiFont(InterFontFamily), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    val liveStatus = remember(fieldSessions) { LfeScheduleTemplate.computeLiveStatus(fieldSessions) }
                    val targetSession = liveStatus.activeSession
                        ?: fieldSessions.firstOrNull { it.dayNumber == liveStatus.currentDayNumber }
                        ?: fieldSessions.first()
                    ExportOptionRow(
                        icon = Icons.Outlined.Explore,
                        title = "Day ${targetSession.dayNumber} • ${targetSession.title}",
                        subtitle = "${targetSession.dayLabel} • ${targetSession.timeRangeLabel}",
                        onClick = {
                            onSaveToFieldSession(session, targetSession.id)
                            showExportSheet = false
                        }
                    )
                }
            }
        }
    }

    if (showRenameDialog) {
        var newTitle by remember { mutableStateOf(session.title) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text(s.walkRenameTitle, fontFamily = s.uiFont(LoraFontFamily)) },
            text = {
                OutlinedTextField(
                    value = newTitle,
                    onValueChange = { newTitle = it },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = palette.accent),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRenameWalk(session, newTitle)
                        showRenameDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent)
                ) {
                    Text(s.save, fontFamily = s.uiFont(InterFontFamily))
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) {
                    Text(s.cancel, fontFamily = s.uiFont(InterFontFamily))
                }
            }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(s.walkDeleteTitle, fontFamily = s.uiFont(LoraFontFamily)) },
            text = { Text(s.walkDeleteBody, fontFamily = s.uiFont(InterFontFamily)) },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    onDeleteWalk(session.id)
                    onBack()
                }) {
                    Text(s.delete, color = MaterialTheme.colorScheme.error, fontFamily = s.uiFont(InterFontFamily))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(s.cancel, fontFamily = s.uiFont(InterFontFamily))
                }
            }
        )
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    val s = LocalAppStrings.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(color))
        Text(
            text = label,
            fontFamily = s.uiFont(InterFontFamily),
            fontSize = 10.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SummaryStatCell(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier
) {
    val palette = LocalJournalPalette.current
    val s = LocalAppStrings.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(palette.subtleSurface)
            .border(1.dp, palette.hairline, RoundedCornerShape(10.dp))
            .padding(vertical = 9.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(icon, contentDescription = null, tint = palette.accent, modifier = Modifier.size(15.dp))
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

@Composable
private fun WalkStopRow(index: Int, stop: WalkStop) {
    val palette = LocalJournalPalette.current
    val s = LocalAppStrings.current
    val isManual = stop.kind == WalkStopKind.MANUAL
    val badgeColor = if (isManual) Color(0xFF2563EB) else Color(0xFF8C6A3F)

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, palette.hairline, RoundedCornerShape(12.dp))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(badgeColor),
                contentAlignment = Alignment.Center
            ) {
                if (isManual) {
                    Icon(Icons.Outlined.PushPin, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                } else {
                    Text("$index", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stop.placeName,
                    fontFamily = fontForText(stop.placeName, LoraFontFamily),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val stayMin = (stop.durationSec / 60L).coerceAtLeast(1L)
                val sub = buildString {
                    append(if (isManual) s.walkManualPinBadge else s.walkAutoStopLabel)
                    append(" • ")
                    append(DateFormatters.time(stop.arrivedAt))
                    if (stop.durationSec >= 60L) append(" • $stayMin ${s.walkMinStaySuffix}")
                }
                Text(
                    text = sub,
                    fontFamily = s.uiFont(InterFontFamily),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (stop.note.isNotBlank()) {
                    Text(
                        text = stop.note,
                        fontFamily = fontForText(stop.note, InterFontFamily),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun ExportOptionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val palette = LocalJournalPalette.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = palette.subtleSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, palette.hairline, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = null, tint = palette.accent, modifier = Modifier.size(20.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontFamily = fontForText(title, LoraFontFamily), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, fontFamily = InterFontFamily, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
