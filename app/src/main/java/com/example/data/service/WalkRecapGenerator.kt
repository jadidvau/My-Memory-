package com.example.data.service

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.model.WalkSession
import com.example.data.model.WalkStopKind
import com.example.ui.theme.containsBangla
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

data class ModeBreakdown(
    val walkPct: Int,
    val haltPct: Int,
    val transitPct: Int
)

object WalkRecapGenerator {

    private const val POSTER_W = 1080
    private const val POSTER_H = 1350

    // Sleek dark Travel Recap palette
    private val BG_DEEP = Color.parseColor("#0B0F14")
    private val BG_MID = Color.parseColor("#111720")
    private val CARD_BG = Color.parseColor("#161B22")
    private val TILE_BG = Color.parseColor("#1C232D")
    private val HAIRLINE = Color.parseColor("#2B3441")
    private val TEXT_WHITE = Color.parseColor("#F4F7FB")
    private val TEXT_MUTED = Color.parseColor("#8B96A6")
    private val COLOR_WALK = Color.parseColor("#F5B041")     // Warm amber/gold
    private val COLOR_TRANSIT = Color.parseColor("#38BDF8")  // Bright sky blue
    private val COLOR_HALT = Color.parseColor("#FB7185")     // Soft coral
    private val COLOR_ACCENT_CYAN = Color.parseColor("#38BDF8")
    private val COLOR_START = Color.parseColor("#34D399")    // Emerald
    private val COLOR_END = Color.parseColor("#F59E0B")      // Gold

    // A4 PDF constants
    private const val PDF_W = 595
    private const val PDF_H = 842
    private const val PDF_MARGIN = 36f
    private const val PDF_CONTENT_W = PDF_W - (PDF_MARGIN * 2f)

    private class Fonts(context: Context) {
        val lora: Typeface = ResourcesCompat.getFont(context, R.font.lora) ?: Typeface.SERIF
        val inter: Typeface = ResourcesCompat.getFont(context, R.font.inter) ?: Typeface.SANS_SERIF
        val bangla: Typeface = ResourcesCompat.getFont(context, R.font.hind_siliguri) ?: Typeface.SANS_SERIF

        fun pick(text: String, preferred: Typeface, bold: Boolean = false): Typeface {
            val base = if (containsBangla(text)) bangla else preferred
            return if (bold) Typeface.create(base, Typeface.BOLD) else base
        }
    }

    fun posterOutputFile(context: Context, sessionId: String): File {
        val dir = File(context.filesDir, "memories_media").apply { mkdirs() }
        return File(dir, "walk_recap_$sessionId.png")
    }

    fun pdfOutputFile(context: Context, sessionId: String): File {
        val dir = File(context.cacheDir, "pdf_exports").apply { mkdirs() }
        return File(dir, "walk_recap_$sessionId.pdf")
    }

    /**
     * Computes real proportional breakdown across Walking, Halt/Stoppage, and Transit (> 8 km/h)
     * strictly from recorded timestamps and GPS point modes.
     */
    fun computeModeBreakdown(session: WalkSession): ModeBreakdown {
        val totalDur = session.durationSec.coerceAtLeast(1L).toDouble()
        var haltSec = session.totalHaltSec.coerceIn(0L, session.durationSec).toDouble()
        var transitSec = 0.0

        val pts = session.routePoints
        if (pts.size >= 2) {
            var segWalkMs = 0L
            var segTransitMs = 0L
            var segHaltMs = 0L
            for (i in 1 until pts.size) {
                val dt = (pts[i].timestamp - pts[i - 1].timestamp).coerceIn(0L, 120_000L)
                when (pts[i].mode) {
                    "TRANSIT" -> segTransitMs += dt
                    "HALT" -> segHaltMs += dt
                    else -> segWalkMs += dt
                }
            }
            val segSum = (segWalkMs + segTransitMs + segHaltMs).toDouble()
            if (segSum > 0.0) {
                val movingBudget = (totalDur - haltSec).coerceAtLeast(0.0)
                val movingSegSum = (segWalkMs + segTransitMs).toDouble()
                transitSec = if (movingSegSum > 0.0) {
                    movingBudget * (segTransitMs / movingSegSum)
                } else 0.0
                if (haltSec <= 0.0 && segHaltMs > 0L) {
                    haltSec = totalDur * (segHaltMs / segSum)
                }
            }
        }

        val walkSec = (totalDur - haltSec - transitSec).coerceAtLeast(0.0)
        val rawWalk = ((walkSec / totalDur) * 100.0).roundToInt()
        val rawHalt = ((haltSec / totalDur) * 100.0).roundToInt()
        val rawTransit = ((transitSec / totalDur) * 100.0).roundToInt()
        var sum = rawWalk + rawHalt + rawTransit
        var w = rawWalk
        var h = rawHalt
        var t = rawTransit
        if (sum == 0) {
            w = 100
        } else if (sum != 100) {
            w = (w + (100 - sum)).coerceIn(0, 100)
            sum = w + h + t
            if (sum != 100) h = (h + (100 - sum)).coerceIn(0, 100)
        }
        return ModeBreakdown(walkPct = w, haltPct = h, transitPct = t)
    }

    /**
     * Renders the premium 1080×1350 dark "Travel Recap" poster PNG.
     * Optionally composites a live osmdroid MapView bitmap darkened into navy/charcoal slate tones.
     */
    suspend fun generateDarkPosterPng(
        context: Context,
        session: WalkSession,
        isBangla: Boolean,
        baseMapBitmap: Bitmap? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val fonts = Fonts(context)
            val bmp = Bitmap.createBitmap(POSTER_W, POSTER_H, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)

            val mapBottomY = 820f

            // 1. Dark Map Background
            val bgGrad = LinearGradient(
                0f, 0f, 0f, POSTER_H.toFloat(),
                BG_MID, BG_DEEP, Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, POSTER_W.toFloat(), POSTER_H.toFloat(), Paint().apply { shader = bgGrad })

            val mapRect = RectF(0f, 0f, POSTER_W.toFloat(), mapBottomY)
            val allLats = session.routePoints.map { it.latitude } + session.stops.map { it.latitude }
            val allLons = session.routePoints.map { it.longitude } + session.stops.map { it.longitude }
            val projection: MercatorProjection? = if (allLats.isNotEmpty() && allLons.isNotEmpty()) {
                MercatorProjection.fitBounds(
                    minLat = allLats.minOrNull()!!,
                    maxLat = allLats.maxOrNull()!!,
                    minLon = allLons.minOrNull()!!,
                    maxLon = allLons.maxOrNull()!!,
                    targetWidthPx = POSTER_W.toFloat(),
                    targetHeightPx = mapBottomY,
                    padX = 116f,
                    padTop = 136f,
                    padBottom = 148f
                )
            } else null

            // Prefer exact Web Mercator OSM tiles (guaranteed pixel-perfect alignment across all of Bangladesh)
            var tilesRendered = false
            if (projection != null) {
                tilesRendered = OsmTileStitcher.drawDarkOsmTiles(
                    context = context,
                    canvas = canvas,
                    width = POSTER_W,
                    height = mapBottomY.toInt(),
                    projection = projection
                )
            }

            if (!tilesRendered) {
                if (baseMapBitmap != null && !baseMapBitmap.isRecycled) {
                    // Fallback: darken supplied live osmdroid bitmap
                    val darkPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                    val invertDarkMatrix = ColorMatrix(
                        floatArrayOf(
                            -0.62f, 0f, 0f, 0f, 168f,
                            0f, -0.58f, 0f, 0f, 168f,
                            0f, 0f, -0.50f, 0f, 178f,
                            0f, 0f, 0f, 0.72f, 0f
                        )
                    )
                    darkPaint.colorFilter = ColorMatrixColorFilter(invertDarkMatrix)
                    val src = Rect(0, 0, baseMapBitmap.width, baseMapBitmap.height)
                    canvas.drawBitmap(baseMapBitmap, src, mapRect, darkPaint)
                    canvas.drawRect(mapRect, Paint().apply { color = Color.argb(120, 11, 16, 26) })
                } else {
                    // Crisp offline dark cartographic grid + soft glow vignette
                    val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.argb(26, 148, 163, 184)
                        strokeWidth = 1.2f
                    }
                    val fineGrid = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.argb(12, 148, 163, 184)
                        strokeWidth = 1f
                    }
                    var gx = 0f
                    var col = 0
                    while (gx <= POSTER_W) {
                        canvas.drawLine(gx, 0f, gx, mapBottomY, if (col % 2 == 0) gridPaint else fineGrid)
                        gx += 54f
                        col++
                    }
                    var gy = 0f
                    var row = 0
                    while (gy <= mapBottomY) {
                        canvas.drawLine(0f, gy, POSTER_W.toFloat(), gy, if (row % 2 == 0) gridPaint else fineGrid)
                        gy += 54f
                        row++
                    }
                    val glow = RadialGradient(
                        POSTER_W * 0.5f, mapBottomY * 0.48f, 520f,
                        Color.argb(50, 56, 189, 248), Color.TRANSPARENT, Shader.TileMode.CLAMP
                    )
                    canvas.drawRect(mapRect, Paint().apply { shader = glow })
                }
            }

            // Soft bottom fade into summary card
            val fadeGrad = LinearGradient(
                0f, mapBottomY - 170f, 0f, mapBottomY + 20f,
                Color.TRANSPARENT, BG_DEEP, Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, mapBottomY - 170f, POSTER_W.toFloat(), mapBottomY + 20f, Paint().apply { shader = fadeGrad })

            // 2. Top Badges ("Field Recap" & date)
            val dateFmt = SimpleDateFormat("d MMM yyyy", Locale.getDefault())
            drawPillBadge(
                canvas = canvas,
                text = if (isBangla) "ফিল্ড রিক্যাপ" else "Field Recap",
                x = 42f,
                y = 42f,
                alignRight = false,
                accentDotColor = COLOR_WALK,
                fonts = fonts
            )
            drawPillBadge(
                canvas = canvas,
                text = dateFmt.format(Date(session.startedAt)),
                x = POSTER_W - 42f,
                y = 42f,
                alignRight = true,
                accentDotColor = null,
                fonts = fonts
            )

            // 3. Glowing Route Visualization & Collision-Avoiding Labels (exact Web Mercator alignment)
            val placedLabelRects = mutableListOf<RectF>()

            if (projection != null) {
                fun toX(lon: Double): Float = projection.toX(lon)
                fun toY(lat: Double): Float = projection.toY(lat)

                // Draw glowing mode-coded route segments
                val pts = session.routePoints
                if (pts.size >= 2) {
                    val outerGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeCap = Paint.Cap.ROUND
                        strokeJoin = Paint.Join.ROUND
                        strokeWidth = 26f
                    }
                    val midGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeCap = Paint.Cap.ROUND
                        strokeJoin = Paint.Join.ROUND
                        strokeWidth = 13f
                    }
                    val coreLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeCap = Paint.Cap.ROUND
                        strokeJoin = Paint.Join.ROUND
                        strokeWidth = 5.5f
                    }

                    for (i in 1 until pts.size) {
                        val segColor = when (pts[i].mode) {
                            "TRANSIT" -> COLOR_TRANSIT
                            "HALT" -> COLOR_HALT
                            else -> COLOR_WALK
                        }
                        val x1 = toX(pts[i - 1].longitude)
                        val y1 = toY(pts[i - 1].latitude)
                        val x2 = toX(pts[i].longitude)
                        val y2 = toY(pts[i].latitude)

                        outerGlow.color = Color.argb(46, Color.red(segColor), Color.green(segColor), Color.blue(segColor))
                        midGlow.color = Color.argb(105, Color.red(segColor), Color.green(segColor), Color.blue(segColor))
                        coreLine.color = segColor

                        canvas.drawLine(x1, y1, x2, y2, outerGlow)
                        canvas.drawLine(x1, y1, x2, y2, midGlow)
                        canvas.drawLine(x1, y1, x2, y2, coreLine)
                    }
                }

                // Draw crisp white node dots for Halts/Stops (with collision-avoiding labels)
                session.stops.forEachIndexed { idx, stop ->
                    val x = toX(stop.longitude)
                    val y = toY(stop.latitude)
                    val ringColor = when (stop.kind) {
                        WalkStopKind.MANUAL -> COLOR_TRANSIT
                        WalkStopKind.PAUSE -> COLOR_HALT
                        WalkStopKind.AUTO -> COLOR_WALK
                    }
                    drawRecapNodeDot(canvas, x, y, 10.5f, ringColor)
                    val shortName = stop.placeName.substringBefore(",").trim().take(20)
                    if (shortName.isNotBlank() && idx < 6) {
                        drawNonOverlappingLabel(canvas, shortName, x, y, fonts, placedLabelRects, isPriority = stop.durationSec >= 120L)
                    }
                }

                // Draw Start & End node dots + priority labels
                pts.firstOrNull()?.let { start ->
                    val sx = toX(start.longitude)
                    val sy = toY(start.latitude)
                    drawRecapNodeDot(canvas, sx, sy, 14f, COLOR_START)
                    val sLabel = session.startPlaceName.substringBefore(",").trim().take(22)
                        .ifBlank { if (isBangla) "শুরু" else "Start" }
                    drawNonOverlappingLabel(canvas, sLabel, sx, sy, fonts, placedLabelRects, isPriority = true)
                }
                if (pts.size >= 2) {
                    val end = pts.last()
                    val ex = toX(end.longitude)
                    val ey = toY(end.latitude)
                    drawRecapNodeDot(canvas, ex, ey, 14f, COLOR_END)
                    val eLabel = session.endPlaceName.substringBefore(",").trim().take(22)
                        .ifBlank { if (isBangla) "শেষ" else "Finish" }
                    drawNonOverlappingLabel(canvas, eLabel, ex, ey, fonts, placedLabelRects, isPriority = true)
                }
            } else {
                val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = TEXT_MUTED
                    textSize = 28f
                    textAlign = Paint.Align.CENTER
                    typeface = fonts.pick("Indoor", fonts.lora, bold = false)
                }
                canvas.drawText(
                    if (isBangla) "ইনডোর পদক্ষেপ সেশন • GPS রুট ছাড়া" else "Indoor Step Session • No GPS Track",
                    POSTER_W / 2f,
                    mapBottomY * 0.48f,
                    emptyPaint
                )
            }

            // 4. Bottom Dark Summary Card (#161B22)
            val cardRect = RectF(34f, 760f, POSTER_W - 34f, POSTER_H - 36f)
            canvas.drawRoundRect(cardRect, 34f, 34f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = CARD_BG })
            canvas.drawRoundRect(
                cardRect, 34f, 34f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 1.6f
                    color = HAIRLINE
                }
            )

            // Title row inside card
            val routeHeader = session.title.take(36)
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = TEXT_MUTED
                textSize = 22f
                typeface = fonts.pick(routeHeader, fonts.inter, bold = true)
            }
            canvas.drawText(routeHeader, cardRect.left + 36f, cardRect.top + 48f, titlePaint)

            // Hero Stat: Huge Bold Distance on left, Steps + Pace on right
            val numFmt = NumberFormat.getIntegerInstance(Locale.getDefault())
            val distText = "${"%.2f".format(Locale.US, session.distanceKm)}"
            val heroDistPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = TEXT_WHITE
                textSize = 96f
                typeface = Typeface.create(fonts.inter, Typeface.BOLD)
            }
            val heroUnitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = TEXT_MUTED
                textSize = 32f
                typeface = fonts.inter
            }
            val heroY = cardRect.top + 148f
            canvas.drawText(distText, cardRect.left + 34f, heroY, heroDistPaint)
            val distW = heroDistPaint.measureText(distText)
            canvas.drawText("km", cardRect.left + 34f + distW + 10f, heroY - 6f, heroUnitPaint)

            val rightSteps = "${numFmt.format(session.steps)} ${if (isBangla) "পদক্ষেপ" else "steps"}"
            val rightStepsPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_ACCENT_CYAN
                textSize = 30f
                textAlign = Paint.Align.RIGHT
                typeface = fonts.pick(rightSteps, fonts.inter, bold = true)
            }
            val paceSub = "${FieldWalkTrackingService.formatWalkDuration(session.durationSec)} • ${FieldWalkTrackingService.formatPace(session.avgPaceMinPerKm)}"
            val rightPacePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = TEXT_MUTED
                textSize = 20f
                textAlign = Paint.Align.RIGHT
                typeface = fonts.inter
            }
            canvas.drawText(rightSteps, cardRect.right - 36f, heroY - 28f, rightStepsPaint)
            canvas.drawText(paceSub, cardRect.right - 36f, heroY, rightPacePaint)

            // Segmented Multi-Color Bar (Walking / Halt / Transit)
            val breakdown = computeModeBreakdown(session)
            val barRect = RectF(cardRect.left + 36f, heroY + 34f, cardRect.right - 36f, heroY + 52f)
            canvas.drawRoundRect(barRect, 9f, 9f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#252E3B") })

            canvas.save()
            val clipPath = Path().apply { addRoundRect(barRect, 9f, 9f, Path.Direction.CW) }
            canvas.clipPath(clipPath)
            var curX = barRect.left
            val totalW = barRect.width()
            listOf(
                breakdown.walkPct to COLOR_WALK,
                breakdown.haltPct to COLOR_HALT,
                breakdown.transitPct to COLOR_TRANSIT
            ).forEach { (pct, col) ->
                if (pct > 0) {
                    val segW = (pct / 100f) * totalW
                    canvas.drawRect(curX, barRect.top, curX + segW + 1f, barRect.bottom, Paint().apply { color = col })
                    curX += segW
                }
            }
            canvas.restore()

            // Legend row under bar
            val legY = barRect.bottom + 30f
            val legendItems = listOf(
                Triple(COLOR_WALK, if (isBangla) "হাঁটা" else "Walking", "${breakdown.walkPct}%"),
                Triple(COLOR_HALT, if (isBangla) "বিরতি" else "Halt", "${breakdown.haltPct}%"),
                Triple(COLOR_TRANSIT, if (isBangla) "যানবাহন" else "Transit", "${breakdown.transitPct}%")
            )
            var lx = cardRect.left + 38f
            val legTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = TEXT_MUTED
                textSize = 20f
                typeface = fonts.pick(if (isBangla) "হাঁটা" else "Walking", fonts.inter, bold = false)
            }
            legendItems.forEach { (col, lbl, pct) ->
                canvas.drawCircle(lx + 7f, legY - 7f, 6.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = col })
                val full = "$lbl $pct"
                canvas.drawText(full, lx + 22f, legY, legTextPaint)
                lx += legTextPaint.measureText(full) + 54f
            }

            // 2×3 Metric Grid
            val gridTop = legY + 32f
            val gridLeft = cardRect.left + 32f
            val gridRight = cardRect.right - 32f
            val gridGap = 14f
            val cellW = (gridRight - gridLeft - gridGap * 2f) / 3f
            val cellH = 112f

            val timeFmt = SimpleDateFormat("h:mm a", Locale.getDefault())
            val longestStop = session.longestHaltStop
            val longestDurStr = longestStop?.let { formatCompactDuration(it.durationSec, isBangla) } ?: "—"
            val longestPlaceStr = longestStop?.placeName?.substringBefore(",")?.take(14) ?: (if (isBangla) "কোনোটি নয়" else "None")

            val haltDurStr = formatCompactDuration(session.totalHaltSec, isBangla)
            val farthestStr = "${"%.2f".format(Locale.US, session.farthestDistanceKm)} km"
            val farthestPlace = session.farthestPlaceName.substringBefore(",").take(14)
                .ifBlank { session.endPlaceName.substringBefore(",").take(14) }
                .ifBlank { "—" }

            val cells = listOf(
                Triple(
                    if (isBangla) "স্টপ / বিরতি" else "STOPS / HALTS",
                    "${session.stops.size}",
                    if (isBangla) "${session.haltsOverOneMinuteCount}টি ১মি.+" else "${session.haltsOverOneMinuteCount} halts of 1m+"
                ),
                Triple(
                    if (isBangla) "মোট বিরতি সময়" else "TOTAL HALT TIME",
                    haltDurStr,
                    if (isBangla) "থেমে থাকা সময়" else "paused/stopped"
                ),
                Triple(
                    if (isBangla) "শুরু → শেষ" else "START → END",
                    timeFmt.format(Date(session.startedAt)),
                    timeFmt.format(Date(session.endedAt))
                ),
                Triple(
                    if (isBangla) "পদক্ষেপ" else "STEPS",
                    numFmt.format(session.steps),
                    "${session.calories} kcal"
                ),
                Triple(
                    if (isBangla) "সর্বোচ্চ দূরত্ব" else "FARTHEST POINT",
                    farthestStr,
                    farthestPlace
                ),
                Triple(
                    if (isBangla) "দীর্ঘতম বিরতি" else "LONGEST HALT",
                    longestDurStr,
                    longestPlaceStr
                )
            )

            cells.forEachIndexed { idx, (label, big, sub) ->
                val colIdx = idx % 3
                val rowIdx = idx / 3
                val left = gridLeft + colIdx * (cellW + gridGap)
                val top = gridTop + rowIdx * (cellH + gridGap)
                val r = RectF(left, top, left + cellW, top + cellH)
                canvas.drawRoundRect(r, 16f, 16f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = TILE_BG })
                canvas.drawRoundRect(
                    r, 16f, 16f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = 1f
                        color = HAIRLINE
                    }
                )
                val lblP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = TEXT_MUTED
                    textSize = 14f
                    typeface = fonts.pick(label, fonts.inter, bold = true)
                }
                val valP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = TEXT_WHITE
                    textSize = 27f
                    typeface = fonts.pick(big, fonts.inter, bold = true)
                }
                val subP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#6E7A8C")
                    textSize = 15.5f
                    typeface = fonts.pick(sub, fonts.inter, bold = false)
                }
                canvas.drawText(label, r.left + 18f, r.top + 30f, lblP)
                canvas.drawText(big.take(12), r.left + 18f, r.top + 68f, valP)
                canvas.drawText(sub.take(18), r.left + 18f, r.top + 96f, subP)
            }

            // Multi-district / areas passed strip (when route spans multiple upazilas/districts in BD)
            val footerText = if (session.districtsVisited.isNotEmpty()) {
                val joined = session.districtsVisited.take(5).joinToString(" → ")
                val extra = if (session.districtsVisited.size > 5) " (+${session.districtsVisited.size - 5})" else ""
                val prefix = if (isBangla) "অতিক্রান্ত এলাকা: " else "Passed: "
                "$prefix$joined$extra"
            } else {
                "Perfect Memory • Bangladesh Field Walk Recap"
            }
            val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (session.districtsVisited.isNotEmpty()) COLOR_ACCENT_CYAN else Color.parseColor("#4B5563")
                textSize = if (session.districtsVisited.isNotEmpty()) 16.5f else 15f
                textAlign = Paint.Align.CENTER
                typeface = fonts.pick(footerText, fonts.inter, bold = session.districtsVisited.isNotEmpty())
            }
            canvas.drawText(footerText.take(78), cardRect.centerX(), cardRect.bottom - 18f, brandPaint)

            val out = posterOutputFile(context, session.id)
            FileOutputStream(out).use { fos ->
                bmp.compress(Bitmap.CompressFormat.PNG, 94, fos)
            }
            bmp.recycle()
            out.absolutePath
        }
    }

    /**
     * Builds a crisp multi-page A4 PDF report:
     * Page 1: Full embedded Travel Recap PNG Poster + route header & summary strip.
     * Page 2+: Complete chronological Halt & Timeline Log table + moving/halt summary footer.
     */
    suspend fun generateWalkPdfReport(
        context: Context,
        session: WalkSession,
        posterPath: String?,
        isBangla: Boolean
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val fonts = Fonts(context)
            val doc = PdfDocument()
            val numFmt = NumberFormat.getIntegerInstance(Locale.getDefault())
            val dateFmt = SimpleDateFormat("EEEE, d MMM yyyy", Locale.getDefault())
            val timeFmt = SimpleDateFormat("h:mm a", Locale.getDefault())

            // --- PAGE 1: Recap Poster ---
            val page1 = doc.startPage(PdfDocument.PageInfo.Builder(PDF_W, PDF_H, 1).create())
            val c1 = page1.canvas
            c1.drawColor(Color.parseColor("#0D1117"))

            val headerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = TEXT_WHITE
                textSize = 18f
                typeface = fonts.pick(session.title, fonts.lora, bold = true)
            }
            val subHeaderPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = TEXT_MUTED
                textSize = 9.5f
                typeface = fonts.pick(session.startPlaceName, fonts.inter)
            }
            val brandTag = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_WALK
                textSize = 9f
                typeface = Typeface.create(fonts.inter, Typeface.BOLD)
            }

            c1.drawText("PERFECT MEMORY  •  FIELD WALK REPORT", PDF_MARGIN, 34f, brandTag)
            c1.drawText(session.title.take(46), PDF_MARGIN, 56f, headerPaint)
            val startToEnd = "${session.startPlaceName.ifBlank { if (isBangla) "শুরু" else "Start" }} → ${session.endPlaceName.ifBlank { if (isBangla) "শেষ" else "Finish" }}"
            val districtsSummary = if (session.districtsVisited.isNotEmpty()) {
                "  •  ${session.districtsVisited.take(5).joinToString(" → ")}"
            } else ""
            c1.drawText("${dateFmt.format(Date(session.startedAt))}  •  $startToEnd$districtsSummary".take(96), PDF_MARGIN, 73f, subHeaderPaint)

            // Embed high-res Travel Recap poster PNG centered
            val posterTargetTop = 90f
            val posterMaxH = 665f
            val posterMaxW = PDF_CONTENT_W
            if (!posterPath.isNullOrBlank() && File(posterPath).exists()) {
                val decoded = BitmapFactory.decodeFile(posterPath)
                if (decoded != null) {
                    val ratio = minOf(posterMaxW / decoded.width, posterMaxH / decoded.height)
                    val dw = decoded.width * ratio
                    val dh = decoded.height * ratio
                    val left = (PDF_W - dw) / 2f
                    val dst = RectF(left, posterTargetTop, left + dw, posterTargetTop + dh)
                    c1.drawBitmap(decoded, null, dst, Paint(Paint.FILTER_BITMAP_FLAG))
                    c1.drawRoundRect(
                        dst, 8f, 8f,
                        Paint().apply { style = Paint.Style.STROKE; strokeWidth = 0.8f; color = HAIRLINE }
                    )
                    decoded.recycle()
                }
            }

            // Bottom footer summary strip on Page 1
            val footPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = TEXT_MUTED
                textSize = 8.5f
                typeface = fonts.inter
            }
            val p1Stats = "${numFmt.format(session.steps)} steps  •  ${"%.2f".format(Locale.US, session.distanceKm)} km  •  ${FieldWalkTrackingService.formatWalkDuration(session.durationSec)} total  •  ${session.stops.size} stops  •  ${session.calories} kcal"
            c1.drawText(p1Stats, PDF_MARGIN, PDF_H - 36f, footPaint)
            c1.drawText("Page 1", PDF_W - PDF_MARGIN - footPaint.measureText("Page 1"), PDF_H - 20f, footPaint)
            doc.finishPage(page1)

            // --- PAGE 2+: Complete Halt & Timeline Log ---
            var pageNum = 2
            var currentPage = doc.startPage(PdfDocument.PageInfo.Builder(PDF_W, PDF_H, pageNum).create())
            var canvas = currentPage.canvas
            var y = PDF_MARGIN

            fun drawPage2Header() {
                canvas.drawColor(Color.parseColor("#FAF8F3"))
                val tag = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#8C6A3F")
                    textSize = 8.5f
                    typeface = Typeface.create(fonts.inter, Typeface.BOLD)
                }
                val h = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#1C1917")
                    textSize = 18f
                    typeface = fonts.pick(if (isBangla) "বিরতি তালিকা" else "Complete Halt & Timeline Log", fonts.lora, bold = true)
                }
                canvas.drawText("PERFECT MEMORY  •  ROUTE TIMELINE", PDF_MARGIN, y + 10f, tag)
                y += 28f
                canvas.drawText(if (isBangla) "সম্পূর্ণ রুট ও বিরতি তালিকা" else "Complete Halt & Timeline Log", PDF_MARGIN, y, h)
                y += 14f
                val ruleP = Paint().apply { color = Color.parseColor("#E1D9CC"); strokeWidth = 1f }
                canvas.drawLine(PDF_MARGIN, y, PDF_W - PDF_MARGIN, y, ruleP)
                y += 18f

                // Column header bar
                canvas.drawRoundRect(
                    RectF(PDF_MARGIN, y - 12f, PDF_W - PDF_MARGIN, y + 10f), 4f, 4f,
                    Paint().apply { color = Color.parseColor("#EFE9DC") }
                )
                val colP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#5C5349")
                    textSize = 8f
                    typeface = Typeface.create(fonts.inter, Typeface.BOLD)
                }
                canvas.drawText("POINT", PDF_MARGIN + 6f, y + 2f, colP)
                canvas.drawText("TIME", PDF_MARGIN + 84f, y + 2f, colP)
                canvas.drawText("HALT", PDF_MARGIN + 188f, y + 2f, colP)
                canvas.drawText("PLACE / COORDINATES", PDF_MARGIN + 248f, y + 2f, colP)
                canvas.drawText("STEPS / DIST", PDF_W - PDF_MARGIN - 82f, y + 2f, colP)
                y += 20f
            }

            fun finishCurrentAndNewPage() {
                val fp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#6B655D")
                    textSize = 8f
                    typeface = fonts.inter
                }
                canvas.drawText("Page $pageNum", PDF_W - PDF_MARGIN - fp.measureText("Page $pageNum"), PDF_H - 22f, fp)
                doc.finishPage(currentPage)
                pageNum++
                currentPage = doc.startPage(PdfDocument.PageInfo.Builder(PDF_W, PDF_H, pageNum).create())
                canvas = currentPage.canvas
                y = PDF_MARGIN
                drawPage2Header()
            }

            drawPage2Header()

            data class LogRow(
                val badge: String,
                val badgeColor: Int,
                val timeText: String,
                val haltText: String,
                val placeText: String,
                val coordText: String,
                val statsText: String,
                val noteText: String = ""
            )

            val rows = buildList {
                val startPt = session.routePoints.firstOrNull()
                add(
                    LogRow(
                        badge = "START",
                        badgeColor = Color.parseColor("#2E6F4E"),
                        timeText = timeFmt.format(Date(session.startedAt)),
                        haltText = "—",
                        placeText = session.startPlaceName.ifBlank { if (isBangla) "শুরুর স্থান" else "Start Point" },
                        coordText = startPt?.let { LocationHelper.formatCoords(it.latitude, it.longitude) } ?: "Indoor",
                        statsText = "0 • 0.00 km"
                    )
                )
                session.stops.forEachIndexed { i, st ->
                    val b = when (st.kind) {
                        WalkStopKind.MANUAL -> "PIN ${i + 1}"
                        WalkStopKind.PAUSE -> "PAUSE"
                        WalkStopKind.AUTO -> "STOP ${i + 1}"
                    }
                    val col = when (st.kind) {
                        WalkStopKind.MANUAL -> Color.parseColor("#2563EB")
                        WalkStopKind.PAUSE -> Color.parseColor("#C2410C")
                        WalkStopKind.AUTO -> Color.parseColor("#8C6A3F")
                    }
                    val timeSpan = if (st.departedAt > st.arrivedAt + 15_000L) {
                        "${timeFmt.format(Date(st.arrivedAt))} – ${timeFmt.format(Date(st.departedAt))}"
                    } else timeFmt.format(Date(st.arrivedAt))
                    add(
                        LogRow(
                            badge = b,
                            badgeColor = col,
                            timeText = timeSpan,
                            haltText = if (st.durationSec >= 5L) formatCompactDuration(st.durationSec, isBangla) else "—",
                            placeText = st.placeName.take(36),
                            coordText = LocationHelper.formatCoords(st.latitude, st.longitude),
                            statsText = "${numFmt.format(st.stepsAtStop)} • ${"%.2f".format(Locale.US, st.distanceKmAtStop)} km",
                            noteText = st.note
                        )
                    )
                }
                val endPt = session.routePoints.lastOrNull()
                add(
                    LogRow(
                        badge = "FINISH",
                        badgeColor = Color.parseColor("#B85A3A"),
                        timeText = timeFmt.format(Date(session.endedAt)),
                        haltText = "—",
                        placeText = session.endPlaceName.ifBlank { if (isBangla) "শেষ স্থান" else "End Point" },
                        coordText = endPt?.let { LocationHelper.formatCoords(it.latitude, it.longitude) } ?: "Indoor",
                        statsText = "${numFmt.format(session.steps)} • ${"%.2f".format(Locale.US, session.distanceKm)} km"
                    )
                )
            }

            rows.forEachIndexed { idx, row ->
                val neededH = if (row.noteText.isNotBlank()) 46f else 34f
                if (y + neededH > PDF_H - 120f) {
                    finishCurrentAndNewPage()
                }
                if (idx % 2 == 1) {
                    canvas.drawRect(
                        RectF(PDF_MARGIN, y - 10f, PDF_W - PDF_MARGIN, y + neededH - 12f),
                        Paint().apply { color = Color.parseColor("#F5F1E9") }
                    )
                }
                // Badge pill
                val pillRect = RectF(PDF_MARGIN + 4f, y - 7f, PDF_MARGIN + 64f, y + 10f)
                canvas.drawRoundRect(pillRect, 3f, 3f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = row.badgeColor })
                val bp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 7f
                    textAlign = Paint.Align.CENTER
                    typeface = Typeface.create(fonts.inter, Typeface.BOLD)
                }
                canvas.drawText(row.badge, pillRect.centerX(), pillRect.centerY() + 2.5f, bp)

                val bodyP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#1C1917")
                    textSize = 8.2f
                    typeface = fonts.pick(row.placeText, fonts.inter, bold = true)
                }
                val subP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#6B655D")
                    textSize = 7.3f
                    typeface = fonts.pick(row.noteText, fonts.inter)
                }
                canvas.drawText(row.timeText.take(20), PDF_MARGIN + 84f, y + 4f, subP)
                canvas.drawText(row.haltText, PDF_MARGIN + 188f, y + 4f, bodyP)
                canvas.drawText(row.placeText, PDF_MARGIN + 248f, y + 2f, bodyP)
                canvas.drawText(row.coordText, PDF_MARGIN + 248f, y + 13f, subP)
                canvas.drawText(row.statsText, PDF_W - PDF_MARGIN - 82f, y + 4f, subP)
                if (row.noteText.isNotBlank()) {
                    canvas.drawText("Note: ${row.noteText.take(56)}", PDF_MARGIN + 248f, y + 25f, subP)
                }
                y += neededH
                canvas.drawLine(
                    PDF_MARGIN, y - 10f, PDF_W - PDF_MARGIN, y - 10f,
                    Paint().apply { color = Color.parseColor("#E8E1D5"); strokeWidth = 0.6f }
                )
            }

            val hasDistricts = session.districtsVisited.isNotEmpty()
            val cardH = if (hasDistricts) 96f else 80f
            if (y + cardH + 16f > PDF_H - 42f) finishCurrentAndNewPage()
            y += 12f
            val sumRect = RectF(PDF_MARGIN, y, PDF_W - PDF_MARGIN, y + cardH)
            canvas.drawRoundRect(sumRect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#161B22") })
            val sumTitle = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_WALK
                textSize = 8.5f
                typeface = Typeface.create(fonts.inter, Typeface.BOLD)
            }
            val sumBody = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = TEXT_WHITE
                textSize = 10f
                typeface = fonts.inter
            }
            val sumSub = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = TEXT_MUTED
                textSize = 8.5f
                typeface = fonts.inter
            }
            canvas.drawText("WALK TOTALS & MOVING BREAKDOWN", sumRect.left + 16f, sumRect.top + 20f, sumTitle)
            canvas.drawText(
                "Moving: ${formatCompactDuration(session.movingTimeSec, false)}   •   Halt/Paused: ${formatCompactDuration(session.totalHaltSec, false)}   •   Total Time: ${FieldWalkTrackingService.formatWalkDuration(session.durationSec)}",
                sumRect.left + 16f, sumRect.top + 42f, sumBody
            )
            canvas.drawText(
                "Steps: ${numFmt.format(session.steps)}   •   Distance: ${"%.2f".format(Locale.US, session.distanceKm)} km   •   Calories: ${session.calories} kcal   •   Avg Pace: ${FieldWalkTrackingService.formatPace(session.avgPaceMinPerKm)}",
                sumRect.left + 16f, sumRect.top + 62f, sumSub
            )
            if (hasDistricts) {
                val dLine = "${if (isBangla) "অতিক্রান্ত জেলা/এলাকা: " else "Districts / Areas: "}${session.districtsVisited.joinToString(" → ")}"
                val dPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COLOR_ACCENT_CYAN
                    textSize = 8.2f
                    typeface = fonts.pick(dLine, fonts.inter, bold = true)
                }
                canvas.drawText(dLine.take(94), sumRect.left + 16f, sumRect.top + 81f, dPaint)
            }

            val fp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#6B655D")
                textSize = 8f
                typeface = fonts.inter
            }
            canvas.drawText("Page $pageNum", PDF_W - PDF_MARGIN - fp.measureText("Page $pageNum"), PDF_H - 22f, fp)
            doc.finishPage(currentPage)

            val out = pdfOutputFile(context, session.id)
            FileOutputStream(out).use { fos -> doc.writeTo(fos) }
            doc.close()
            out.absolutePath
        }
    }

    fun shareFile(context: Context, filePath: String, mimeType: String, chooserTitle: String): Result<Unit> {
        return runCatching {
            val file = File(filePath)
            require(file.exists()) { "File not found" }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, chooserTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }

    fun formatCompactDuration(totalSec: Long, isBangla: Boolean): String {
        val s = totalSec.coerceAtLeast(0L)
        val h = s / 3600L
        val m = (s % 3600L) / 60L
        val sec = s % 60L
        return when {
            h > 0L -> if (isBangla) "${h}ঘ ${m}মি" else "${h}h ${m}m"
            m > 0L && sec > 0L -> if (isBangla) "${m}মি ${sec}সে" else "${m}m ${sec}s"
            m > 0L -> if (isBangla) "$m মিনিট" else "$m min"
            else -> if (isBangla) "$sec সে." else "${sec}s"
        }
    }

    private fun drawPillBadge(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        alignRight: Boolean,
        accentDotColor: Int?,
        fonts: Fonts
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_WHITE
            textSize = 22f
            typeface = fonts.pick(text, fonts.inter, bold = true)
        }
        val tw = paint.measureText(text)
        val dotExtra = if (accentDotColor != null) 22f else 0f
        val padH = 22f
        val w = tw + padH * 2f + dotExtra
        val h = 48f
        val left = if (alignRight) x - w else x
        val rect = RectF(left, y, left + w, y + h)
        canvas.drawRoundRect(rect, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(210, 22, 27, 34) })
        canvas.drawRoundRect(
            rect, 24f, 24f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.4f
                color = Color.argb(110, 148, 163, 184)
            }
        )
        if (accentDotColor != null) {
            canvas.drawCircle(left + padH + 5f, rect.centerY(), 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentDotColor })
        }
        val baseline = rect.centerY() - ((paint.descent() + paint.ascent()) / 2f)
        canvas.drawText(text, left + padH + dotExtra, baseline, paint)
    }

    private fun drawRecapNodeDot(canvas: Canvas, x: Float, y: Float, radius: Float, ringColor: Int) {
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(95, Color.red(ringColor), Color.green(ringColor), Color.blue(ringColor))
        }
        canvas.drawCircle(x, y, radius + 9f, glow)
        canvas.drawCircle(x, y, radius + 3.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BG_DEEP })
        canvas.drawCircle(x, y, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = TEXT_WHITE })
        canvas.drawCircle(x, y, radius * 0.42f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ringColor })
    }

    private fun drawNonOverlappingLabel(
        canvas: Canvas,
        label: String,
        cx: Float,
        cy: Float,
        fonts: Fonts,
        placed: MutableList<RectF>,
        isPriority: Boolean
    ) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_WHITE
            textSize = 20f
            typeface = fonts.pick(label, fonts.inter, bold = true)
        }
        val tw = p.measureText(label)
        val th = 26f
        val pad = 8f
        val candidates = listOf(
            RectF(cx - tw / 2f - pad, cy - 48f, cx + tw / 2f + pad, cy - 48f + th + 6f),
            RectF(cx - tw / 2f - pad, cy + 20f, cx + tw / 2f + pad, cy + 20f + th + 6f),
            RectF(cx + 22f, cy - th / 2f - 3f, cx + 22f + tw + pad * 2f, cy + th / 2f + 3f),
            RectF(cx - 22f - tw - pad * 2f, cy - th / 2f - 3f, cx - 22f, cy + th / 2f + 3f)
        )
        val chosen = candidates.firstOrNull { cand ->
            cand.left >= 20f && cand.right <= POSTER_W - 20f &&
                cand.top >= 100f && cand.bottom <= 740f &&
                placed.none { RectF.intersects(it, cand) }
        } ?: if (isPriority) candidates.first() else return

        placed.add(RectF(chosen.left - 4f, chosen.top - 4f, chosen.right + 4f, chosen.bottom + 4f))
        canvas.drawRoundRect(chosen, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(185, 11, 15, 20) })
        val baseline = chosen.centerY() - ((p.descent() + p.ascent()) / 2f)
        canvas.drawText(label, chosen.left + pad, baseline, p)
    }
}
