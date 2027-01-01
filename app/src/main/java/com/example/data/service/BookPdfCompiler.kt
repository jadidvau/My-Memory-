package com.example.data.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.model.AppThemeId
import com.example.data.model.ExpenseCategory
import com.example.data.model.FieldSession
import com.example.data.model.Journey
import com.example.ui.theme.containsBangla
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BookChapterData(
    val chapterNumber: Int,
    val title: String,
    val dateLabel: String,
    val completedCount: Int,
    val totalCount: Int,
    val storyLines: List<String>,
    val checklistLines: List<Pair<Boolean, String>>,
    val locations: List<String>,
    val people: List<String>,
    val photoPaths: List<String>,
    val videoCount: Int,
    val expenseBdt: Double,
    val expenseByCategory: Map<ExpenseCategory, Double>
) {
    val wordCount: Int
        get() = storyLines.joinToString(" ").split(Regex("""\s+""")).count { it.isNotBlank() }
}

data class BookThemePalette(
    val paper: Int,
    val subtle: Int,
    val ink: Int,
    val muted: Int,
    val accent: Int,
    val hairline: Int,
    val positive: Int,
    val spine: Int
) {
    companion object {
        fun forTheme(themeId: AppThemeId): BookThemePalette = when (themeId) {
            AppThemeId.ALABASTER -> BookThemePalette(
                paper = Color.parseColor("#FAF8F3"),
                subtle = Color.parseColor("#F1ECE2"),
                ink = Color.parseColor("#1C1917"),
                muted = Color.parseColor("#6B655D"),
                accent = Color.parseColor("#8C6A3F"),
                hairline = Color.parseColor("#E1D9CC"),
                positive = Color.parseColor("#3E6B52"),
                spine = Color.parseColor("#2E261E")
            )
            AppThemeId.OBSIDIAN -> BookThemePalette(
                paper = Color.parseColor("#12151B"),
                subtle = Color.parseColor("#1B2029"),
                ink = Color.parseColor("#F2EFE9"),
                muted = Color.parseColor("#9DA3AE"),
                accent = Color.parseColor("#C5A367"),
                hairline = Color.parseColor("#2B313E"),
                positive = Color.parseColor("#6B9E80"),
                spine = Color.parseColor("#0A0C10")
            )
            AppThemeId.MIDNIGHT_FIELD -> BookThemePalette(
                paper = Color.parseColor("#0E1525"),
                subtle = Color.parseColor("#172138"),
                ink = Color.parseColor("#EDF0F7"),
                muted = Color.parseColor("#9AA8C4"),
                accent = Color.parseColor("#D8B36A"),
                hairline = Color.parseColor("#26365A"),
                positive = Color.parseColor("#5FA68B"),
                spine = Color.parseColor("#070C17")
            )
            AppThemeId.SAGE_BOTANICAL -> BookThemePalette(
                paper = Color.parseColor("#EFF3EE"),
                subtle = Color.parseColor("#E2EAE1"),
                ink = Color.parseColor("#1A271F"),
                muted = Color.parseColor("#526659"),
                accent = Color.parseColor("#2D5A43"),
                hairline = Color.parseColor("#CAD7C9"),
                positive = Color.parseColor("#2D6A4F"),
                spine = Color.parseColor("#1D3B2C")
            )
            AppThemeId.SEPIA_PARCHMENT -> BookThemePalette(
                paper = Color.parseColor("#F3EADB"),
                subtle = Color.parseColor("#E7D8C0"),
                ink = Color.parseColor("#2D1E14"),
                muted = Color.parseColor("#6F5642"),
                accent = Color.parseColor("#6E4125"),
                hairline = Color.parseColor("#D2BE9D"),
                positive = Color.parseColor("#3E6140"),
                spine = Color.parseColor("#3D2516")
            )
        }
    }
}

/**
 * Compiles a complete, multi-page print-ready hardcover-style PDF Book:
 * 1. Cover Page
 * 2. Table of Contents
 * 3. Overview Analytics Page (with rendered vector charts)
 * 4. Daily Chapters (story, pull-quote, structured notes, GPS, photo grid, checklist)
 * 5. Closing Reflection & Credits Page
 */
object BookPdfCompiler {
    private const val PAGE_W = 595
    private const val PAGE_H = 842
    private const val MARGIN = 44f
    private const val CONTENT_W = PAGE_W - MARGIN * 2f
    private const val BOTTOM_LIMIT = PAGE_H - 54f

    private val dateCompiledFmt = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())

    private class Fonts(context: Context) {
        val lora: Typeface = ResourcesCompat.getFont(context, R.font.lora) ?: Typeface.SERIF
        val inter: Typeface = ResourcesCompat.getFont(context, R.font.inter) ?: Typeface.SANS_SERIF
        val bangla: Typeface = ResourcesCompat.getFont(context, R.font.hind_siliguri) ?: Typeface.SANS_SERIF

        fun forText(text: String, preferred: Typeface, bold: Boolean = false, italic: Boolean = false): Typeface {
            val base = if (containsBangla(text)) bangla else preferred
            val style = when {
                bold && italic -> Typeface.BOLD_ITALIC
                bold -> Typeface.BOLD
                italic -> Typeface.ITALIC
                else -> Typeface.NORMAL
            }
            return Typeface.create(base, style)
        }
    }

    private class Writer(
        private val doc: PdfDocument,
        private val fonts: Fonts,
        private val palette: BookThemePalette,
        private val bookTitle: String
    ) {
        var pageNum = 0
        private var currentPage: PdfDocument.Page? = null
        lateinit var canvas: Canvas
        var y = MARGIN

        fun startPage(isCover: Boolean = false) {
            finishPage()
            pageNum++
            val info = PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create()
            val page = doc.startPage(info)
            currentPage = page
            canvas = page.canvas
            canvas.drawColor(palette.paper)
            y = MARGIN
            if (!isCover) {
                val frame = Paint().apply {
                    color = palette.hairline
                    strokeWidth = 0.7f
                }
                canvas.drawLine(MARGIN, PAGE_H - 36f, PAGE_W - MARGIN, PAGE_H - 36f, frame)
                val footer = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = palette.muted
                    textSize = 8.5f
                    typeface = fonts.forText(bookTitle, fonts.inter)
                }
                canvas.drawText(bookTitle.take(48), MARGIN, PAGE_H - 22f, footer)
                val numTxt = pageNum.toString()
                canvas.drawText(numTxt, PAGE_W - MARGIN - footer.measureText(numTxt), PAGE_H - 22f, footer)
            }
        }

        fun ensureSpace(needed: Float) {
            if (y + needed > BOTTOM_LIMIT) startPage()
        }

        fun drawRule(stroke: Float = 0.8f, topGap: Float = 6f, bottomGap: Float = 10f) {
            y += topGap
            ensureSpace(bottomGap + 4f)
            canvas.drawLine(MARGIN, y, PAGE_W - MARGIN, y, Paint().apply {
                color = palette.hairline
                strokeWidth = stroke
            })
            y += bottomGap
        }

        fun drawText(
            text: String,
            size: Float,
            color: Int = palette.ink,
            preferred: Typeface = fonts.inter,
            bold: Boolean = false,
            italic: Boolean = false,
            lineSpacingMult: Float = 1.28f,
            bottomGap: Float = 6f,
            maxWidth: Float = CONTENT_W,
            startX: Float = MARGIN
        ) {
            if (text.isBlank()) return
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = size
                this.color = color
                typeface = fonts.forText(text, preferred, bold, italic)
            }
            val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, maxWidth.toInt().coerceAtLeast(10))
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(0f, lineSpacingMult)
                .setIncludePad(false)
                .build()
            if (layout.height <= BOTTOM_LIMIT - MARGIN) {
                ensureSpace(layout.height + bottomGap)
                canvas.save()
                canvas.translate(startX, y)
                layout.draw(canvas)
                canvas.restore()
                y += layout.height + bottomGap
            } else {
                for (line in 0 until layout.lineCount) {
                    val lh = (layout.getLineBottom(line) - layout.getLineTop(line)).toFloat()
                    ensureSpace(lh)
                    val s = layout.getLineStart(line)
                    val e = layout.getLineEnd(line)
                    canvas.drawText(text.substring(s, e).trimEnd('\n'), startX, y - paint.ascent(), paint)
                    y += lh * lineSpacingMult.coerceAtLeast(1f)
                }
                y += bottomGap
            }
        }

        fun drawPullQuote(quote: String) {
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = 11.5f
                color = palette.ink
                typeface = fonts.forText(quote, fonts.lora, italic = true)
            }
            val innerW = (CONTENT_W - 36f).toInt().coerceAtLeast(20)
            val layout = StaticLayout.Builder.obtain("“$quote”", 0, quote.length + 2, paint, innerW)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(0f, 1.35f)
                .setIncludePad(false)
                .build()
            val boxH = layout.height + 22f
            ensureSpace(boxH + 10f)
            val rect = RectF(MARGIN, y, PAGE_W - MARGIN, y + boxH)
            canvas.drawRoundRect(rect, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.subtle })
            canvas.drawRect(MARGIN, y + 6f, MARGIN + 3.5f, y + boxH - 6f, Paint().apply { color = palette.accent })
            canvas.save()
            canvas.translate(MARGIN + 18f, y + 11f)
            layout.draw(canvas)
            canvas.restore()
            y += boxH + 12f
        }

        fun drawPhotoGrid(paths: List<String>) {
            if (paths.isEmpty()) return
            val gap = 10f
            val colW = (CONTENT_W - gap) / 2f
            val cellH = colW * 0.68f
            paths.chunked(2).forEach { pair ->
                ensureSpace(cellH + 16f)
                pair.forEachIndexed { idx, path ->
                    val bmp = decodeSampledBitmap(path, 720, 520) ?: return@forEachIndexed
                    try {
                        val left = MARGIN + idx * (colW + gap)
                        val frame = RectF(left, y, left + colW, y + cellH)
                        canvas.drawRect(frame, Paint().apply { color = palette.subtle })
                        val aspect = bmp.width.toFloat() / bmp.height.toFloat().coerceAtLeast(1f)
                        val targetAspect = colW / cellH
                        val srcRect = if (aspect > targetAspect) {
                            val cropW = (bmp.height * targetAspect).toInt()
                            val sx = (bmp.width - cropW) / 2
                            android.graphics.Rect(sx, 0, sx + cropW, bmp.height)
                        } else {
                            val cropH = (bmp.width / targetAspect).toInt()
                            val sy = (bmp.height - cropH) / 2
                            android.graphics.Rect(0, sy, bmp.width, sy + cropH)
                        }
                        canvas.drawBitmap(bmp, srcRect, frame, Paint(Paint.FILTER_BITMAP_FLAG))
                        canvas.drawRect(frame, Paint().apply {
                            color = palette.hairline
                            style = Paint.Style.STROKE
                            strokeWidth = 0.8f
                        })
                    } finally {
                        bmp.recycle()
                    }
                }
                y += cellH + 12f
            }
        }

        fun finishPage() {
            currentPage?.let { doc.finishPage(it) }
            currentPage = null
        }
    }

    fun chaptersFromFieldSessions(sessions: List<FieldSession>, isBangla: Boolean): List<BookChapterData> {
        val grouped = sessions.sortedWith(compareBy({ it.dayNumber }, { it.sortOrder })).groupBy { it.dayNumber }
        return grouped.entries.sortedBy { it.key }.map { (dayNum, dayList) ->
            val label = dayList.firstOrNull()?.dayLabel ?: "Day $dayNum"
            val storyLines = dayList.mapNotNull { s ->
                val parts = buildList {
                    if (s.notes.isNotBlank()) add(s.notes.trim())
                    if (s.areaVillage.isNotBlank()) add("${if (isBangla) "এলাকা" else "Area"}: ${s.areaVillage}")
                    if (s.personMet.isNotBlank()) add("${if (isBangla) "সাক্ষাৎ" else "Met"}: ${s.personMet}")
                    if (s.keyObservation.isNotBlank()) add("${if (isBangla) "পর্যবেক্ষণ" else "Observation"}: ${s.keyObservation}")
                    if (s.actionItem.isNotBlank()) add("${if (isBangla) "করণীয়" else "Action"}: ${s.actionItem}")
                }
                if (parts.isEmpty()) null else "${s.title} (${s.startTimeLabel})\n${parts.joinToString(" • ")}"
            }
            val expMap = mutableMapOf<ExpenseCategory, Double>()
            dayList.filter { it.expenseBdt > 0.0 }.forEach { s ->
                val inferred = SmartJournalParser.analyze("${s.title} ${s.expenseNote} ${s.expenseBdt.toInt()} tk")
                val cat = inferred.extractedExpenses.firstOrNull()?.category ?: ExpenseCategory.OTHER
                expMap[cat] = (expMap[cat] ?: 0.0) + s.expenseBdt
            }
            val locs = dayList.mapNotNull { s ->
                when {
                    !s.locationName.isNullOrBlank() && s.latitude != null && s.longitude != null ->
                        "${s.locationName} (${String.format(Locale.US, "%.3f, %.3f", s.latitude, s.longitude)})"
                    !s.locationName.isNullOrBlank() -> s.locationName
                    s.areaVillage.isNotBlank() -> s.areaVillage
                    else -> null
                }
            }.distinct()
            val people = dayList.flatMap {
                buildList {
                    addAll(it.people)
                    if (it.personMet.isNotBlank()) add(it.personMet.trim())
                }
            }.distinctBy { it.lowercase() }

            BookChapterData(
                chapterNumber = dayNum,
                title = if (isBangla) "দিন $dayNum — $label" else "Day $dayNum — $label",
                dateLabel = label,
                completedCount = dayList.count { it.isCompleted },
                totalCount = dayList.size,
                storyLines = storyLines,
                checklistLines = dayList.map { it.isCompleted to "${it.startTimeLabel}  ${it.title}" },
                locations = locs,
                people = people,
                photoPaths = dayList.flatMap { it.photoPaths },
                videoCount = dayList.sumOf { it.videoPaths.size },
                expenseBdt = dayList.sumOf { it.expenseBdt },
                expenseByCategory = expMap
            )
        }
    }

    fun chaptersFromJourney(journey: Journey): List<BookChapterData> {
        val fmt = SimpleDateFormat("EEE, d MMM yyyy", Locale.getDefault())
        val nodes = journey.nodes.sortedWith(compareBy({ it.sortOrder }, { it.arrivedAt }))
        val byDay = nodes.groupBy { fmt.format(Date(it.arrivedAt)) }
        if (byDay.isEmpty()) return emptyList()
        return byDay.entries.mapIndexed { idx, (dayLabel, dayNodes) ->
            val nodeIds = dayNodes.map { it.id }.toSet()
            val dayExpenses = journey.expenses.filter { it.nodeId in nodeIds }
            val expMap = mutableMapOf<ExpenseCategory, Double>()
            dayExpenses.forEach { e -> expMap[e.category] = (expMap[e.category] ?: 0.0) + e.amountBdt }
            BookChapterData(
                chapterNumber = idx + 1,
                title = "Day ${idx + 1} — $dayLabel",
                dateLabel = dayLabel,
                completedCount = dayNodes.size,
                totalCount = dayNodes.size,
                storyLines = dayNodes.mapNotNull { n ->
                    if (n.notes.isBlank()) null else "${n.title}\n${n.notes.trim()}"
                },
                checklistLines = dayNodes.map { true to "${it.title}${if (it.placeName.isNotBlank()) " — ${it.placeName}" else ""}" },
                locations = dayNodes.mapNotNull { n ->
                    when {
                        n.placeName.isNotBlank() && n.latitude != null && n.longitude != null ->
                            "${n.placeName} (${String.format(Locale.US, "%.3f, %.3f", n.latitude, n.longitude)})"
                        n.placeName.isNotBlank() -> n.placeName
                        else -> null
                    }
                }.distinct(),
                people = dayNodes.flatMap { it.people }.distinctBy { it.lowercase() },
                photoPaths = dayNodes.flatMap { it.photoPaths },
                videoCount = dayNodes.sumOf { it.videoPaths.size },
                expenseBdt = dayExpenses.sumOf { it.amountBdt },
                expenseByCategory = expMap
            )
        }
    }

    suspend fun compileBookPdf(
        context: Context,
        bookTitle: String,
        authorName: String,
        dateSpan: String,
        themeId: AppThemeId,
        chapters: List<BookChapterData>,
        extraExpenses: Map<ExpenseCategory, Double> = emptyMap(),
        isBangla: Boolean = false,
        weatherStamp: String = ""
    ): Result<File> = withContext(Dispatchers.IO) {
        val doc = PdfDocument()
        try {
            val fonts = Fonts(context)
            val palette = BookThemePalette.forTheme(themeId)
            val writer = Writer(doc, fonts, palette, bookTitle.ifBlank { "Perfect Memory" })

            val totalPhotos = chapters.sumOf { it.photoPaths.size }
            val totalVideos = chapters.sumOf { it.videoCount }
            val totalWords = chapters.sumOf { it.wordCount }
            val combinedExpenses = mutableMapOf<ExpenseCategory, Double>()
            if (extraExpenses.isNotEmpty()) {
                extraExpenses.forEach { (k, v) -> combinedExpenses[k] = (combinedExpenses[k] ?: 0.0) + v }
            } else {
                chapters.forEach { ch ->
                    ch.expenseByCategory.forEach { (k, v) -> combinedExpenses[k] = (combinedExpenses[k] ?: 0.0) + v }
                }
            }
            val totalBdt = combinedExpenses.values.sum()
            val allLocations = chapters.flatMap { it.locations }.distinct()

            // 1. Hardcover-style Cover Page
            writer.startPage(isCover = true)
            val c = writer.canvas
            c.drawRect(0f, 0f, 22f, PAGE_H.toFloat(), Paint().apply { color = palette.spine })
            val outerFrame = Paint().apply {
                color = palette.accent
                style = Paint.Style.STROKE
                strokeWidth = 1.6f
            }
            val innerFrame = Paint().apply {
                color = palette.hairline
                style = Paint.Style.STROKE
                strokeWidth = 0.8f
            }
            c.drawRect(44f, 44f, PAGE_W - 44f, PAGE_H - 44f, outerFrame)
            c.drawRect(52f, 52f, PAGE_W - 52f, PAGE_H - 52f, innerFrame)

            writer.y = 210f
            writer.drawText(
                text = if (isBangla) "পারফেক্ট মেমরি • সম্পূর্ণ স্মৃতিগ্রন্থ" else "PERFECT MEMORY  •  COMPLETE EDITION",
                size = 10f,
                color = palette.accent,
                preferred = fonts.inter,
                bold = true,
                bottomGap = if (weatherStamp.isNotBlank()) 6f else 16f,
                startX = 76f,
                maxWidth = PAGE_W - 152f
            )
            if (weatherStamp.isNotBlank()) {
                writer.drawText(
                    text = weatherStamp,
                    size = 9.5f,
                    color = palette.muted,
                    preferred = fonts.inter,
                    bottomGap = 14f,
                    startX = 76f,
                    maxWidth = PAGE_W - 152f
                )
            }
            c.drawLine(76f, writer.y, 168f, writer.y, Paint().apply { color = palette.accent; strokeWidth = 2.2f })
            writer.y += 28f

            writer.drawText(
                text = bookTitle.ifBlank { LfeScheduleTemplate.PROGRAM_CODE },
                size = 34f,
                color = palette.ink,
                preferred = fonts.lora,
                bold = true,
                lineSpacingMult = 1.2f,
                bottomGap = 14f,
                startX = 76f,
                maxWidth = PAGE_W - 152f
            )
            writer.drawText(
                text = dateSpan,
                size = 13f,
                color = palette.muted,
                preferred = fonts.inter,
                bottomGap = 20f,
                startX = 76f,
                maxWidth = PAGE_W - 152f
            )
            if (authorName.isNotBlank()) {
                writer.drawText(
                    text = if (isBangla) "লেখক: $authorName" else "By $authorName",
                    size = 14f,
                    color = palette.accent,
                    preferred = fonts.lora,
                    italic = true,
                    bottomGap = 8f,
                    startX = 76f,
                    maxWidth = PAGE_W - 152f
                )
            }

            // Cover stats footer box
            val boxTop = PAGE_H - 196f
            c.drawRoundRect(
                RectF(76f, boxTop, PAGE_W - 76f, boxTop + 92f),
                8f,
                8f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.subtle }
            )
            writer.y = boxTop + 20f
            val summaryLine = "${chapters.size} ${if (isBangla) "দিন" else "Chapters"}  •  $totalPhotos ${if (isBangla) "ছবি" else "Photos"}  •  $totalVideos ${if (isBangla) "ভিডিও" else "Videos"}"
            writer.drawText(summaryLine, size = 11f, color = palette.ink, bold = true, startX = 96f, maxWidth = PAGE_W - 192f, bottomGap = 8f)
            val costLine = if (totalBdt > 0.0) "৳ ${PdfBookExporter.formatBdt(totalBdt)}  •  $totalWords ${if (isBangla) "শব্দ" else "words"}" else "$totalWords ${if (isBangla) "শব্দ" else "words"}"
            writer.drawText(costLine, size = 10.5f, color = palette.muted, startX = 96f, maxWidth = PAGE_W - 192f, bottomGap = 4f)

            // 2. Table of Contents
            writer.startPage()
            writer.drawText(if (isBangla) "সূচিপত্র" else "CONTENTS", size = 10f, color = palette.accent, bold = true, bottomGap = 4f)
            writer.drawText(if (isBangla) "সূচিপত্র ও অধ্যায় তালিকা" else "Table of Contents", size = 24f, preferred = fonts.lora, bold = true, bottomGap = 14f)
            writer.drawRule(stroke = 1f, topGap = 0f, bottomGap = 14f)

            // Static TOC rows (Analytics + Days + Closing)
            drawTocRow(writer, fonts, palette, if (isBangla) "সফরের সারসংক্ষেপ ও চার্ট" else "Overview & Analytics", "p. 3")
            var estimatedPage = 4
            chapters.forEach { ch ->
                val meta = if (isBangla) "${ch.completedCount}/${ch.totalCount} • ${ch.photoPaths.size} ছবি" else "${ch.completedCount}/${ch.totalCount} • ${ch.photoPaths.size} photos"
                drawTocRow(writer, fonts, palette, ch.title, "$meta  •  p. $estimatedPage")
                estimatedPage += if (ch.photoPaths.size > 2) 2 else 1
            }
            drawTocRow(writer, fonts, palette, if (isBangla) "সমাপ্তি ও ক্রেডিট" else "Closing Reflections & Credits", "Final Page")

            // 3. Overview Analytics Page (with rendered Canvas charts!)
            writer.startPage()
            writer.drawText(if (isBangla) "বিশ্লেষণ" else "OVERVIEW ANALYTICS", size = 10f, color = palette.accent, bold = true, bottomGap = 4f)
            writer.drawText(if (isBangla) "সফরের সামগ্রিক চিত্র" else "Journey at a Glance", size = 23f, preferred = fonts.lora, bold = true, bottomGap = 16f)

            // KPI row
            val kpis = listOf(
                Triple(chapters.count { it.storyLines.isNotEmpty() || it.photoPaths.isNotEmpty() || it.completedCount > 0 }.toString(), if (isBangla) "সক্রিয় দিন" else "Days Captured", palette.accent),
                Triple("$totalPhotos / $totalVideos", if (isBangla) "ছবি / ভিডিও" else "Photos / Videos", palette.positive),
                Triple("৳${PdfBookExporter.formatBdt(totalBdt)}", if (isBangla) "মোট খরচ" else "Total Spent", palette.accent),
                Triple("$totalWords", if (isBangla) "মোট শব্দ" else "Words Written", palette.positive)
            )
            val tileGap = 10f
            val tileW = (CONTENT_W - tileGap * 3) / 4f
            val tileY = writer.y
            kpis.forEachIndexed { idx, (value, label, accentCol) ->
                val left = MARGIN + idx * (tileW + tileGap)
                val rect = RectF(left, tileY, left + tileW, tileY + 68f)
                writer.canvas.drawRoundRect(rect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.subtle })
                writer.canvas.drawRoundRect(rect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = palette.hairline
                    style = Paint.Style.STROKE
                    strokeWidth = 0.8f
                })
                val vPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = accentCol
                    textSize = 15f
                    typeface = fonts.forText(value, fonts.lora, bold = true)
                }
                val lPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = palette.muted
                    textSize = 8.5f
                    typeface = fonts.forText(label, fonts.inter)
                }
                writer.canvas.drawText(value, left + 10f, tileY + 32f, vPaint)
                writer.canvas.drawText(label, left + 10f, tileY + 52f, lPaint)
            }
            writer.y = tileY + 88f

            // Daily Activity Bar Chart (Days 1..N)
            if (chapters.isNotEmpty()) {
                writer.drawText(
                    text = if (isBangla) "দিনভিত্তিক কার্যক্রম (সম্পন্ন + ছবি + নোট)" else "Daily Activity Across Chapters",
                    size = 12f,
                    preferred = fonts.lora,
                    bold = true,
                    bottomGap = 10f
                )
                val chartH = 128f
                val chartTop = writer.y
                val chartRect = RectF(MARGIN, chartTop, PAGE_W - MARGIN, chartTop + chartH)
                writer.canvas.drawRoundRect(chartRect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.subtle })
                val maxScore = chapters.maxOf { (it.completedCount + it.photoPaths.size + it.storyLines.size).coerceAtLeast(1) }.toFloat()
                val slotW = (CONTENT_W - 36f) / chapters.size.coerceAtLeast(1)
                val barW = (slotW * 0.56f).coerceIn(8f, 28f)
                val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = palette.muted
                    textSize = 8f
                    typeface = fonts.inter
                    textAlign = Paint.Align.CENTER
                }
                chapters.forEachIndexed { idx, ch ->
                    val score = (ch.completedCount + ch.photoPaths.size + ch.storyLines.size).toFloat()
                    val hFrac = (score / maxScore).coerceIn(0.05f, 1f)
                    val cx = MARGIN + 18f + idx * slotW + slotW / 2f
                    val bh = (chartH - 36f) * hFrac
                    val barRect = RectF(cx - barW / 2f, chartTop + chartH - 22f - bh, cx + barW / 2f, chartTop + chartH - 22f)
                    writer.canvas.drawRoundRect(barRect, 3f, 3f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = if (ch.storyLines.isNotEmpty() || ch.photoPaths.isNotEmpty()) palette.accent else palette.hairline
                    })
                    writer.canvas.drawText("D${ch.chapterNumber}", cx, chartTop + chartH - 8f, labelPaint)
                }
                writer.y = chartTop + chartH + 20f
            }

            // Category Expense Breakdown Horizontal Bars
            if (totalBdt > 0.0) {
                writer.drawText(
                    text = if (isBangla) "খাতভিত্তিক খরচের চার্ট" else "Expense Category Breakdown (৳)",
                    size = 12f,
                    preferred = fonts.lora,
                    bold = true,
                    bottomGap = 10f
                )
                val sortedCats = combinedExpenses.entries.filter { it.value > 0.0 }.sortedByDescending { it.value }
                sortedCats.forEachIndexed { idx, (cat, sum) ->
                    writer.ensureSpace(28f)
                    val frac = (sum / totalBdt).toFloat().coerceIn(0.03f, 1f)
                    val catText = "${catName(cat, isBangla)}"
                    val amtText = "৳ ${PdfBookExporter.formatBdt(sum)} (${((sum / totalBdt) * 100).toInt()}%)"
                    val pLeft = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = palette.ink
                        textSize = 10f
                        typeface = fonts.forText(catText, fonts.inter)
                    }
                    val pRight = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = palette.muted
                        textSize = 9.5f
                        typeface = fonts.inter
                    }
                    writer.canvas.drawText(catText, MARGIN, writer.y + 10f, pLeft)
                    writer.canvas.drawText(amtText, PAGE_W - MARGIN - pRight.measureText(amtText), writer.y + 10f, pRight)
                    writer.y += 14f
                    val track = RectF(MARGIN, writer.y, PAGE_W - MARGIN, writer.y + 8f)
                    writer.canvas.drawRoundRect(track, 4f, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.subtle })
                    val fill = RectF(MARGIN, writer.y, MARGIN + CONTENT_W * frac, writer.y + 8f)
                    writer.canvas.drawRoundRect(fill, 4f, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = if (idx % 2 == 0) palette.accent else palette.positive
                    })
                    writer.y += 18f
                }
            }

            if (allLocations.isNotEmpty()) {
                writer.drawRule(topGap = 10f, bottomGap = 12f)
                writer.drawText(if (isBangla) "রুট সারসংক্ষেপ" else "Route Summary", size = 12f, preferred = fonts.lora, bold = true, bottomGap = 6f)
                writer.drawText(allLocations.take(16).joinToString("  →  "), size = 9.5f, color = palette.muted, lineSpacingMult = 1.45f, bottomGap = 10f)
            }

            // 4. Chapters (Day 1 to Day N)
            chapters.forEach { ch ->
                writer.startPage()
                writer.drawText(
                    text = if (isBangla) "অধ্যায় ${ch.chapterNumber}  •  ${ch.dateLabel}" else "CHAPTER ${ch.chapterNumber}  •  ${ch.dateLabel}",
                    size = 9.5f,
                    color = palette.accent,
                    bold = true,
                    bottomGap = 4f
                )
                writer.drawText(ch.title, size = 22f, preferred = fonts.lora, bold = true, bottomGap = 6f)
                val chapterMeta = buildString {
                    append("${ch.completedCount}/${ch.totalCount} ${if (isBangla) "সম্পন্ন" else "completed"}")
                    if (ch.expenseBdt > 0.0) append("  •  ৳ ${PdfBookExporter.formatBdt(ch.expenseBdt)}")
                    if (ch.wordCount > 0) append("  •  ${ch.wordCount} ${if (isBangla) "শব্দ" else "words"}")
                }
                writer.drawText(chapterMeta, size = 10f, color = palette.muted, bottomGap = 8f)
                writer.drawRule(stroke = 1f, topGap = 0f, bottomGap = 12f)

                val fullStory = ch.storyLines.joinToString("\n")
                val quote = SmartJournalParser.pickBestPullQuote(fullStory)
                if (!quote.isNullOrBlank()) {
                    writer.drawPullQuote(quote)
                }

                if (ch.people.isNotEmpty()) {
                    val pPrefix = if (isBangla) "সাথে: " else "Companions: "
                    writer.drawText(pPrefix + ch.people.joinToString(", "), size = 9.5f, color = palette.muted, bottomGap = 6f)
                }
                if (ch.locations.isNotEmpty()) {
                    writer.drawText("📍 " + ch.locations.joinToString("  •  "), size = 9.5f, color = palette.accent, bottomGap = 10f)
                }

                ch.storyLines.forEach { para ->
                    writer.drawText(para, size = 10.6f, color = palette.ink, lineSpacingMult = 1.42f, bottomGap = 9f)
                }

                if (ch.photoPaths.isNotEmpty()) {
                    writer.drawText(if (isBangla) "ছবির গ্যালারি" else "PHOTO SPREAD", size = 9f, color = palette.accent, bold = true, bottomGap = 6f)
                    writer.drawPhotoGrid(ch.photoPaths)
                }

                if (ch.checklistLines.isNotEmpty()) {
                    writer.drawRule(stroke = 0.6f, topGap = 6f, bottomGap = 8f)
                    writer.drawText(if (isBangla) "সেশন তালিকা" else "SESSION CHECKLIST", size = 9f, color = palette.muted, bold = true, bottomGap = 4f)
                    ch.checklistLines.forEach { (done, line) ->
                        val mark = if (done) "✓" else "○"
                        writer.drawText(
                            text = "$mark  $line",
                            size = 9.5f,
                            color = if (done) palette.positive else palette.muted,
                            bottomGap = 3f
                        )
                    }
                }
            }

            // 5. Closing Reflection & Credits Page
            writer.startPage()
            writer.y = 240f
            writer.canvas.drawLine(PAGE_W / 2f - 48f, writer.y, PAGE_W / 2f + 48f, writer.y, Paint().apply { color = palette.accent; strokeWidth = 1.5f })
            writer.y += 28f
            writer.drawText(
                text = if (isBangla) "সমাপ্তি ও কৃতজ্ঞতা" else "CLOSING & CREDITS",
                size = 10f,
                color = palette.accent,
                bold = true,
                startX = 76f,
                maxWidth = PAGE_W - 152f,
                bottomGap = 12f
            )
            writer.drawText(
                text = if (isBangla) "প্রতিটি পথ, প্রতিটি মানুষ ও প্রতিটি মুহূর্তই একটি অমলিন স্মৃতি।" else "Every road, every companion, and every quiet moment becomes a chapter worth keeping.",
                size = 20f,
                preferred = fonts.lora,
                italic = true,
                lineSpacingMult = 1.4f,
                startX = 76f,
                maxWidth = PAGE_W - 152f,
                bottomGap = 24f
            )
            writer.drawRule(stroke = 0.8f, topGap = 8f, bottomGap = 18f)
            if (authorName.isNotBlank()) {
                writer.drawText("${if (isBangla) "সংকলক" else "Compiled by"}: $authorName", size = 11.5f, color = palette.ink, bold = true, startX = 76f, maxWidth = PAGE_W - 152f, bottomGap = 6f)
            }
            writer.drawText("${if (isBangla) "তারিখ" else "Date compiled"}: ${dateCompiledFmt.format(Date())}", size = 10.5f, color = palette.muted, startX = 76f, maxWidth = PAGE_W - 152f, bottomGap = 6f)
            writer.drawText("Perfect Memory  •  Offline Archival Book Edition", size = 10f, color = palette.muted, startX = 76f, maxWidth = PAGE_W - 152f, bottomGap = 6f)

            writer.finishPage()

            val dir = File(context.cacheDir, "pdf_exports").apply { mkdirs() }
            val safe = bookTitle.replace(Regex("[^a-zA-Z0-9\\u0980-\\u09FF._-]"), "_").trim('_').ifBlank { "12Day_Book" }.take(40)
            val file = File(dir, "${safe}_${System.currentTimeMillis() / 1000}.pdf")
            FileOutputStream(file).use { out ->
                doc.writeTo(out)
                out.flush()
            }
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            doc.close()
        }
    }

    private fun drawTocRow(writer: Writer, fonts: Fonts, palette: BookThemePalette, title: String, rightMeta: String) {
        writer.ensureSpace(24f)
        val rightPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 9.5f
            color = palette.accent
            typeface = fonts.forText(rightMeta, fonts.inter)
        }
        val rw = rightPaint.measureText(rightMeta)
        writer.canvas.drawText(rightMeta, PAGE_W - MARGIN - rw, writer.y + 11f, rightPaint)
        writer.drawText(
            text = title,
            size = 11f,
            color = palette.ink,
            preferred = fonts.lora,
            maxWidth = CONTENT_W - rw - 16f,
            bottomGap = 8f
        )
    }

    private fun catName(cat: ExpenseCategory, isBangla: Boolean): String = when (cat) {
        ExpenseCategory.TRANSPORT -> if (isBangla) "যাতায়াত" else "Transport"
        ExpenseCategory.FOOD -> if (isBangla) "খাবার" else "Food"
        ExpenseCategory.STAY -> if (isBangla) "থাকা" else "Stay"
        ExpenseCategory.TICKET -> if (isBangla) "টিকিট" else "Ticket"
        ExpenseCategory.OTHER -> if (isBangla) "অন্যান্য" else "Other"
    }

    private fun decodeSampledBitmap(path: String, reqW: Int, reqH: Int): Bitmap? {
        return try {
            val file = File(path)
            if (!file.exists()) return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            var inSample = 1
            if (bounds.outHeight > reqH || bounds.outWidth > reqW) {
                val halfH = bounds.outHeight / 2
                val halfW = bounds.outWidth / 2
                while ((halfH / inSample) >= reqH && (halfW / inSample) >= reqW) inSample *= 2
            }
            BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = inSample })
        } catch (_: Exception) {
            null
        }
    }
}
