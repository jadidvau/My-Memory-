package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.BlockType
import com.example.data.model.ExpenseCategory
import com.example.data.model.FieldSession
import com.example.data.model.Journey
import com.example.data.model.MemoryEntry
import com.example.data.model.moodById
import com.example.data.service.DetectedLanguage
import com.example.data.service.LfeScheduleTemplate
import com.example.data.service.PdfBookExporter
import com.example.data.service.SmartJournalParser
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalJournalPalette
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.fontForText
import kotlin.math.abs

data class RouteMiniPin(
    val label: String,
    val latitude: Double,
    val longitude: Double
)

data class SmartDailyPageData(
    val kicker: String,
    val title: String,
    val dateStamp: String,
    val moodId: String,
    val weatherOrTimeSummary: String,
    val storyBody: String,
    val pullQuote: String?,
    val language: DetectedLanguage,
    val wordCount: Int,
    val routePins: List<RouteMiniPin>,
    val expenseByCategory: Map<ExpenseCategory, Double>,
    val sessionsCompleted: Int,
    val sessionsTotal: Int,
    val notesCount: Int,
    val photoPaths: List<String>,
    val videoPaths: List<String>,
    val people: List<String>,
    val tags: List<String>
) {
    val totalExpenseBdt: Double get() = expenseByCategory.values.sum()

    companion object {
        fun fromEntry(entry: MemoryEntry, isBangla: Boolean): SmartDailyPageData {
            val text = entry.blocks
                .filter { it.type == BlockType.TEXT && it.content.isNotBlank() }
                .joinToString("\n\n") { it.content.trim() }
            val analysis = SmartJournalParser.analyze(text, entry.people, listOfNotNull(entry.locationName))
            val pins = if (entry.latitude != null && entry.longitude != null) {
                listOf(RouteMiniPin(entry.locationName ?: "Pin", entry.latitude, entry.longitude))
            } else emptyList()
            val expMap = mutableMapOf<ExpenseCategory, Double>()
            analysis.extractedExpenses.forEach { e ->
                expMap[e.category] = (expMap[e.category] ?: 0.0) + e.amountBdt
            }
            val photos = entry.blocks.filter { it.type == BlockType.PHOTO && it.content.isNotBlank() }.map { it.content }
            val videos = entry.blocks.filter { it.type == BlockType.VIDEO && it.content.isNotBlank() }.map { it.content }
            val mergedTags = (entry.tags + analysis.autoTags).distinctBy { it.lowercase() }
            return SmartDailyPageData(
                kicker = if (isBangla) "স্মার্ট দৈনিক পাতা" else "SMART DAILY PAGE",
                title = entry.title,
                dateStamp = DateFormatters.fullDate(entry.createdAt),
                moodId = entry.moodId,
                weatherOrTimeSummary = entry.weatherLabel.ifBlank { analysis.energyLabel },
                storyBody = text,
                pullQuote = analysis.pullQuote,
                language = analysis.language,
                wordCount = analysis.wordCount,
                routePins = pins,
                expenseByCategory = expMap,
                sessionsCompleted = 1,
                sessionsTotal = 1,
                notesCount = entry.blocks.count { it.type == BlockType.TEXT && it.content.isNotBlank() },
                photoPaths = photos,
                videoPaths = videos,
                people = entry.people,
                tags = mergedTags
            )
        }

        fun fromJourney(journey: Journey, isBangla: Boolean, weatherStamp: String = ""): SmartDailyPageData {
            val nodes = journey.nodes.sortedWith(compareBy({ it.sortOrder }, { it.arrivedAt }))
            val combinedText = nodes.joinToString("\n\n") { n ->
                buildString {
                    if (n.notes.isNotBlank()) {
                        append(n.title).append(" — ").append(n.notes.trim())
                    }
                }
            }.trim()
            val people = (nodes.flatMap { it.people } + journey.expenses.mapNotNull { it.payerName.takeIf { p -> p.isNotBlank() } })
                .distinctBy { it.lowercase() }
            val places = nodes.map { it.placeName }.filter { it.isNotBlank() }.distinct()
            val analysis = SmartJournalParser.analyze(combinedText, people, places)
            val pins = nodes.mapNotNull { n ->
                if (n.latitude != null && n.longitude != null) {
                    RouteMiniPin(n.placeName.ifBlank { n.title }, n.latitude, n.longitude)
                } else null
            }
            val expMap = mutableMapOf<ExpenseCategory, Double>()
            journey.expenses.forEach { e ->
                expMap[e.category] = (expMap[e.category] ?: 0.0) + e.amountBdt
            }
            val firstD = nodes.firstOrNull()?.arrivedAt ?: journey.startedAt
            val lastD = nodes.lastOrNull()?.arrivedAt ?: journey.updatedAt
            val dateStamp = if (DateFormatters.shortDate(firstD) == DateFormatters.shortDate(lastD)) {
                DateFormatters.fullDate(firstD)
            } else "${DateFormatters.shortDate(firstD)} – ${DateFormatters.shortDate(lastD)}"
            val dominantMood = nodes.groupingBy { it.moodId }.eachCount().maxByOrNull { it.value }?.key ?: analysis.suggestedMoodId
            return SmartDailyPageData(
                kicker = if (isBangla) "জার্নাল ট্রি • ভ্রমণ সংখ্যা" else "JOURNAL TREE  •  EDITION",
                title = journey.title,
                dateStamp = dateStamp,
                moodId = dominantMood,
                weatherOrTimeSummary = buildString {
                    append("${nodes.size} ${if (nodes.size == 1) "stop" else "stops"} • ${analysis.energyLabel}")
                    if (weatherStamp.isNotBlank()) append(" • $weatherStamp")
                },
                storyBody = combinedText,
                pullQuote = analysis.pullQuote,
                language = analysis.language,
                wordCount = analysis.wordCount,
                routePins = pins,
                expenseByCategory = expMap,
                sessionsCompleted = nodes.size,
                sessionsTotal = nodes.size.coerceAtLeast(1),
                notesCount = nodes.count { it.notes.isNotBlank() },
                photoPaths = nodes.flatMap { it.photoPaths },
                videoPaths = nodes.flatMap { it.videoPaths },
                people = people,
                tags = analysis.autoTags
            )
        }

        fun fromFieldDay(dayNumber: Int, dayLabel: String, daySessions: List<FieldSession>, isBangla: Boolean, weatherStamp: String = ""): SmartDailyPageData {
            val sorted = daySessions.sortedBy { it.sortOrder }
            val storyBody = sorted.mapNotNull { fs ->
                val parts = buildList {
                    if (fs.notes.isNotBlank()) add(fs.notes.trim())
                    if (fs.keyObservation.isNotBlank()) add("${if (isBangla) "পর্যবেক্ষণ" else "Observation"}: ${fs.keyObservation.trim()}")
                }
                if (parts.isNotEmpty()) "${fs.title} (${fs.startTimeLabel})\n${parts.joinToString("\n")}" else null
            }.joinToString("\n\n")

            val people = sorted.flatMap {
                buildList {
                    addAll(it.people)
                    if (it.personMet.isNotBlank()) add(it.personMet.trim())
                }
            }.distinctBy { it.lowercase() }

            val places = sorted.mapNotNull { it.areaVillage.takeIf { v -> v.isNotBlank() } ?: it.locationName }
                .filter { it.isNotBlank() }
                .distinct()

            val analysis = SmartJournalParser.analyze(storyBody, people, places)
            val pins = sorted.mapNotNull { fs ->
                if (fs.latitude != null && fs.longitude != null) {
                    RouteMiniPin(fs.locationName ?: fs.areaVillage.ifBlank { fs.title }, fs.latitude, fs.longitude)
                } else null
            }

            val expMap = mutableMapOf<ExpenseCategory, Double>()
            sorted.filter { it.expenseBdt > 0.0 }.forEach { fs ->
                val inferred = SmartJournalParser.analyze("${fs.title} ${fs.expenseNote} ${fs.expenseBdt.toInt()} tk")
                val cat = inferred.extractedExpenses.firstOrNull()?.category ?: ExpenseCategory.OTHER
                expMap[cat] = (expMap[cat] ?: 0.0) + fs.expenseBdt
            }

            val timeSummary = if (sorted.isNotEmpty()) {
                "${sorted.first().startTimeLabel} – ${sorted.last().endTimeLabel}"
            } else analysis.energyLabel

            return SmartDailyPageData(
                kicker = if (isBangla) "${LfeScheduleTemplate.PROGRAM_CODE} • দিন $dayNumber / ১২" else "${LfeScheduleTemplate.PROGRAM_CODE}  •  DAY $dayNumber OF 12",
                title = if (isBangla) "দিন $dayNumber — $dayLabel" else "Day $dayNumber — $dayLabel",
                dateStamp = dayLabel,
                moodId = analysis.suggestedMoodId,
                weatherOrTimeSummary = if (weatherStamp.isNotBlank()) "$timeSummary • $weatherStamp" else timeSummary,
                storyBody = storyBody,
                pullQuote = analysis.pullQuote,
                language = analysis.language,
                wordCount = analysis.wordCount,
                routePins = pins,
                expenseByCategory = expMap,
                sessionsCompleted = sorted.count { it.isCompleted },
                sessionsTotal = sorted.size,
                notesCount = sorted.count { it.notes.isNotBlank() || it.keyObservation.isNotBlank() },
                photoPaths = sorted.flatMap { it.photoPaths },
                videoPaths = sorted.flatMap { it.videoPaths },
                people = people,
                tags = analysis.autoTags
            )
        }
    }
}

@Composable
fun SmartDailyPageDialog(
    data: SmartDailyPageData,
    onDismiss: () -> Unit
) {
    val palette = LocalJournalPalette.current
    val s = LocalAppStrings.current
    val mood = moodById(data.moodId)
    var zoomedPhoto by remember { mutableStateOf<String?>(null) }
    var playingVideo by remember { mutableStateOf<String?>(null) }
    var selectedCategory by remember { mutableStateOf<ExpenseCategory?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Minimal Magazine Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = s.smartPageView,
                    fontFamily = s.uiFont(LoraFontFamily),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.accent,
                    modifier = Modifier.padding(start = 6.dp)
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = s.close)
                }
            }
            HorizontalDivider(thickness = 1.dp, color = palette.hairline)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // 1. Magazine Chapter Header with subtle ambient shimmer
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.paperSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, palette.accent.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .ambientPaperShimmer(palette.accent, alphaPeak = 0.06f)
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = data.kicker,
                            fontFamily = s.uiFont(InterFontFamily),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = if (s.isBangla) 0.sp else 1.2.sp,
                            color = palette.accent
                        )
                        Box(modifier = Modifier.width(42.dp).height(2.dp).background(palette.accent))
                        Text(
                            text = data.title,
                            fontFamily = fontForText(data.title, LoraFontFamily),
                            fontSize = 27.sp,
                            lineHeight = 33.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BadgePill(text = data.dateStamp)
                            BadgePill(text = if (s.isBangla) mood.labelBn else mood.label, accented = true)
                            val langText = when (data.language) {
                                DetectedLanguage.BANGLA -> s.langBanglaLabel
                                DetectedLanguage.BANGLISH -> s.langBanglishLabel
                                DetectedLanguage.ENGLISH -> s.langEnglishLabel
                            }
                            BadgePill(text = langText)
                            BadgePill(text = "${data.wordCount} ${s.wordsSuffix}")
                        }
                        if (data.weatherOrTimeSummary.isNotBlank()) {
                            Text(
                                text = data.weatherOrTimeSummary,
                                fontFamily = s.uiFont(InterFontFamily),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // 2. Editorial Pull-Quote Box
                if (!data.pullQuote.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.accentSoft,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, palette.accent.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(52.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(palette.accent)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = if (s.isBangla) s.pullQuoteLabel else s.pullQuoteLabel.uppercase(),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp,
                                    color = palette.accent
                                )
                                Text(
                                    text = "“${data.pullQuote}”",
                                    fontFamily = fontForText(data.pullQuote, LoraFontFamily),
                                    fontStyle = FontStyle.Italic,
                                    fontSize = 16.sp,
                                    lineHeight = 24.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                // 3. Inline Route Mini-Map (Canvas projection of real GPS pins)
                EditorialChartCard(title = s.routeMiniMapTitle) {
                    if (data.routePins.isEmpty()) {
                        Text(
                            text = s.noGpsPinsHint,
                            fontFamily = s.uiFont(InterFontFamily),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        RouteMiniMapCanvas(
                            pins = data.routePins,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(168.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.subtleSurface)
                                .border(1.dp, palette.hairline, RoundedCornerShape(12.dp))
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            data.routePins.forEachIndexed { idx, pin ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(palette.subtleSurface)
                                        .padding(horizontal = 7.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = palette.accent, modifier = Modifier.size(12.dp))
                                    Text(
                                        text = "${idx + 1}. ${pin.label.take(18)}",
                                        fontFamily = fontForText(pin.label, InterFontFamily),
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // 4. Interactive Expense Breakdown Donut Chart (animated sweep)
                EditorialChartCard(title = s.expenseChartTitle) {
                    val entries = data.expenseByCategory.entries.filter { it.value > 0.0 }.sortedByDescending { it.value }
                    if (entries.isEmpty()) {
                        Text(
                            text = s.noExpensesChartHint,
                            fontFamily = s.uiFont(InterFontFamily),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val total = data.totalExpenseBdt
                        val catColors = listOf(
                            palette.accent,
                            palette.positive,
                            Color(0xFF5C7B99),
                            Color(0xFFB67E53),
                            MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        var startAnim by remember { mutableStateOf(false) }
                        LaunchedEffect(Unit) { startAnim = true }
                        val sweepScale by animateFloatAsState(
                            targetValue = if (startAnim) 1f else 0f,
                            animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
                            label = "donut_sweep"
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.size(128.dp), contentAlignment = Alignment.Center) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val strokeW = 20.dp.toPx()
                                    val inset = strokeW / 2f
                                    val arcSize = Size(size.width - strokeW, size.height - strokeW)
                                    var angle = -90f
                                    entries.forEachIndexed { idx, (cat, amount) ->
                                        val isHi = selectedCategory == null || selectedCategory == cat
                                        val fullSweep = ((amount / total) * 360.0).toFloat()
                                        val drawSweep = (fullSweep * sweepScale).coerceAtLeast(1f)
                                        drawArc(
                                            color = catColors[idx % catColors.size].copy(alpha = if (isHi) 1f else 0.25f),
                                            startAngle = angle,
                                            sweepAngle = (drawSweep - 2f).coerceAtLeast(0.5f),
                                            useCenter = false,
                                            topLeft = Offset(inset, inset),
                                            size = arcSize,
                                            style = Stroke(width = if (selectedCategory == cat) strokeW + 4.dp.toPx() else strokeW, cap = StrokeCap.Butt)
                                        )
                                        angle += fullSweep
                                    }
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    val shown = selectedCategory?.let { data.expenseByCategory[it] ?: 0.0 } ?: total
                                    Text(
                                        text = "৳${PdfBookExporter.formatBdt(shown)}",
                                        fontFamily = LoraFontFamily,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = selectedCategory?.let { catLabel(it, s.isBangla) } ?: "Total",
                                        fontSize = 9.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                entries.forEachIndexed { idx, (cat, amount) ->
                                    val pct = ((amount / total) * 100).toInt()
                                    val isSel = selectedCategory == cat
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(7.dp))
                                            .background(if (isSel) palette.accentSoft else Color.Transparent)
                                            .clickable { selectedCategory = if (isSel) null else cat }
                                            .padding(horizontal = 6.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(catColors[idx % catColors.size]))
                                            Text(
                                                text = catLabel(cat, s.isBangla),
                                                fontFamily = s.uiFont(InterFontFamily),
                                                fontSize = 11.sp,
                                                fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        Text(
                                            text = "৳${PdfBookExporter.formatBdt(amount)} ($pct%)",
                                            fontFamily = InterFontFamily,
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. Animated Daily Time & Activity Bar Chart
                EditorialChartCard(title = s.activityChartTitle) {
                    val bars = listOf(
                        Triple(
                            if (s.isBangla) "সেশন সম্পন্ন" else "Sessions",
                            data.sessionsCompleted,
                            data.sessionsTotal.coerceAtLeast(1)
                        ),
                        Triple(
                            if (s.isBangla) "লেখা নোট" else "Notes",
                            data.notesCount,
                            maxOf(data.notesCount, data.sessionsTotal, 1)
                        ),
                        Triple(
                            s.photosLabel,
                            data.photoPaths.size,
                            maxOf(data.photoPaths.size, 4)
                        ),
                        Triple(
                            s.videosLabel,
                            data.videoPaths.size,
                            maxOf(data.videoPaths.size, 2)
                        )
                    )
                    var go by remember { mutableStateOf(false) }
                    LaunchedEffect(Unit) { go = true }

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        bars.forEachIndexed { idx, (label, value, maxVal) ->
                            val frac by animateFloatAsState(
                                targetValue = if (go) (value.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f) else 0f,
                                animationSpec = tween(650 + idx * 110, easing = FastOutSlowInEasing),
                                label = "bar_$idx"
                            )
                            val barColor = if (idx % 2 == 0) palette.accent else palette.positive
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(label, fontFamily = s.uiFont(InterFontFamily), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        text = if (idx == 0) "$value / ${data.sessionsTotal}" else "$value",
                                        fontFamily = InterFontFamily,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(9.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(palette.subtleSurface)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(frac)
                                            .height(9.dp)
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(barColor)
                                    )
                                }
                            }
                        }
                    }
                }

                // 6. Editorial Story Layout
                if (data.storyBody.isNotBlank()) {
                    EditorialChartCard(title = s.storySpreadTitle) {
                        Text(
                            text = data.storyBody,
                            fontFamily = fontForText(data.storyBody, LoraFontFamily),
                            fontSize = 15.sp,
                            lineHeight = 25.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // 7. Photo & Video Spread
                if (data.photoPaths.isNotEmpty() || data.videoPaths.isNotEmpty()) {
                    EditorialChartCard(title = s.mediaSpreadTitle) {
                        val combined = data.photoPaths.map { it to false } + data.videoPaths.map { it to true }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            combined.chunked(2).forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    pair.forEach { (path, isVideo) ->
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(4f / 3f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(if (isVideo) Color(0xFF141820) else palette.subtleSurface)
                                                .border(1.dp, palette.hairline, RoundedCornerShape(12.dp))
                                                .clickable {
                                                    if (isVideo) playingVideo = path else zoomedPhoto = path
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (!isVideo) {
                                                LocalPhotoImage(path, data.title, Modifier.fillMaxSize())
                                            } else {
                                                Icon(Icons.Outlined.PlayCircleOutline, contentDescription = s.videosLabel, tint = Color.White, modifier = Modifier.size(34.dp))
                                            }
                                        }
                                    }
                                    if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                // 8. Companion & Topic Tags
                if (data.people.isNotEmpty() || data.tags.isNotEmpty()) {
                    EditorialChartCard(title = "${s.peopleLabel} & ${s.autoTagsLabel}") {
                        if (data.people.isNotEmpty()) PeoplePillsRow(data.people)
                        if (data.tags.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                data.tags.forEach { tag ->
                                    BadgePill(text = tag, accented = true)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    zoomedPhoto?.let { path ->
        FullScreenPhotoViewer(photoPath = path, caption = data.title, onDismiss = { zoomedPhoto = null })
    }
    playingVideo?.let { path ->
        FullScreenVideoDialog(videoPath = path, caption = data.title, onDismiss = { playingVideo = null })
    }
}

@Composable
private fun RouteMiniMapCanvas(
    pins: List<RouteMiniPin>,
    modifier: Modifier = Modifier
) {
    val palette = LocalJournalPalette.current
    val gridColor = palette.hairline
    val lineColor = palette.accent
    val startColor = palette.positive
    val surfaceColor = MaterialTheme.colorScheme.surface

    var reveal by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { reveal = true }
    val progress by animateFloatAsState(
        targetValue = if (reveal) 1f else 0f,
        animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing),
        label = "minimap_reveal"
    )

    Canvas(modifier = modifier) {
        val pad = 28.dp.toPx()
        val w = size.width - pad * 2
        val h = size.height - pad * 2

        // Subtle cartographic grid lines
        for (i in 1..4) {
            val gx = (size.width / 5f) * i
            val gy = (size.height / 5f) * i
            drawLine(gridColor, Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 0.75.dp.toPx())
            drawLine(gridColor, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 0.75.dp.toPx())
        }

        val minLat = pins.minOf { it.latitude }
        val maxLat = pins.maxOf { it.latitude }
        val minLon = pins.minOf { it.longitude }
        val maxLon = pins.maxOf { it.longitude }
        val latSpan = abs(maxLat - minLat).coerceAtLeast(0.01)
        val lonSpan = abs(maxLon - minLon).coerceAtLeast(0.01)

        val points = pins.map { p ->
            if (pins.size == 1) {
                Offset(size.width / 2f, size.height / 2f)
            } else {
                val x = pad + ((p.longitude - minLon) / lonSpan).toFloat() * w
                val y = pad + (1f - ((p.latitude - minLat) / latSpan).toFloat()) * h
                Offset(x, y)
            }
        }

        if (points.size >= 2) {
            val path = Path().apply {
                moveTo(points.first().x, points.first().y)
                for (i in 1 until points.size) {
                    val prev = points[i - 1]
                    val curr = points[i]
                    val cx = (prev.x + curr.x) / 2f
                    val cy = (prev.y + curr.y) / 2f - 10.dp.toPx()
                    quadraticTo(cx, cy, curr.x, curr.y)
                }
            }
            drawPath(
                path = path,
                color = lineColor.copy(alpha = 0.25f),
                style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
            )
            drawPath(
                path = path,
                color = lineColor.copy(alpha = progress),
                style = Stroke(
                    width = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 8f), 0f)
                )
            )
        }

        points.forEachIndexed { idx, pt ->
            val radius = (if (idx == 0 || idx == points.lastIndex) 8.dp else 6.dp).toPx() * (0.4f + 0.6f * progress)
            val fill = when (idx) {
                0 -> startColor
                points.lastIndex -> lineColor
                else -> surfaceColor
            }
            drawCircle(color = lineColor.copy(alpha = 0.16f), radius = radius + 6.dp.toPx(), center = pt)
            drawCircle(color = fill, radius = radius, center = pt)
            if (idx != 0 && idx != points.lastIndex) {
                drawCircle(color = lineColor, radius = radius, center = pt, style = Stroke(width = 2.dp.toPx()))
            }
        }
    }
}

@Composable
private fun EditorialChartCard(
    title: String,
    content: @Composable () -> Unit
) {
    val palette = LocalJournalPalette.current
    val s = LocalAppStrings.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, palette.hairline, RoundedCornerShape(14.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = if (s.isBangla) title else title.uppercase(),
                fontFamily = s.uiFont(InterFontFamily),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = if (s.isBangla) 0.sp else 1.sp,
                color = palette.accent
            )
            content()
        }
    }
}

@Composable
private fun BadgePill(text: String, accented: Boolean = false) {
    val palette = LocalJournalPalette.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (accented) palette.accentSoft else palette.subtleSurface)
            .border(0.75.dp, if (accented) palette.accent.copy(alpha = 0.35f) else palette.hairline, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            fontFamily = fontForText(text, InterFontFamily),
            fontSize = 10.sp,
            fontWeight = if (accented) FontWeight.SemiBold else FontWeight.Medium,
            color = if (accented) palette.accent else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun catLabel(cat: ExpenseCategory, isBangla: Boolean): String = when (cat) {
    ExpenseCategory.TRANSPORT -> if (isBangla) "যাতায়াত" else "Transport"
    ExpenseCategory.FOOD -> if (isBangla) "খাবার" else "Food"
    ExpenseCategory.STAY -> if (isBangla) "থাকা" else "Stay"
    ExpenseCategory.TICKET -> if (isBangla) "টিকিট" else "Ticket"
    ExpenseCategory.OTHER -> if (isBangla) "অন্যান্য" else "Other"
}
