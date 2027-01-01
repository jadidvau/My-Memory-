package com.example.data.service

import android.content.Context
import android.content.Intent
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
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.model.BlockType
import com.example.data.model.ExpenseCategory
import com.example.data.model.FieldSession
import com.example.data.model.Journey
import com.example.data.model.JourneyNodeRole
import com.example.data.model.MemoryEntry
import com.example.data.model.Notebook
import com.example.data.model.moodById
import com.example.ui.theme.containsBangla
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfBookExporter {
    private const val PAGE_W = 595 // A4 width (pt)
    private const val PAGE_H = 842 // A4 height (pt)
    private const val MARGIN = 44f
    private const val CONTENT_W = PAGE_W - (MARGIN * 2f)
    private const val BOTTOM_LIMIT = PAGE_H - 54f

    private val COLOR_PAPER = Color.parseColor("#FAF8F3")
    private val COLOR_SUBTLE = Color.parseColor("#F1ECE2")
    private val COLOR_INK = Color.parseColor("#1C1917")
    private val COLOR_MUTED = Color.parseColor("#6B655D")
    private val COLOR_ACCENT = Color.parseColor("#8C6A3F")
    private val COLOR_HAIRLINE = Color.parseColor("#E1D9CC")
    private val COLOR_POSITIVE = Color.parseColor("#3D6B4F")

    private val dateFull = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
    private val dateTime = SimpleDateFormat("dd MMM yyyy • hh:mm a", Locale.getDefault())

    private class Fonts(context: Context) {
        val lora: Typeface = ResourcesCompat.getFont(context, R.font.lora) ?: Typeface.SERIF
        val inter: Typeface = ResourcesCompat.getFont(context, R.font.inter) ?: Typeface.SANS_SERIF
        val bangla: Typeface = ResourcesCompat.getFont(context, R.font.hind_siliguri) ?: Typeface.SANS_SERIF

        fun forText(text: String, preferred: Typeface, bold: Boolean = false): Typeface {
            val base = if (containsBangla(text)) bangla else preferred
            return if (bold) Typeface.create(base, Typeface.BOLD) else base
        }
    }

    private class PdfWriter(private val doc: PdfDocument, private val fonts: Fonts) {
        var pageNumber = 0
        private var currentPage: PdfDocument.Page? = null
        lateinit var canvas: Canvas
        var y = MARGIN

        fun startPage(isCover: Boolean = false) {
            finishPage()
            pageNumber++
            val info = PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNumber).create()
            val page = doc.startPage(info)
            currentPage = page
            canvas = page.canvas
            // Warm alabaster editorial background
            canvas.drawColor(COLOR_PAPER)
            y = MARGIN
            if (!isCover) {
                val framePaint = Paint().apply {
                    color = COLOR_HAIRLINE
                    strokeWidth = 0.7f
                    style = Paint.Style.STROKE
                }
                canvas.drawLine(MARGIN, PAGE_H - 36f, PAGE_W - MARGIN, PAGE_H - 36f, framePaint)
                val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COLOR_MUTED
                    textSize = 8.5f
                    typeface = fonts.inter
                }
                canvas.drawText("Perfect Memory", MARGIN, PAGE_H - 22f, footerPaint)
                val numText = pageNumber.toString()
                canvas.drawText(numText, PAGE_W - MARGIN - footerPaint.measureText(numText), PAGE_H - 22f, footerPaint)
            }
        }

        fun ensureSpace(heightNeeded: Float) {
            if (y + heightNeeded > BOTTOM_LIMIT) {
                startPage()
            }
        }

        fun drawRule(color: Int = COLOR_HAIRLINE, stroke: Float = 0.8f, topGap: Float = 6f, bottomGap: Float = 10f) {
            y += topGap
            ensureSpace(bottomGap + 4f)
            val paint = Paint().apply {
                this.color = color
                strokeWidth = stroke
            }
            canvas.drawLine(MARGIN, y, PAGE_W - MARGIN, y, paint)
            y += bottomGap
        }

        fun drawText(
            text: String,
            size: Float,
            color: Int = COLOR_INK,
            preferred: Typeface = fonts.inter,
            bold: Boolean = false,
            lineSpacingMult: Float = 1.25f,
            bottomGap: Float = 6f,
            maxWidth: Float = CONTENT_W,
            startX: Float = MARGIN
        ) {
            if (text.isBlank()) return
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = size
                this.color = color
                typeface = fonts.forText(text, preferred, bold)
            }
            val layout = buildStaticLayout(text, paint, maxWidth.toInt().coerceAtLeast(10), lineSpacingMult)
            if (layout.height <= BOTTOM_LIMIT - MARGIN) {
                ensureSpace(layout.height + bottomGap)
                canvas.save()
                canvas.translate(startX, y)
                layout.draw(canvas)
                canvas.restore()
                y += layout.height + bottomGap
            } else {
                // Paginate very long paragraphs line by line
                for (line in 0 until layout.lineCount) {
                    val lineTop = layout.getLineTop(line)
                    val lineBottom = layout.getLineBottom(line)
                    val lineH = (lineBottom - lineTop).toFloat()
                    ensureSpace(lineH)
                    val s = layout.getLineStart(line)
                    val e = layout.getLineEnd(line)
                    val lineStr = text.substring(s, e).trimEnd('\n')
                    canvas.drawText(lineStr, startX, y - paint.ascent(), paint)
                    y += lineH * lineSpacingMult.coerceAtLeast(1f)
                }
                y += bottomGap
            }
        }

        fun drawScaledPhoto(filePath: String, caption: String = "", maxHeight: Float = 240f) {
            val bmp = decodeSampledBitmap(filePath, 960, 720) ?: return
            try {
                val aspect = bmp.width.toFloat() / bmp.height.toFloat().coerceAtLeast(1f)
                var drawW = CONTENT_W
                var drawH = drawW / aspect
                if (drawH > maxHeight) {
                    drawH = maxHeight
                    drawW = drawH * aspect
                }
                val captionSpace = if (caption.isNotBlank()) 18f else 0f
                ensureSpace(drawH + captionSpace + 18f)

                val left = MARGIN + (CONTENT_W - drawW) / 2f
                val cardRect = RectF(left - 5f, y, left + drawW + 5f, y + drawH + 10f)
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
                val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COLOR_HAIRLINE
                    style = Paint.Style.STROKE
                    strokeWidth = 0.8f
                }
                canvas.drawRect(cardRect, bgPaint)
                canvas.drawRect(cardRect, borderPaint)

                val dst = RectF(left, y + 5f, left + drawW, y + 5f + drawH)
                canvas.drawBitmap(bmp, null, dst, Paint(Paint.FILTER_BITMAP_FLAG))
                y += drawH + 16f

                if (caption.isNotBlank()) {
                    drawText(
                        text = caption,
                        size = 9.5f,
                        color = COLOR_MUTED,
                        preferred = fonts.inter,
                        bottomGap = 10f
                    )
                }
            } finally {
                bmp.recycle()
            }
        }

        fun finishPage() {
            currentPage?.let { doc.finishPage(it) }
            currentPage = null
        }

        private fun buildStaticLayout(text: String, paint: TextPaint, width: Int, spacingMult: Float): StaticLayout {
            return StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(0f, spacingMult)
                .setIncludePad(false)
                .build()
        }
    }

    suspend fun exportNotebookPdf(
        context: Context,
        notebook: Notebook,
        entries: List<MemoryEntry>,
        isBangla: Boolean = false
    ): Result<File> = withContext(Dispatchers.IO) {
        val doc = PdfDocument()
        try {
            val fonts = Fonts(context)
            val writer = PdfWriter(doc, fonts)
            val sortedEntries = entries.sortedBy { it.createdAt }

            val dateSpan = if (sortedEntries.isNotEmpty()) {
                val first = dateFull.format(Date(sortedEntries.first().createdAt))
                val last = dateFull.format(Date(sortedEntries.last().createdAt))
                if (first == last) first else "$first  —  $last"
            } else {
                dateFull.format(Date(notebook.createdAt))
            }

            // Cover Page
            drawCoverPage(
                writer = writer,
                fonts = fonts,
                kicker = if (isBangla) "পারফেক্ট মেমরি • নোটবুক বই" else "PERFECT MEMORY  •  NOTEBOOK",
                title = notebook.title,
                subtitle = notebook.subtitle,
                accentHex = notebook.coverHex,
                metaLines = listOf(
                    dateSpan,
                    if (isBangla) "মোট লেখা: ${sortedEntries.size}টি" else "${sortedEntries.size} ${if (sortedEntries.size == 1) "Entry" else "Entries"}"
                )
            )

            // Chronological Entries
            if (sortedEntries.isNotEmpty()) {
                writer.startPage()
                sortedEntries.forEachIndexed { idx, entry ->
                    if (idx > 0) {
                        writer.drawRule(COLOR_HAIRLINE, stroke = 0.8f, topGap = 12f, bottomGap = 16f)
                    }
                    val mood = moodById(entry.moodId)
                    val meta = buildString {
                        append(dateFull.format(Date(entry.createdAt)))
                        append("  •  ")
                        append(if (isBangla) mood.labelBn else mood.label)
                        if (!entry.locationName.isNullOrBlank()) {
                            append("  •  ")
                            append(entry.locationName)
                        }
                    }
                    writer.ensureSpace(72f)
                    writer.drawText(meta, size = 9.5f, color = COLOR_ACCENT, preferred = fonts.inter, bold = true, bottomGap = 4f)
                    writer.drawText(entry.title, size = 18f, color = COLOR_INK, preferred = fonts.lora, bold = true, bottomGap = 6f)

                    if (entry.people.isNotEmpty()) {
                        val prefix = if (isBangla) "সাথে: " else "With: "
                        writer.drawText(
                            text = prefix + entry.people.joinToString(", "),
                            size = 9.5f,
                            color = COLOR_MUTED,
                            preferred = fonts.inter,
                            bottomGap = 6f
                        )
                    }

                    entry.blocks.forEach { block ->
                        when (block.type) {
                            BlockType.TEXT -> {
                                writer.drawText(
                                    text = block.content,
                                    size = 11.2f,
                                    color = COLOR_INK,
                                    preferred = fonts.inter,
                                    lineSpacingMult = 1.45f,
                                    bottomGap = 10f
                                )
                            }
                            BlockType.PHOTO -> {
                                writer.drawScaledPhoto(block.content, block.caption)
                            }
                            BlockType.AUDIO -> {
                                val label = if (isBangla) "ভয়েস নোট সংযুক্ত" else "Voice note attached"
                                writer.drawText("[$label: ${block.caption}]", size = 9.5f, color = COLOR_MUTED, bottomGap = 8f)
                            }
                            BlockType.VIDEO -> {
                                val label = if (isBangla) "ভিডিও সংযুক্ত" else "Video attached"
                                writer.drawText("[$label: ${block.caption}]", size = 9.5f, color = COLOR_MUTED, bottomGap = 8f)
                            }
                        }
                    }

                    if (entry.tags.isNotEmpty()) {
                        writer.drawText(
                            text = entry.tags.joinToString("  "),
                            size = 9f,
                            color = COLOR_ACCENT,
                            preferred = fonts.inter,
                            bottomGap = 4f
                        )
                    }
                }
            }

            writer.finishPage()
            Result.success(writePdfFile(context, doc, notebook.title))
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            doc.close()
        }
    }

    suspend fun exportJourneyPdf(
        context: Context,
        journey: Journey,
        isBangla: Boolean = false
    ): Result<File> = withContext(Dispatchers.IO) {
        val doc = PdfDocument()
        try {
            val fonts = Fonts(context)
            val writer = PdfWriter(doc, fonts)
            val nodes = journey.nodes.sortedWith(compareBy({ it.sortOrder }, { it.arrivedAt }))
            val totalBdt = journey.totalExpenseBdt

            val firstDate = nodes.firstOrNull()?.arrivedAt ?: journey.startedAt
            val lastDate = nodes.lastOrNull()?.arrivedAt ?: journey.updatedAt
            val dateSpan = run {
                val f = dateFull.format(Date(firstDate))
                val l = dateFull.format(Date(lastDate))
                if (f == l) f else "$f  —  $l"
            }

            val metaLines = buildList {
                if (journey.startLabel.isNotBlank() || journey.destinationLabel.isNotBlank()) {
                    add("${journey.startLabel.ifBlank { "—" }}  →  ${journey.destinationLabel.ifBlank { "—" }}")
                }
                add(dateSpan)
                add(if (isBangla) "মোট স্টপ: ${nodes.size}টি" else "${nodes.size} ${if (nodes.size == 1) "Stop" else "Stops"}")
                if (totalBdt > 0.0) {
                    add(if (isBangla) "মোট খরচ: ৳ ${formatBdt(totalBdt)}" else "Total Trip Cost: ৳ ${formatBdt(totalBdt)}")
                }
            }

            // Cover Page
            drawCoverPage(
                writer = writer,
                fonts = fonts,
                kicker = if (isBangla) "পারফেক্ট মেমরি • জার্নাল ট্রি" else "PERFECT MEMORY  •  JOURNAL TREE",
                title = journey.title,
                subtitle = journey.subtitle,
                accentHex = journey.coverHex,
                metaLines = metaLines
            )

            // Journey Stops Timeline
            if (nodes.isNotEmpty()) {
                writer.startPage()
                nodes.forEachIndexed { idx, node ->
                    if (idx > 0) {
                        writer.drawRule(COLOR_HAIRLINE, stroke = 0.8f, topGap = 12f, bottomGap = 14f)
                    }
                    val roleLabel = when (node.role) {
                        JourneyNodeRole.START -> if (isBangla) "শুরু" else "START"
                        JourneyNodeRole.DESTINATION -> if (isBangla) "গন্তব্য" else "DESTINATION"
                        JourneyNodeRole.STOP -> if (isBangla) "স্টপ ${idx + 1}" else "STOP ${idx + 1}"
                    }
                    val mood = moodById(node.moodId)
                    writer.ensureSpace(78f)
                    writer.drawText(
                        text = "$roleLabel  •  ${dateTime.format(Date(node.arrivedAt))}  •  ${if (isBangla) mood.labelBn else mood.label}",
                        size = 9.5f,
                        color = if (node.role == JourneyNodeRole.DESTINATION) COLOR_POSITIVE else COLOR_ACCENT,
                        preferred = fonts.inter,
                        bold = true,
                        bottomGap = 3f
                    )
                    writer.drawText(node.title, size = 17f, color = COLOR_INK, preferred = fonts.lora, bold = true, bottomGap = 4f)

                    if (node.placeName.isNotBlank()) {
                        val coordStr = if (node.latitude != null && node.longitude != null) {
                            String.format(Locale.US, " (%.4f, %.4f)", node.latitude, node.longitude)
                        } else ""
                        writer.drawText(node.placeName + coordStr, size = 10f, color = COLOR_MUTED, bottomGap = 5f)
                    }

                    if (node.people.isNotEmpty()) {
                        val prefix = if (isBangla) "সাথে: " else "With: "
                        writer.drawText(prefix + node.people.joinToString(", "), size = 9.5f, color = COLOR_MUTED, bottomGap = 6f)
                    }

                    if (node.notes.isNotBlank()) {
                        writer.drawText(
                            text = node.notes,
                            size = 11f,
                            color = COLOR_INK,
                            preferred = fonts.inter,
                            lineSpacingMult = 1.42f,
                            bottomGap = 10f
                        )
                    }

                    node.photoPaths.forEach { path ->
                        writer.drawScaledPhoto(path, maxHeight = 220f)
                    }
                }
            }

            // Trip Expense Summary Page
            if (journey.expenses.isNotEmpty()) {
                writer.startPage()
                writer.drawText(
                    text = if (isBangla) "ভ্রমণ খরচের সারসংক্ষেপ" else "TRIP EXPENSE SUMMARY",
                    size = 10f,
                    color = COLOR_ACCENT,
                    preferred = fonts.inter,
                    bold = true,
                    bottomGap = 6f
                )
                writer.drawText(
                    text = if (isBangla) "মোট খরচ: ৳ ${formatBdt(totalBdt)}" else "Total: ৳ ${formatBdt(totalBdt)}",
                    size = 24f,
                    color = COLOR_INK,
                    preferred = fonts.lora,
                    bold = true,
                    bottomGap = 14f
                )

                // Category breakdown box
                val catTotals = ExpenseCategory.entries.mapNotNull { cat ->
                    val sum = journey.expenses.filter { it.category == cat }.sumOf { it.amountBdt }
                    if (sum > 0.0) cat to sum else null
                }
                if (catTotals.isNotEmpty()) {
                    writer.drawText(
                        text = if (isBangla) "খাতভিত্তিক হিসাব" else "Category Breakdown",
                        size = 12f,
                        color = COLOR_INK,
                        preferred = fonts.lora,
                        bold = true,
                        bottomGap = 8f
                    )
                    catTotals.forEach { (cat, sum) ->
                        val catLabel = expenseCategoryLabel(cat, isBangla)
                        val pct = if (totalBdt > 0) ((sum / totalBdt) * 100).toInt() else 0
                        writer.ensureSpace(22f)
                        val rowPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                            textSize = 10.5f
                            color = COLOR_INK
                            typeface = fonts.forText(catLabel, fonts.inter)
                        }
                        val amountText = "৳ ${formatBdt(sum)}  ($pct%)"
                        writer.canvas.drawText(catLabel, MARGIN, writer.y + 11f, rowPaint)
                        writer.canvas.drawText(amountText, PAGE_W - MARGIN - rowPaint.measureText(amountText), writer.y + 11f, rowPaint)
                        writer.y += 18f
                    }
                    writer.drawRule(COLOR_HAIRLINE, topGap = 8f, bottomGap = 14f)
                }

                // Itemized ledger
                writer.drawText(
                    text = if (isBangla) "বিস্তারিত খরচের তালিকা" else "Itemized Expenses",
                    size = 12f,
                    color = COLOR_INK,
                    preferred = fonts.lora,
                    bold = true,
                    bottomGap = 8f
                )
                val nodeById = journey.nodes.associateBy { it.id }
                journey.expenses.sortedBy { it.spentAt }.forEach { exp ->
                    writer.ensureSpace(34f)
                    val topLine = buildString {
                        append(expenseCategoryLabel(exp.category, isBangla))
                        nodeById[exp.nodeId]?.title?.let { append(" • $it") }
                        if (exp.payerName.isNotBlank()) append(" • ${exp.payerName}")
                    }
                    val amountTxt = "৳ ${formatBdt(exp.amountBdt)}"
                    val amtPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        textSize = 10.5f
                        color = COLOR_ACCENT
                        typeface = Typeface.create(fonts.inter, Typeface.BOLD)
                    }
                    writer.canvas.drawText(amountTxt, PAGE_W - MARGIN - amtPaint.measureText(amountTxt), writer.y + 12f, amtPaint)
                    writer.drawText(
                        text = topLine,
                        size = 10.5f,
                        color = COLOR_INK,
                        bold = true,
                        maxWidth = CONTENT_W - 100f,
                        bottomGap = 2f
                    )
                    val subLine = buildString {
                        append(dateFull.format(Date(exp.spentAt)))
                        if (exp.note.isNotBlank()) append(" — ${exp.note}")
                    }
                    writer.drawText(subLine, size = 9.5f, color = COLOR_MUTED, bottomGap = 8f)
                }
            }

            writer.finishPage()
            Result.success(writePdfFile(context, doc, journey.title))
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            doc.close()
        }
    }

    suspend fun exportFieldDayReportPdf(
        context: Context,
        dayNumber: Int,
        dayLabel: String,
        sessions: List<FieldSession>,
        isBangla: Boolean = false
    ): Result<File> = withContext(Dispatchers.IO) {
        val doc = PdfDocument()
        try {
            val fonts = Fonts(context)
            val writer = PdfWriter(doc, fonts)
            val sorted = sessions.sortedBy { it.sortOrder }
            val completed = sorted.count { it.isCompleted }
            val dayTotalBdt = sorted.sumOf { it.expenseBdt }
            val photoCount = sorted.sumOf { it.photoPaths.size }

            drawCoverPage(
                writer = writer,
                fonts = fonts,
                kicker = if (isBangla) "পারফেক্ট মেমরি • দৈনিক ফিল্ড রিপোর্ট" else "PERFECT MEMORY  •  DAILY FIELD REPORT",
                title = "${LfeScheduleTemplate.PROGRAM_CODE}\nDay $dayNumber",
                subtitle = dayLabel,
                accentHex = "#2E4036",
                metaLines = buildList {
                    add(if (isBangla) "সম্পন্ন সেশন: $completed / ${sorted.size}" else "Sessions completed: $completed / ${sorted.size}")
                    if (photoCount > 0) add(if (isBangla) "সংযুক্ত ছবি: ${photoCount}টি" else "Photos attached: $photoCount")
                    if (dayTotalBdt > 0.0) add(if (isBangla) "দিনের খরচ: ৳ ${formatBdt(dayTotalBdt)}" else "Daily expense: ৳ ${formatBdt(dayTotalBdt)}")
                }
            )

            writer.startPage()
            renderFieldDaySection(writer, fonts, dayNumber, dayLabel, sorted, isBangla, includeDayHeader = false)

            if (dayTotalBdt > 0.0) {
                writer.drawRule(COLOR_HAIRLINE, topGap = 12f, bottomGap = 12f)
                writer.drawText(
                    text = if (isBangla) "দিনের মোট খরচ: ৳ ${formatBdt(dayTotalBdt)}" else "Daily Expense Total: ৳ ${formatBdt(dayTotalBdt)}",
                    size = 13f,
                    color = COLOR_INK,
                    preferred = fonts.lora,
                    bold = true,
                    bottomGap = 6f
                )
                sorted.filter { it.expenseBdt > 0.0 }.forEach { s ->
                    val label = "${s.title}${if (s.expenseNote.isNotBlank()) " — ${s.expenseNote}" else ""}"
                    writer.drawText("$label  (৳ ${formatBdt(s.expenseBdt)})", size = 10f, color = COLOR_MUTED, bottomGap = 4f)
                }
            }

            writer.finishPage()
            Result.success(writePdfFile(context, doc, "LFE201_Day${dayNumber}_Report"))
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            doc.close()
        }
    }

    suspend fun exportFullLfeBookPdf(
        context: Context,
        allSessions: List<FieldSession>,
        isBangla: Boolean = false
    ): Result<File> = withContext(Dispatchers.IO) {
        val doc = PdfDocument()
        try {
            val fonts = Fonts(context)
            val writer = PdfWriter(doc, fonts)
            val sorted = allSessions.sortedWith(compareBy({ it.dayNumber }, { it.sortOrder }))
            val grouped = sorted.groupBy { it.dayNumber }
            val completed = sorted.count { it.isCompleted }
            val totalBdt = sorted.sumOf { it.expenseBdt }
            val totalPhotos = sorted.sumOf { it.photoPaths.size }

            drawCoverPage(
                writer = writer,
                fonts = fonts,
                kicker = if (isBangla) "পারফেক্ট মেমরি • ফিল্ড ভিজিট বই" else "PERFECT MEMORY  •  FIELD MEMORY BOOK",
                title = LfeScheduleTemplate.PROGRAM_CODE,
                subtitle = if (isBangla) "১২ দিনের সম্পূর্ণ সফরনামা • ${LfeScheduleTemplate.PROGRAM_DATE_SPAN}" else "12-Day Field Visit Companion • ${LfeScheduleTemplate.PROGRAM_DATE_SPAN}",
                accentHex = "#2E4036",
                metaLines = buildList {
                    add(if (isBangla) "মোট দিন: ${grouped.size} দিন" else "${grouped.size} Days  •  ${sorted.size} Sessions")
                    add(if (isBangla) "সম্পন্ন: $completed / ${sorted.size}" else "Completed: $completed / ${sorted.size}")
                    if (totalPhotos > 0) add(if (isBangla) "সংযুক্ত ছবি: ${totalPhotos}টি" else "Photos captured: $totalPhotos")
                    if (totalBdt > 0.0) add(if (isBangla) "মোট খরচ: ৳ ${formatBdt(totalBdt)}" else "Total expenses: ৳ ${formatBdt(totalBdt)}")
                }
            )

            grouped.entries.sortedBy { it.key }.forEach { (dayNum, daySessions) ->
                writer.startPage()
                val dayLabel = daySessions.firstOrNull()?.dayLabel.orEmpty()
                renderFieldDaySection(writer, fonts, dayNum, dayLabel, daySessions, isBangla, includeDayHeader = true)
            }

            if (totalBdt > 0.0) {
                writer.startPage()
                writer.drawText(
                    text = if (isBangla) "সম্পূর্ণ সফরের খরচের হিসাব" else "LFE 201 EXPENSE SUMMARY",
                    size = 10f,
                    color = COLOR_ACCENT,
                    preferred = fonts.inter,
                    bold = true,
                    bottomGap = 6f
                )
                writer.drawText(
                    text = if (isBangla) "মোট খরচ: ৳ ${formatBdt(totalBdt)}" else "Total: ৳ ${formatBdt(totalBdt)}",
                    size = 22f,
                    color = COLOR_INK,
                    preferred = fonts.lora,
                    bold = true,
                    bottomGap = 14f
                )
                sorted.filter { it.expenseBdt > 0.0 }.forEach { s ->
                    writer.ensureSpace(24f)
                    val noteSuffix = if (s.expenseNote.isNotBlank()) " — ${s.expenseNote}" else ""
                    val amtTxt = "৳ ${formatBdt(s.expenseBdt)}"
                    val amtPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        textSize = 10.5f
                        color = COLOR_ACCENT
                        typeface = Typeface.create(fonts.inter, Typeface.BOLD)
                    }
                    writer.canvas.drawText(amtTxt, PAGE_W - MARGIN - amtPaint.measureText(amtTxt), writer.y + 11f, amtPaint)
                    writer.drawText(
                        text = "Day ${s.dayNumber} • ${s.title}$noteSuffix",
                        size = 10f,
                        color = COLOR_INK,
                        maxWidth = CONTENT_W - 96f,
                        bottomGap = 6f
                    )
                }
            }

            writer.finishPage()
            Result.success(writePdfFile(context, doc, "AU_LFE_201_Memory_Book"))
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            doc.close()
        }
    }

    private fun renderFieldDaySection(
        writer: PdfWriter,
        fonts: Fonts,
        dayNumber: Int,
        dayLabel: String,
        sessions: List<FieldSession>,
        isBangla: Boolean,
        includeDayHeader: Boolean
    ) {
        if (includeDayHeader) {
            writer.drawText(
                text = if (isBangla) "দিন $dayNumber  •  $dayLabel" else "DAY $dayNumber  •  $dayLabel",
                size = 10f,
                color = COLOR_ACCENT,
                preferred = fonts.inter,
                bold = true,
                bottomGap = 4f
            )
            val done = sessions.count { it.isCompleted }
            val daySpend = sessions.sumOf { it.expenseBdt }
            val summary = buildString {
                append(if (isBangla) "$done / ${sessions.size} সম্পন্ন" else "$done / ${sessions.size} completed")
                if (daySpend > 0.0) append("  •  ৳ ${formatBdt(daySpend)}")
            }
            writer.drawText(summary, size = 18f, color = COLOR_INK, preferred = fonts.lora, bold = true, bottomGap = 8f)
            writer.drawRule(COLOR_HAIRLINE, stroke = 1f, topGap = 2f, bottomGap = 12f)
        }

        sessions.forEachIndexed { idx, s ->
            if (idx > 0) {
                writer.drawRule(COLOR_HAIRLINE, stroke = 0.6f, topGap = 6f, bottomGap = 8f)
            }
            writer.ensureSpace(48f)
            val statusMark = if (s.isCompleted) "✓ " else "○ "
            val header = "$statusMark${s.timeRangeLabel}"
            writer.drawText(
                text = header,
                size = 9f,
                color = if (s.isCompleted) COLOR_POSITIVE else COLOR_ACCENT,
                preferred = fonts.inter,
                bold = true,
                bottomGap = 2f
            )
            writer.drawText(
                text = s.title,
                size = 14.5f,
                color = COLOR_INK,
                preferred = fonts.lora,
                bold = true,
                bottomGap = 4f
            )
            if (!s.locationName.isNullOrBlank() || s.hasLocation) {
                val loc = buildString {
                    if (!s.locationName.isNullOrBlank()) append(s.locationName)
                    if (s.latitude != null && s.longitude != null) {
                        if (isNotEmpty()) append(" ")
                        append(String.format(Locale.US, "(%.4f, %.4f)", s.latitude, s.longitude))
                    }
                }
                writer.drawText("📍 $loc", size = 9.5f, color = COLOR_MUTED, bottomGap = 3f)
            }
            if (s.people.isNotEmpty()) {
                val pPrefix = if (isBangla) "সাথে: " else "With: "
                writer.drawText(pPrefix + s.people.joinToString(", "), size = 9.5f, color = COLOR_MUTED, bottomGap = 3f)
            }
            if (s.areaVillage.isNotBlank()) {
                writer.drawText("${if (isBangla) "এলাকা/গ্রাম" else "Area/Village"}: ${s.areaVillage}", size = 9.8f, color = COLOR_INK, bottomGap = 2f)
            }
            if (s.personMet.isNotBlank()) {
                writer.drawText("${if (isBangla) "সাক্ষাৎকৃত ব্যক্তি" else "Person Met"}: ${s.personMet}", size = 9.8f, color = COLOR_INK, bottomGap = 2f)
            }
            if (s.keyObservation.isNotBlank()) {
                writer.drawText("${if (isBangla) "মূল পর্যবেক্ষণ" else "Key Observation"}: ${s.keyObservation}", size = 9.8f, color = COLOR_INK, bottomGap = 2f)
            }
            if (s.actionItem.isNotBlank()) {
                writer.drawText("${if (isBangla) "করণীয়" else "Action Item"}: ${s.actionItem}", size = 9.8f, color = COLOR_INK, bottomGap = 3f)
            }
            if (s.notes.isNotBlank()) {
                writer.drawText(s.notes, size = 10.5f, color = COLOR_INK, lineSpacingMult = 1.4f, bottomGap = 6f)
            }
            if (s.expenseBdt > 0.0) {
                val notePart = if (s.expenseNote.isNotBlank()) " — ${s.expenseNote}" else ""
                writer.drawText("৳ ${formatBdt(s.expenseBdt)}$notePart", size = 9.5f, color = COLOR_ACCENT, bold = true, bottomGap = 5f)
            }
            s.photoPaths.forEach { path ->
                writer.drawScaledPhoto(path, maxHeight = 190f)
            }
        }
    }

    private fun drawCoverPage(
        writer: PdfWriter,
        fonts: Fonts,
        kicker: String,
        title: String,
        subtitle: String,
        accentHex: String,
        metaLines: List<String>
    ) {
        writer.startPage(isCover = true)
        val c = writer.canvas
        val coverColor = runCatching { Color.parseColor(accentHex) }.getOrDefault(COLOR_ACCENT)

        // Subtle spine ribbon along left edge
        val spinePaint = Paint().apply { color = coverColor }
        c.drawRect(0f, 0f, 18f, PAGE_H.toFloat(), spinePaint)

        // Delicate border inset
        val borderPaint = Paint().apply {
            color = COLOR_HAIRLINE
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        c.drawRect(42f, 42f, PAGE_W - 42f, PAGE_H - 42f, borderPaint)

        writer.y = 210f
        writer.drawText(kicker, size = 10f, color = COLOR_ACCENT, preferred = fonts.inter, bold = true, bottomGap = 18f, startX = 68f, maxWidth = PAGE_W - 136f)

        val rulePaint = Paint().apply {
            color = COLOR_ACCENT
            strokeWidth = 2f
        }
        c.drawLine(68f, writer.y, 148f, writer.y, rulePaint)
        writer.y += 28f

        writer.drawText(
            text = title,
            size = 34f,
            color = COLOR_INK,
            preferred = fonts.lora,
            bold = true,
            lineSpacingMult = 1.2f,
            bottomGap = 14f,
            startX = 68f,
            maxWidth = PAGE_W - 136f
        )

        if (subtitle.isNotBlank()) {
            writer.drawText(
                text = subtitle,
                size = 14f,
                color = COLOR_MUTED,
                preferred = fonts.inter,
                lineSpacingMult = 1.4f,
                bottomGap = 24f,
                startX = 68f,
                maxWidth = PAGE_W - 136f
            )
        }

        // Metadata box
        val metaTop = PAGE_H - 220f
        val boxPaint = Paint().apply { color = COLOR_SUBTLE }
        c.drawRect(68f, metaTop, PAGE_W - 68f, metaTop + (metaLines.size * 24f + 34f), boxPaint)
        writer.y = metaTop + 18f
        metaLines.forEach { line ->
            writer.drawText(line, size = 11f, color = COLOR_INK, preferred = fonts.inter, bottomGap = 8f, startX = 86f, maxWidth = PAGE_W - 172f)
        }
    }

    private fun writePdfFile(context: Context, doc: PdfDocument, rawTitle: String): File {
        val dir = File(context.cacheDir, "pdf_exports").apply { mkdirs() }
        val safeName = rawTitle
            .replace(Regex("[^a-zA-Z0-9\\u0980-\\u09FF._-]"), "_")
            .trim('_')
            .ifBlank { "perfect_memory_book" }
            .take(40)
        val outFile = File(dir, "${safeName}_${System.currentTimeMillis() / 1000}.pdf")
        FileOutputStream(outFile).use { stream ->
            doc.writeTo(stream)
            stream.flush()
        }
        return outFile
    }

    fun sharePdfFile(context: Context, file: File, shareTitle: String): Result<Unit> {
        return runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, shareTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }

    private fun decodeSampledBitmap(path: String, reqWidth: Int, reqHeight: Int): Bitmap? {
        return try {
            val file = File(path)
            if (!file.exists()) return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            var inSampleSize = 1
            if (bounds.outHeight > reqHeight || bounds.outWidth > reqWidth) {
                val halfH = bounds.outHeight / 2
                val halfW = bounds.outWidth / 2
                while ((halfH / inSampleSize) >= reqHeight && (halfW / inSampleSize) >= reqWidth) {
                    inSampleSize *= 2
                }
            }
            val opts = BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
            BitmapFactory.decodeFile(path, opts)
        } catch (_: Exception) {
            null
        }
    }

    private fun expenseCategoryLabel(cat: ExpenseCategory, isBangla: Boolean): String {
        return when (cat) {
            ExpenseCategory.TRANSPORT -> if (isBangla) "যাতায়াত" else "Transport"
            ExpenseCategory.FOOD -> if (isBangla) "খাবার" else "Food"
            ExpenseCategory.STAY -> if (isBangla) "থাকা" else "Stay"
            ExpenseCategory.TICKET -> if (isBangla) "টিকিট" else "Ticket"
            ExpenseCategory.OTHER -> if (isBangla) "অন্যান্য" else "Other"
        }
    }

    fun formatBdt(amount: Double): String {
        val nf = NumberFormat.getNumberInstance(Locale.US).apply {
            maximumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2
            minimumFractionDigits = 0
        }
        return nf.format(amount)
    }
}
