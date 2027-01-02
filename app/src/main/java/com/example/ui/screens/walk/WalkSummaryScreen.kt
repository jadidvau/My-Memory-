package com.example.ui.screens.walk

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AltRoute
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.model.FieldSession
import com.example.data.model.Journey
import com.example.data.model.Notebook
import com.example.data.model.WalkSession
import com.example.data.model.WalkStopKind
import com.example.data.service.LfeScheduleTemplate
import com.example.data.service.LocationHelper
import com.example.data.service.WalkRecapGenerator
import com.example.ui.components.DateFormatters
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalJournalPalette
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.fontForText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import java.io.File
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalkSummaryScreen(
    session: WalkSession,
    notebooks: List<Notebook>,
    journeys: List<Journey>,
    fieldSessions: List<FieldSession>,
    isGeneratingRecap: Boolean,
    onBack: () -> Unit,
    onRenameWalk: (WalkSession, String) -> Unit,
    onDeleteWalk: (String) -> Unit,
    onRegenerateRecap: (session: WalkSession, baseMapBitmap: Bitmap?) -> Unit,
    onSharePosterPng: (WalkSession) -> Unit,
    onSharePdfReport: (WalkSession) -> Unit,
    onSaveToNotebook: (WalkSession, String) -> Unit,
    onSaveToJourney: (WalkSession, String) -> Unit,
    onSaveToFieldSession: (WalkSession, String) -> Unit
) {
    val palette = LocalJournalPalette.current
    val s = LocalAppStrings.current
    val numFmt = remember { NumberFormat.getIntegerInstance(Locale.getDefault()) }

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Recap Poster (PNG), 1 = Interactive Map
    var mapViewRef by remember { mutableStateOf<MapView?>(null) }
    var posterRevision by remember { mutableIntStateOf(0) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }

    // Auto-generate dark poster + multi-page PDF if missing on disk
    LaunchedEffect(session.id) {
        val posterMissing = session.snapshotPath.isNullOrBlank() ||
            !File(session.snapshotPath).exists() ||
            !session.snapshotPath.contains("walk_recap_")
        val pdfMissing = session.pdfPath.isNullOrBlank() || !File(session.pdfPath).exists()
        if (posterMissing || pdfMissing) {
            onRegenerateRecap(session, null)
            posterRevision += 1
        }
    }

    // Bump image reload revision whenever generation completes
    var wasGenerating by remember { mutableStateOf(false) }
    LaunchedEffect(isGeneratingRecap) {
        if (wasGenerating && !isGeneratingRecap) {
            posterRevision += 1
        }
        wasGenerating = isGeneratingRecap
    }

    // Decode fresh PNG poster off main thread so updates immediately render without stale Coil cache
    val posterBitmap by produceState<Bitmap?>(initialValue = null, session.snapshotPath, posterRevision) {
        val path = session.snapshotPath
        value = if (!path.isNullOrBlank()) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val f = File(path)
                    if (f.exists() && f.length() > 0L) BitmapFactory.decodeFile(f.absolutePath) else null
                }.getOrNull()
            }
        } else null
    }

    // Configure full interactive osmdroid route map with mode-coded polyline & markers
    LaunchedEffect(mapViewRef, selectedTab, session.id, session.routePoints, session.stops) {
        val mv = mapViewRef ?: return@LaunchedEffect
        mv.overlays.clear()

        val pts = session.routePoints
        if (pts.size >= 2) {
            // Subtle dark casing for crisp outdoor visibility
            mv.overlays.add(
                Polyline(mv).apply {
                    setPoints(pts.map { GeoPoint(it.latitude, it.longitude) })
                    outlinePaint.color = AndroidColor.parseColor("#0F172A")
                    outlinePaint.strokeWidth = 14f
                    outlinePaint.strokeCap = Paint.Cap.ROUND
                    outlinePaint.strokeJoin = Paint.Join.ROUND
                }
            )
            // Mode-coded route segments (WALK amber, TRANSIT sky blue, HALT coral)
            var segStart = 0
            while (segStart < pts.size - 1) {
                val segMode = pts[segStart + 1].mode
                var segEnd = segStart + 1
                while (segEnd < pts.size - 1 && pts[segEnd + 1].mode == segMode) {
                    segEnd += 1
                }
                val segColor = when (segMode) {
                    "TRANSIT" -> AndroidColor.parseColor("#38BDF8")
                    "HALT" -> AndroidColor.parseColor("#FB7185")
                    else -> AndroidColor.parseColor("#F5B041")
                }
                mv.overlays.add(
                    Polyline(mv).apply {
                        setPoints(pts.subList(segStart, segEnd + 1).map { GeoPoint(it.latitude, it.longitude) })
                        outlinePaint.color = segColor
                        outlinePaint.strokeWidth = 8.5f
                        outlinePaint.strokeCap = Paint.Cap.ROUND
                        outlinePaint.strokeJoin = Paint.Join.ROUND
                    }
                )
                segStart = segEnd
            }
        }

        // Stop pins (AUTO bronze numbered, MANUAL blue pin, PAUSE coral P)
        var autoIdx = 1
        session.stops.forEach { stop ->
            val (color, lbl) = when (stop.kind) {
                WalkStopKind.MANUAL -> AndroidColor.parseColor("#2563EB") to "★"
                WalkStopKind.PAUSE -> AndroidColor.parseColor("#FB7185") to "P"
                WalkStopKind.AUTO -> AndroidColor.parseColor("#8C6A3F") to "${autoIdx++}"
            }
            val snip = buildString {
                append(DateFormatters.time(stop.arrivedAt))
                if (stop.durationSec >= 5L) {
                    append(" • ")
                    append(WalkRecapGenerator.formatCompactDuration(stop.durationSec, s.isBangla))
                }
                if (stop.note.isNotBlank()) append("\n${stop.note}")
            }
            mv.overlays.add(
                Marker(mv).apply {
                    position = GeoPoint(stop.latitude, stop.longitude)
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    title = stop.placeName
                    snippet = snip
                    icon = createWalkMarkerDrawable(color, lbl)
                }
            )
        }

        // Start Pin (Forest Green)
        pts.firstOrNull()?.let { start ->
            mv.overlays.add(
                Marker(mv).apply {
                    position = GeoPoint(start.latitude, start.longitude)
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    title = "${s.walkStartPinLabel} • ${DateFormatters.time(start.timestamp)}"
                    icon = createWalkMarkerDrawable(AndroidColor.parseColor("#2E6F4E"), "S")
                }
            )
        }

        // Finish Pin (Terracotta)
        if (pts.size >= 2) {
            val end = pts.last()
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
            pts.forEach { add(GeoPoint(it.latitude, it.longitude)) }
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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Segmented Tab Switcher: Recap Poster (PNG) | Interactive Map
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.subtleSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, palette.hairline, RoundedCornerShape(14.dp))
                        .padding(4.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        RecapTabButton(
                            label = s.walkTabPoster,
                            icon = Icons.Outlined.Image,
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("walk_tab_poster")
                        )
                        RecapTabButton(
                            label = s.walkTabMap,
                            icon = Icons.Outlined.Map,
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("walk_tab_map")
                        )
                    }
                }
            }

            // Tab 0: Dark Travel Recap PNG Poster
            if (selectedTab == 0) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(4f / 5f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xFF0B0F14))
                            .border(1.dp, Color(0xFF2B3441), RoundedCornerShape(18.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        val bmp = posterBitmap
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = s.walkTabPoster,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else if (!isGeneratingRecap) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.Image,
                                    contentDescription = null,
                                    tint = Color(0xFF8B96A6),
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = s.walkGeneratingRecap,
                                    fontFamily = s.uiFont(InterFontFamily),
                                    fontSize = 13.sp,
                                    color = Color(0xFFC9D1D9),
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        if (isGeneratingRecap) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0xB80B0F14)),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.padding(24.dp)
                                ) {
                                    CircularProgressIndicator(
                                        color = WalkColorAmber,
                                        strokeWidth = 3.dp,
                                        modifier = Modifier.size(34.dp)
                                    )
                                    Text(
                                        text = s.walkGeneratingRecap,
                                        fontFamily = s.uiFont(InterFontFamily),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color(0xFFF4F7FB),
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }

                if (session.routePoints.size >= 2) {
                    item {
                        Text(
                            text = s.walkRecapPosterHint,
                            fontFamily = s.uiFont(InterFontFamily),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
                        )
                    }
                }
            } else {
                // Tab 1: Full Interactive Mode-Colored Route Map
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(330.dp)
                            .border(1.dp, palette.hairline, RoundedCornerShape(18.dp))
                            .clip(RoundedCornerShape(18.dp))
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                MapView(ctx).apply {
                                    setTileSource(TileSourceFactory.MAPNIK)
                                    setMultiTouchControls(true)
                                    val firstPt = session.routePoints.firstOrNull()
                                    if (firstPt != null) {
                                        controller.setZoom(16.0)
                                        controller.setCenter(GeoPoint(firstPt.latitude, firstPt.longitude))
                                    } else {
                                        controller.setZoom(LocationHelper.BD_OVERVIEW_ZOOM)
                                        controller.setCenter(GeoPoint(LocationHelper.BD_CENTER_LAT, LocationHelper.BD_CENTER_LON))
                                    }
                                    mapViewRef = this
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        WalkSummaryLegendDot(WalkColorStart, s.walkStartPinLabel)
                        WalkSummaryLegendDot(WalkColorAutoStop, s.walkAutoStopLabel)
                        WalkSummaryLegendDot(WalkColorManualPin, s.walkManualPinBadge)
                        WalkSummaryLegendDot(WalkColorCoral, s.walkPauseStopBadge)
                        WalkSummaryLegendDot(WalkColorFinish, s.walkFinishPinLabel)
                    }
                }

                if (session.routePoints.isNotEmpty()) {
                    item {
                        OutlinedButton(
                            onClick = {
                                val tileBmp = mapViewRef?.let { captureMapTilesOnly(it) }
                                onRegenerateRecap(session, tileBmp)
                                selectedTab = 0
                            },
                            enabled = !isGeneratingRecap,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("walk_refresh_poster_button")
                        ) {
                            Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = s.walkRefreshPosterBtn,
                                fontFamily = s.uiFont(InterFontFamily),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            // Share PNG Poster & Share PDF Report buttons
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onSharePosterPng(session) },
                        enabled = !isGeneratingRecap,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF161B22),
                            contentColor = Color(0xFFF4F7FB)
                        ),
                        shape = RoundedCornerShape(13.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("walk_share_png_button")
                    ) {
                        Icon(Icons.Outlined.Image, contentDescription = null, tint = WalkColorAmber, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = s.walkSharePngBtn,
                            fontFamily = s.uiFont(InterFontFamily),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = { onSharePdfReport(session) },
                        enabled = !isGeneratingRecap,
                        shape = RoundedCornerShape(13.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("walk_share_pdf_button")
                    ) {
                        Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = s.walkSharePdfBtn,
                            fontFamily = s.uiFont(InterFontFamily),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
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

            // Mode breakdown bar + 2×3 recap stat grid
            item {
                WalkModeBreakdownCard(session = session)
            }

            // One-Tap Add to Journal / LFE Day CTA
            item {
                Button(
                    onClick = { showExportSheet = true },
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

            // Chronological Halt & Timeline Log (Start → Stops → Finish)
            item {
                Text(
                    text = "${s.walkTimelineTitle} (${session.stops.size})",
                    fontFamily = s.uiFont(LoraFontFamily),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            item {
                WalkEndpointTimelineRow(
                    isStart = true,
                    placeName = session.startPlaceName,
                    timestamp = session.startedAt,
                    subtitleExtra = "0 ${s.walkStepsUnit}"
                )
            }
            itemsIndexed(session.stops, key = { _, st -> st.id }) { idx, stop ->
                WalkStopTimelineRow(index = idx + 1, stop = stop)
            }
            item {
                WalkEndpointTimelineRow(
                    isStart = false,
                    placeName = session.endPlaceName,
                    timestamp = session.endedAt,
                    subtitleExtra = "${numFmt.format(session.steps)} ${s.walkStepsUnit} • ${"%.2f".format(Locale.US, session.distanceKm)} km"
                )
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
                        WalkExportOptionRow(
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
                        WalkExportOptionRow(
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
                    WalkExportOptionRow(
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
private fun RecapTabButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalJournalPalette.current
    val s = LocalAppStrings.current
    val bg = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent
    val fg = if (selected) palette.accent else MaterialTheme.colorScheme.onSurfaceVariant

    Row(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
        Text(
            text = label,
            fontFamily = s.uiFont(InterFontFamily),
            fontSize = 12.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
