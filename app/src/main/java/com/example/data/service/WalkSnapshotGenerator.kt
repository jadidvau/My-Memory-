package com.example.data.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.example.data.model.WalkSession
import com.example.data.model.WalkStopKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.osmdroid.views.MapView
import java.io.File
import java.io.FileOutputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object WalkSnapshotGenerator {

    private fun outputFile(context: Context, sessionId: String): File {
        val dir = File(context.filesDir, "memories_media").apply { mkdirs() }
        return File(dir, "walk_map_$sessionId.png")
    }

    /**
     * Captures the live rendered osmdroid MapView (real map tiles + route polyline + pins)
     * into a crisp PNG saved inside internal app media storage.
     */
    suspend fun captureMapViewSnapshot(
        context: Context,
        mapView: MapView,
        session: WalkSession
    ): Result<String> = withContext(Dispatchers.Main) {
        try {
            if (mapView.width <= 0 || mapView.height <= 0) {
                return@withContext renderEditorialMapSnapshot(context, session)
            }
            val bitmap = Bitmap.createBitmap(mapView.width, mapView.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            mapView.draw(canvas)

            // Stamp subtle editorial bottom strip with walk stats
            val stripH = (mapView.height * 0.14f).coerceIn(72f, 128f)
            val stripPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(236, 250, 247, 242) }
            canvas.drawRect(0f, mapView.height - stripH, mapView.width.toFloat(), mapView.height.toFloat(), stripPaint)

            val rulePaint = Paint().apply { color = Color.parseColor("#8C6A3F"); strokeWidth = 3f }
            canvas.drawLine(0f, mapView.height - stripH, mapView.width.toFloat(), mapView.height - stripH, rulePaint)

            val numFmt = NumberFormat.getIntegerInstance(Locale.getDefault())
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1C1917")
                textSize = (stripH * 0.30f).coerceIn(22f, 34f)
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            }
            val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#5C5349")
                textSize = (stripH * 0.22f).coerceIn(16f, 24f)
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val stats = "${numFmt.format(session.steps)} steps  •  ${"%.2f".format(Locale.US, session.distanceKm)} km  •  ${FieldWalkTrackingService.formatWalkDuration(session.durationSec)}  •  ${session.stops.size} stops  •  ${session.calories} kcal"
            canvas.drawText(session.title.take(44), 28f, mapView.height - stripH * 0.56f, titlePaint)
            canvas.drawText(stats, 28f, mapView.height - stripH * 0.22f, metaPaint)

            withContext(Dispatchers.IO) {
                val out = outputFile(context, session.id)
                FileOutputStream(out).use { fos ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 92, fos)
                }
                bitmap.recycle()
                Result.success(out.absolutePath)
            }
        } catch (_: Exception) {
            renderEditorialMapSnapshot(context, session)
        }
    }

    /**
     * Generates a clean, offline vector route card bitmap (warm ivory paper + subtle cartographic grid
     * + route polyline + Start/Auto/Manual/Finish pins + editorial footer).
     */
    suspend fun renderEditorialMapSnapshot(
        context: Context,
        session: WalkSession
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val width = 1080
            val height = 720
            val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)

            // Warm ivory background
            canvas.drawColor(Color.parseColor("#F6F2EA"))

            val mapRect = RectF(36f, 96f, width - 36f, height - 128f)
            val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#EFE9DC") }
            canvas.drawRoundRect(mapRect, 24f, 24f, cardPaint)

            // Subtle cartographic grid lines
            val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#208C6A3F")
                strokeWidth = 1.5f
            }
            var gx = mapRect.left + 64f
            while (gx < mapRect.right) {
                canvas.drawLine(gx, mapRect.top, gx, mapRect.bottom, gridPaint)
                gx += 64f
            }
            var gy = mapRect.top + 64f
            while (gy < mapRect.bottom) {
                canvas.drawLine(mapRect.left, gy, mapRect.right, gy, gridPaint)
                gy += 64f
            }

            // Border
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2f
                color = Color.parseColor("#558C6A3F")
            }
            canvas.drawRoundRect(mapRect, 24f, 24f, borderPaint)

            // Header
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1C1917")
                textSize = 34f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            }
            val dateFmt = SimpleDateFormat("EEE, d MMM yyyy • h:mm a", Locale.getDefault())
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#6B5F52")
                textSize = 20f
                typeface = Typeface.SANS_SERIF
            }
            canvas.drawText(session.title.take(40), 40f, 52f, titlePaint)
            canvas.drawText(dateFmt.format(Date(session.startedAt)), 40f, 80f, subPaint)

            val allLats = (session.routePoints.map { it.latitude } + session.stops.map { it.latitude })
            val allLons = (session.routePoints.map { it.longitude } + session.stops.map { it.longitude })

            if (allLats.isNotEmpty() && allLons.isNotEmpty()) {
                val minLat = allLats.minOrNull()!!
                val maxLat = allLats.maxOrNull()!!
                val minLon = allLons.minOrNull()!!
                val maxLon = allLons.maxOrNull()!!
                val latSpan = (maxLat - minLat).coerceAtLeast(0.0008)
                val lonSpan = (maxLon - minLon).coerceAtLeast(0.0008)

                val pad = 72f
                val drawW = mapRect.width() - pad * 2
                val drawH = mapRect.height() - pad * 2

                fun toX(lon: Double): Float = mapRect.left + pad + (((lon - minLon) / lonSpan).toFloat() * drawW)
                fun toY(lat: Double): Float = mapRect.bottom - pad - (((lat - minLat) / latSpan).toFloat() * drawH)

                if (session.routePoints.size >= 2) {
                    val path = Path()
                    session.routePoints.forEachIndexed { i, p ->
                        val x = toX(p.longitude)
                        val y = toY(p.latitude)
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    val casing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = 13f
                        strokeCap = Paint.Cap.ROUND
                        strokeJoin = Paint.Join.ROUND
                        color = Color.WHITE
                    }
                    val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = 8f
                        strokeCap = Paint.Cap.ROUND
                        strokeJoin = Paint.Join.ROUND
                        color = Color.parseColor("#8C6A3F")
                    }
                    canvas.drawPath(path, casing)
                    canvas.drawPath(path, stroke)
                }

                // Numbered stop pins
                var autoIdx = 1
                session.stops.forEach { stop ->
                    val x = toX(stop.longitude)
                    val y = toY(stop.latitude)
                    val fillColor = if (stop.kind == WalkStopKind.AUTO) Color.parseColor("#8C6A3F") else Color.parseColor("#2563EB")
                    drawPin(canvas, x, y, 19f, fillColor, if (stop.kind == WalkStopKind.AUTO) "${autoIdx++}" else "★")
                }

                // Start & Finish pins
                session.routePoints.firstOrNull()?.let { start ->
                    drawPin(canvas, toX(start.longitude), toY(start.latitude), 20f, Color.parseColor("#2E6F4E"), "S")
                }
                if (session.routePoints.size >= 2) {
                    val end = session.routePoints.last()
                    drawPin(canvas, toX(end.longitude), toY(end.latitude), 20f, Color.parseColor("#B85A3A"), "F")
                }
            } else {
                val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#7A6F62")
                    textSize = 26f
                    textAlign = Paint.Align.CENTER
                    typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
                }
                canvas.drawText("Indoor Step Session • No GPS Track", mapRect.centerX(), mapRect.centerY(), emptyPaint)
            }

            // Bottom stat pills
            val numFmt = NumberFormat.getIntegerInstance(Locale.getDefault())
            val stats = listOf(
                "STEPS" to numFmt.format(session.steps),
                "DISTANCE" to "${"%.2f".format(Locale.US, session.distanceKm)} km",
                "TIME" to FieldWalkTrackingService.formatWalkDuration(session.durationSec),
                "STOPS" to "${session.stops.size}",
                "CALORIES" to "${session.calories} kcal"
            )
            val colW = (width - 72f) / stats.size
            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#8C6A3F")
                textSize = 15f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1C1917")
                textSize = 28f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            }
            stats.forEachIndexed { idx, (k, v) ->
                val bx = 40f + idx * colW
                canvas.drawText(k, bx, height - 68f, labelPaint)
                canvas.drawText(v, bx, height - 34f, valPaint)
            }

            val out = outputFile(context, session.id)
            FileOutputStream(out).use { fos ->
                bmp.compress(Bitmap.CompressFormat.PNG, 92, fos)
            }
            bmp.recycle()
            out.absolutePath
        }
    }

    private fun drawPin(canvas: Canvas, x: Float, y: Float, radius: Float, color: Int, text: String) {
        val whiteRing = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.WHITE }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = Color.WHITE
            textSize = radius * 1.05f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawCircle(x, y, radius + 3.5f, whiteRing)
        canvas.drawCircle(x, y, radius, fill)
        val baseline = y - ((label.descent() + label.ascent()) / 2f)
        canvas.drawText(text, x, baseline, label)
    }

    fun formatWalkSummaryText(session: WalkSession, isBangla: Boolean): String {
        val numFmt = NumberFormat.getIntegerInstance(Locale.getDefault())
        val timeStr = FieldWalkTrackingService.formatWalkDuration(session.durationSec)
        val paceStr = FieldWalkTrackingService.formatPace(session.avgPaceMinPerKm)
        return buildString {
            if (isBangla) {
                appendLine("🚶 ${session.title}")
                appendLine("মোট পদক্ষেপ: ${numFmt.format(session.steps)} • দূরত্ব: ${"%.2f".format(Locale.US, session.distanceKm)} কিমি • সময়: $timeStr")
                appendLine("পেস: $paceStr • ক্যালোরি: ${session.calories} kcal • স্টপ: ${session.stops.size}")
            } else {
                appendLine("🚶 ${session.title}")
                appendLine("Total Steps: ${numFmt.format(session.steps)} • Distance: ${"%.2f".format(Locale.US, session.distanceKm)} km • Time: $timeStr")
                appendLine("Avg Pace: $paceStr • Calories: ${session.calories} kcal • Stops: ${session.stops.size}")
            }
            if (session.stops.isNotEmpty()) {
                appendLine()
                appendLine(if (isBangla) "ভ্রমণের স্টপসমূহ:" else "Stops Visited:")
                val tFmt = SimpleDateFormat("h:mm a", Locale.getDefault())
                session.stops.forEachIndexed { idx, st ->
                    val kindTag = if (st.kind == WalkStopKind.MANUAL) (if (isBangla) "পিন" else "Pin") else (if (isBangla) "বিরতি" else "Stop")
                    val durMin = (st.durationSec / 60L).coerceAtLeast(1L)
                    val stayText = if (st.durationSec >= 60L) {
                        if (isBangla) " ($durMin মি.)" else " (${durMin}m stay)"
                    } else ""
                    appendLine("${idx + 1}. [$kindTag] ${st.placeName} — ${tFmt.format(Date(st.arrivedAt))}$stayText")
                    if (st.note.isNotBlank()) appendLine("   ${st.note}")
                }
            }
        }.trim()
    }
}
