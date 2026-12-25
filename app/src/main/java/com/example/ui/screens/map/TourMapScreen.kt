package com.example.ui.screens.map

import android.annotation.SuppressLint
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.model.MemoryEntry
import com.example.data.model.moodById
import com.example.ui.components.DateFormatters
import com.example.ui.components.MemoryPhotoImage
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalJournalPalette
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.fontForText
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

private const val ATLAS_MIN_LAT = 20.4
private const val ATLAS_MAX_LAT = 26.6
private const val ATLAS_MIN_LON = 88.0
private const val ATLAS_MAX_LON = 93.0

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun TourMapScreen(
    mappedEntries: List<MemoryEntry>,
    initialFocusEntryId: String?,
    isDarkTheme: Boolean,
    onOpenMemory: (notebookId: String, entryId: String) -> Unit
) {
    val journalPalette = LocalJournalPalette.current
    var selectedEntry by remember(mappedEntries, initialFocusEntryId) {
        mutableStateOf(
            if (initialFocusEntryId != null) mappedEntries.firstOrNull { it.id == initialFocusEntryId }
            else mappedEntries.firstOrNull()
        )
    }
    // Toggle between live OpenStreetMap Leaflet view and guaranteed offline tactile Atlas view
    var useLiveOsm by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    val markersJson = remember(mappedEntries) {
        JSONArray().apply {
            mappedEntries.forEach { e ->
                put(JSONObject().apply {
                    put("id", e.id)
                    put("title", e.title)
                    put("place", e.locationName ?: "")
                    put("date", DateFormatters.shortDate(e.createdAt))
                    put("lat", e.latitude ?: 0.0)
                    put("lon", e.longitude ?: 0.0)
                })
            }
        }.toString()
    }

    LaunchedEffect(markersJson, useLiveOsm, isDarkTheme) {
        if (useLiveOsm) {
            webViewRef?.evaluateJavascript(
                "if (window.updateMemoryPins) { window.updateMemoryPins(${JSONObject.quote(markersJson)}, $isDarkTheme); }",
                null
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (useLiveOsm) {
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView?, url: String?) {
                                view?.evaluateJavascript(
                                    "if (window.updateMemoryPins) { window.updateMemoryPins(${JSONObject.quote(markersJson)}, $isDarkTheme); }",
                                    null
                                )
                            }
                        }
                        addJavascriptInterface(object {
                            @JavascriptInterface
                            fun onPinClicked(entryId: String) {
                                post {
                                    selectedEntry = mappedEntries.firstOrNull { it.id == entryId }
                                }
                            }
                        }, "PerfectMemoryBridge")
                        loadDataWithBaseURL(
                            "https://unpkg.com/",
                            buildLeafletHtml(isDarkTheme),
                            "text/html",
                            "UTF-8",
                            null
                        )
                        webViewRef = this
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
            DisposableEffect(Unit) {
                onDispose {
                    webViewRef?.destroy()
                    webViewRef = null
                }
            }
        } else {
            OfflineTourAtlas(
                entries = mappedEntries,
                selectedEntryId = selectedEntry?.id,
                onSelectEntry = { selectedEntry = it },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Top Floating Header & Map Mode Switch
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = journalPalette.glassBarBg,
                modifier = Modifier.border(1.dp, journalPalette.glassBarBorder, RoundedCornerShape(20.dp))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Explore,
                        contentDescription = null,
                        tint = journalPalette.goldAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "Tour Atlas",
                            fontFamily = LoraFontFamily,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${mappedEntries.size} golden memory pins",
                            fontFamily = InterFontFamily,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = journalPalette.glassBarBg,
                modifier = Modifier
                    .border(1.dp, journalPalette.glassBarBorder, RoundedCornerShape(18.dp))
                    .clickable { useLiveOsm = !useLiveOsm }
                    .testTag("map_mode_toggle")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Public,
                        contentDescription = "Switch map mode",
                        tint = journalPalette.goldAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (useLiveOsm) "Offline Atlas" else "Live OSM",
                        fontFamily = InterFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = journalPalette.goldAccent
                    )
                }
            }
        }

        // Empty State overlay when no locations pinned
        if (mappedEntries.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(32.dp)
                    .border(1.dp, journalPalette.goldAccent.copy(alpha = 0.3f), RoundedCornerShape(22.dp))
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = journalPalette.goldAccent, modifier = Modifier.size(36.dp))
                    Text("No Tour Pins Yet", fontFamily = LoraFontFamily, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Add a location pin inside any memory entry to see it glow on your Tour Map.",
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Bottom Pin Preview Card
        AnimatedVisibility(
            visible = selectedEntry != null,
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 18.dp, end = 18.dp, bottom = 104.dp)
        ) {
            selectedEntry?.let { entry ->
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(14.dp, RoundedCornerShape(22.dp))
                        .border(1.dp, journalPalette.goldAccent.copy(alpha = 0.4f), RoundedCornerShape(22.dp))
                        .testTag("map_preview_card")
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (entry.heroPhotoRef != null) {
                                MemoryPhotoImage(
                                    photoRef = entry.heroPhotoRef!!,
                                    contentDescription = entry.title,
                                    modifier = Modifier
                                        .size(68.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(68.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(journalPalette.goldWash),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(moodById(entry.moodId).emoji, fontSize = 26.sp)
                                }
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = DateFormatters.shortDate(entry.createdAt),
                                    fontFamily = InterFontFamily,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = journalPalette.goldAccent
                                )
                                Text(
                                    text = entry.title,
                                    fontFamily = fontForText(entry.title, LoraFontFamily),
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = journalPalette.goldAccent, modifier = Modifier.size(13.dp))
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = entry.locationName ?: "Pinned Location",
                                        fontFamily = InterFontFamily,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            IconButton(onClick = { selectedEntry = null }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Close preview", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }

                        Button(
                            onClick = { onOpenMemory(entry.notebookId, entry.id) },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = journalPalette.goldAccent,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("open_memory_from_map")
                        ) {
                            Text("Open Journal Page", fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold)
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OfflineTourAtlas(
    entries: List<MemoryEntry>,
    selectedEntryId: String?,
    onSelectEntry: (MemoryEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    val journalPalette = LocalJournalPalette.current
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }

    val oceanBg = if (journalPalette.isDark) Color(0xFF0B1626) else Color(0xFFE7DFD0)
    val landFill = if (journalPalette.isDark) Color(0xFF13253D) else Color(0xFFF6EFE0)
    val gridColor = journalPalette.goldAccent.copy(alpha = if (journalPalette.isDark) 0.10f else 0.15f)
    val routeColor = journalPalette.goldAccent.copy(alpha = 0.45f)

    Box(
        modifier = modifier
            .background(oceanBg)
            .onSizeChanged { canvasSize = it }
            .pointerInput(Unit) {
                detectTransformGestures { _, panChange, zoomChange, _ ->
                    zoom = (zoom * zoomChange).coerceIn(1f, 3.2f)
                    pan = Offset(
                        x = (pan.x + panChange.x).coerceIn(-400f, 400f),
                        y = (pan.y + panChange.y).coerceIn(-500f, 500f)
                    )
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Subtle latitude/longitude graticule lines
            val cols = 8
            val rows = 12
            for (i in 0..cols) {
                val x = size.width * i / cols
                drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
            }
            for (j in 0..rows) {
                val y = size.height * j / rows
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            }

            // Stylized topographic land contour inspired by Bangladesh delta
            val landPath = Path().apply {
                moveTo(size.width * 0.18f, size.height * 0.22f)
                cubicTo(size.width * 0.45f, size.height * 0.15f, size.width * 0.72f, size.height * 0.20f, size.width * 0.85f, size.height * 0.36f)
                cubicTo(size.width * 0.78f, size.height * 0.56f, size.width * 0.92f, size.height * 0.72f, size.width * 0.84f, size.height * 0.86f)
                cubicTo(size.width * 0.65f, size.height * 0.70f, size.width * 0.48f, size.height * 0.78f, size.width * 0.22f, size.height * 0.72f)
                cubicTo(size.width * 0.10f, size.height * 0.54f, size.width * 0.14f, size.height * 0.35f, size.width * 0.18f, size.height * 0.22f)
                close()
            }
            drawPath(landPath, color = landFill)
            drawPath(landPath, color = journalPalette.goldAccent.copy(alpha = 0.22f), style = Stroke(width = 1.6.dp.toPx()))

            // Dotted journey connector arcs between consecutive pins
            val points = entries.mapNotNull { e ->
                val lat = e.latitude ?: return@mapNotNull null
                val lon = e.longitude ?: return@mapNotNull null
                projectToScreen(lat, lon, size.width, size.height, zoom, pan)
            }
            if (points.size >= 2) {
                for (i in 0 until points.size - 1) {
                    drawLine(
                        color = routeColor,
                        start = points[i],
                        end = points[i + 1],
                        strokeWidth = 2.dp.toPx(),
                        pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(12f, 10f))
                    )
                }
            }
        }

        // Interactive golden pins overlay
        if (canvasSize.width > 0 && canvasSize.height > 0) {
            entries.forEach { entry ->
                val lat = entry.latitude ?: return@forEach
                val lon = entry.longitude ?: return@forEach
                val pos = projectToScreen(lat, lon, canvasSize.width.toFloat(), canvasSize.height.toFloat(), zoom, pan)
                val isSelected = entry.id == selectedEntryId

                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = (pos.x - 24.dp.toPx()).roundToInt(),
                                y = (pos.y - 44.dp.toPx()).roundToInt()
                            )
                        }
                        .size(48.dp)
                        .clickable { onSelectEntry(entry) },
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(journalPalette.goldBright.copy(alpha = 0.26f))
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(if (isSelected) 34.dp else 28.dp)
                            .shadow(8.dp, CircleShape)
                            .clip(CircleShape)
                            .background(if (isSelected) journalPalette.goldBright else journalPalette.goldAccent)
                            .border(2.dp, Color.White, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = entry.locationName ?: entry.title,
                            tint = Color(0xFF0A1320),
                            modifier = Modifier.size(if (isSelected) 20.dp else 16.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun projectToScreen(
    lat: Double,
    lon: Double,
    width: Float,
    height: Float,
    zoom: Float,
    pan: Offset
): Offset {
    val nx = ((lon - ATLAS_MIN_LON) / (ATLAS_MAX_LON - ATLAS_MIN_LON)).coerceIn(0.08, 0.92).toFloat()
    val ny = ((ATLAS_MAX_LAT - lat) / (ATLAS_MAX_LAT - ATLAS_MIN_LAT)).coerceIn(0.18, 0.78).toFloat()
    val baseX = width * nx
    val baseY = height * ny
    val cx = width / 2f
    val cy = height / 2f
    return Offset(
        x = cx + (baseX - cx) * zoom + pan.x,
        y = cy + (baseY - cy) * zoom + pan.y
    )
}

private fun buildLeafletHtml(isDark: Boolean): String {
    val tileUrl = if (isDark) {
        "https://{s}.basemaps.cartocdn.com/dark_all/{z}/{x}/{y}{r}.png"
    } else {
        "https://{s}.basemaps.cartocdn.com/rastertiles/voyager/{z}/{x}/{y}{r}.png"
    }
    return """
<!DOCTYPE html>
<html>
<head>
<meta charset="utf-8" />
<meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
<link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css" />
<script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"></script>
<style>
  html, body, #map { height: 100%; width: 100%; margin: 0; padding: 0; background: ${if (isDark) "#0B1626" else "#E7DFD0"}; }
  .gold-pin { width: 22px; height: 22px; border-radius: 50%; background: #DAB462; border: 2.5px solid #fff; box-shadow: 0 2px 10px rgba(218,180,98,0.65); }
</style>
</head>
<body>
<div id="map"></div>
<script>
  var map = L.map('map', { zoomControl: false }).setView([23.685, 90.356], 7);
  L.tileLayer('$tileUrl', { maxZoom: 18, attribution: 'OSM' }).addTo(map);
  var layer = L.layerGroup().addTo(map);
  window.updateMemoryPins = function(jsonStr) {
    try {
      layer.clearLayers();
      var items = JSON.parse(jsonStr);
      var bounds = [];
      items.forEach(function(item) {
        var icon = L.divIcon({ className: '', html: '<div class="gold-pin"></div>', iconSize: [22, 22], iconAnchor: [11, 11] });
        var m = L.marker([item.lat, item.lon], { icon: icon }).addTo(layer);
        m.on('click', function() {
          if (window.PerfectMemoryBridge) {
            window.PerfectMemoryBridge.onPinClicked(item.id);
          }
        });
        bounds.push([item.lat, item.lon]);
      });
      if (bounds.length > 0) {
        map.fitBounds(bounds, { padding: [60, 60], maxZoom: 11 });
      }
    } catch (e) {}
  };
</script>
</body>
</html>
""".trimIndent()
}
