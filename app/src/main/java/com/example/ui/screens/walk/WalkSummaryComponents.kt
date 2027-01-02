package com.example.ui.screens.walk

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.WalkSession
import com.example.data.model.WalkStop
import com.example.data.model.WalkStopKind
import com.example.data.service.LocationHelper
import com.example.data.service.WalkRecapGenerator
import com.example.ui.components.DateFormatters
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalJournalPalette
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.fontForText
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import java.text.NumberFormat
import java.util.Locale

internal val WalkColorAmber = Color(0xFFF5B041)
internal val WalkColorCoral = Color(0xFFFB7185)
internal val WalkColorTransit = Color(0xFF38BDF8)
internal val WalkColorStart = Color(0xFF2E6F4E)
internal val WalkColorAutoStop = Color(0xFF8C6A3F)
internal val WalkColorManualPin = Color(0xFF2563EB)
internal val WalkColorFinish = Color(0xFFB85A3A)

/**
 * Captures only the live osmdroid base map tiles (temporarily hiding route/marker overlays)
 * so WalkRecapGenerator can darken the real map cleanly and draw razor-sharp vector routes.
 */
internal fun captureMapTilesOnly(mapView: MapView): Bitmap? {
    return try {
        if (mapView.width <= 0 || mapView.height <= 0) return null
        val savedOverlays = ArrayList(mapView.overlays)
        mapView.overlays.removeAll { it is Marker || it is Polyline }
        val bmp = Bitmap.createBitmap(mapView.width, mapView.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        mapView.draw(canvas)
        mapView.overlays.clear()
        mapView.overlays.addAll(savedOverlays)
        mapView.invalidate()
        bmp
    } catch (_: Exception) {
        null
    }
}

@Composable
internal fun WalkSummaryLegendDot(color: Color, label: String) {
    val s = LocalAppStrings.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(color))
        Text(
            text = label,
            fontFamily = s.uiFont(InterFontFamily),
            fontSize = 10.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
internal fun WalkModeBreakdownCard(session: WalkSession) {
    val palette = LocalJournalPalette.current
    val s = LocalAppStrings.current
    val numFmt = remember { NumberFormat.getIntegerInstance(Locale.getDefault()) }
    val breakdown = remember(session) { WalkRecapGenerator.computeModeBreakdown(session) }
    val longestHalt = session.longestHaltStop
    val movingStr = WalkRecapGenerator.formatCompactDuration(session.movingTimeSec, s.isBangla)
    val haltStr = WalkRecapGenerator.formatCompactDuration(session.totalHaltSec, s.isBangla)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, palette.hairline, RoundedCornerShape(16.dp))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Segmented proportion bar (Walk / Halt / Transit)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(palette.subtleSurface)
            ) {
                if (breakdown.walkPct > 0) {
                    Box(
                        modifier = Modifier
                            .weight(breakdown.walkPct.toFloat())
                            .fillMaxHeight()
                            .background(WalkColorAmber)
                    )
                }
                if (breakdown.haltPct > 0) {
                    Box(
                        modifier = Modifier
                            .weight(breakdown.haltPct.toFloat())
                            .fillMaxHeight()
                            .background(WalkColorCoral)
                    )
                }
                if (breakdown.transitPct > 0) {
                    Box(
                        modifier = Modifier
                            .weight(breakdown.transitPct.toFloat())
                            .fillMaxHeight()
                            .background(WalkColorTransit)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                WalkSummaryLegendDot(WalkColorAmber, "${s.walkMovingLabel} ${breakdown.walkPct}%")
                WalkSummaryLegendDot(WalkColorCoral, "${s.walkHaltLabel} ${breakdown.haltPct}%")
                if (breakdown.transitPct > 0) {
                    WalkSummaryLegendDot(WalkColorTransit, "${s.walkTransitLabel} ${breakdown.transitPct}%")
                }
            }

            HorizontalDivider(thickness = 1.dp, color = palette.hairline)

            // 2 x 3 recap metrics grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RecapStatCell(
                    label = s.walkDistanceLabel,
                    value = "${"%.2f".format(Locale.US, session.distanceKm)} km",
                    icon = Icons.Outlined.Straighten,
                    modifier = Modifier.weight(1f)
                )
                RecapStatCell(
                    label = s.walkStepsLabel,
                    value = numFmt.format(session.steps),
                    icon = Icons.Outlined.Explore,
                    modifier = Modifier.weight(1f)
                )
                RecapStatCell(
                    label = s.walkMovingLabel,
                    value = movingStr,
                    icon = Icons.Outlined.Schedule,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RecapStatCell(
                    label = s.walkTotalHaltLabel,
                    value = haltStr,
                    icon = Icons.Outlined.Timer,
                    modifier = Modifier.weight(1f)
                )
                RecapStatCell(
                    label = s.walkFarthestLabel,
                    value = "${"%.2f".format(Locale.US, session.farthestDistanceKm)} km",
                    icon = Icons.Outlined.Flag,
                    modifier = Modifier.weight(1f)
                )
                RecapStatCell(
                    label = s.walkLongestHaltLabel,
                    value = if (longestHalt != null) WalkRecapGenerator.formatCompactDuration(longestHalt.durationSec, s.isBangla) else "—",
                    icon = Icons.Outlined.LocalFireDepartment,
                    modifier = Modifier.weight(1f)
                )
            }

            // Start → End route label strip
            if (session.startPlaceName.isNotBlank() || session.endPlaceName.isNotBlank()) {
                val startShort = session.startPlaceName.ifBlank { s.walkStartPinLabel }.substringBefore(",")
                val endShort = session.endPlaceName.ifBlank { s.walkFinishPinLabel }.substringBefore(",")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.subtleSurface)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Outlined.Place, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = s.walkStartToEndLabel,
                            fontFamily = s.uiFont(InterFontFamily),
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "$startShort → $endShort",
                            fontFamily = fontForText("$startShort $endShort", LoraFontFamily),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "${session.calories} kcal",
                        fontFamily = InterFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.accent
                    )
                }
            }

            if (session.districtsVisited.isNotEmpty()) {
                val joined = session.districtsVisited.joinToString(" → ")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(WalkColorTransit.copy(alpha = 0.10f))
                        .border(1.dp, WalkColorTransit.copy(alpha = 0.30f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Outlined.Explore, contentDescription = null, tint = WalkColorTransit, modifier = Modifier.size(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = s.walkDistrictsPassedLabel,
                            fontFamily = s.uiFont(InterFontFamily),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = WalkColorTransit
                        )
                        Text(
                            text = joined,
                            fontFamily = fontForText(joined, InterFontFamily),
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecapStatCell(
    label: String,
    value: String,
    icon: ImageVector,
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
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = label,
            fontFamily = s.uiFont(InterFontFamily),
            fontSize = 9.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun WalkEndpointTimelineRow(
    isStart: Boolean,
    placeName: String,
    timestamp: Long,
    subtitleExtra: String
) {
    val palette = LocalJournalPalette.current
    val s = LocalAppStrings.current
    val dotColor = if (isStart) WalkColorStart else WalkColorFinish
    val badgeLabel = if (isStart) s.walkStartPinLabel else s.walkFinishPinLabel
    val displayPlace = placeName.ifBlank { badgeLabel }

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
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(dotColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isStart) Icons.Outlined.PlayArrow else Icons.Outlined.Flag,
                    contentDescription = badgeLabel,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = displayPlace,
                    fontFamily = fontForText(displayPlace, LoraFontFamily),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$badgeLabel • ${DateFormatters.time(timestamp)}${if (subtitleExtra.isNotBlank()) " • $subtitleExtra" else ""}",
                    fontFamily = s.uiFont(InterFontFamily),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun WalkStopTimelineRow(index: Int, stop: WalkStop) {
    val palette = LocalJournalPalette.current
    val s = LocalAppStrings.current
    val numFmt = remember { NumberFormat.getIntegerInstance(Locale.getDefault()) }

    val badgeColor = when (stop.kind) {
        WalkStopKind.MANUAL -> WalkColorManualPin
        WalkStopKind.PAUSE -> WalkColorCoral
        WalkStopKind.AUTO -> WalkColorAutoStop
    }
    val kindLabel = when (stop.kind) {
        WalkStopKind.MANUAL -> s.walkManualPinBadge
        WalkStopKind.PAUSE -> s.walkPauseStopBadge
        WalkStopKind.AUTO -> s.walkAutoStopLabel
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, palette.hairline, RoundedCornerShape(12.dp))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(badgeColor),
                contentAlignment = Alignment.Center
            ) {
                when (stop.kind) {
                    WalkStopKind.MANUAL -> Icon(Icons.Outlined.PushPin, contentDescription = kindLabel, tint = Color.White, modifier = Modifier.size(16.dp))
                    WalkStopKind.PAUSE -> Icon(Icons.Outlined.Pause, contentDescription = kindLabel, tint = Color.White, modifier = Modifier.size(17.dp))
                    WalkStopKind.AUTO -> Text("$index", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stop.placeName,
                        fontFamily = fontForText(stop.placeName, LoraFontFamily),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = badgeColor.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = kindLabel,
                            fontFamily = s.uiFont(InterFontFamily),
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = badgeColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                val timeRange = if (stop.departedAt > stop.arrivedAt + 15_000L) {
                    "${DateFormatters.time(stop.arrivedAt)} – ${DateFormatters.time(stop.departedAt)}"
                } else {
                    DateFormatters.time(stop.arrivedAt)
                }
                val durText = if (stop.durationSec >= 5L) {
                    " • ${WalkRecapGenerator.formatCompactDuration(stop.durationSec, s.isBangla)}"
                } else ""
                Text(
                    text = "$timeRange$durText",
                    fontFamily = s.uiFont(InterFontFamily),
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                val metaParts = buildList {
                    if (stop.stepsAtStop > 0) add("${numFmt.format(stop.stepsAtStop)} ${s.walkStepsUnit}")
                    if (stop.distanceKmAtStop > 0.01) add("${"%.2f".format(Locale.US, stop.distanceKmAtStop)} km")
                    add(LocationHelper.formatCoords(stop.latitude, stop.longitude))
                }
                Text(
                    text = metaParts.joinToString(" • "),
                    fontFamily = InterFontFamily,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (stop.note.isNotBlank()) {
                    Spacer(Modifier.height(1.dp))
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
internal fun WalkExportOptionRow(
    icon: ImageVector,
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
                Text(
                    title,
                    fontFamily = fontForText(title, LoraFontFamily),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    subtitle,
                    fontFamily = InterFontFamily,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(2.dp))
        }
    }
}
