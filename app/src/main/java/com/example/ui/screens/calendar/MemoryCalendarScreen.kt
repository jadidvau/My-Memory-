package com.example.ui.screens.calendar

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AltRoute
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Journey
import com.example.data.model.JourneyNode
import com.example.data.model.MediaItem
import com.example.data.model.MediaItemType
import com.example.data.model.MemoryEntry
import com.example.ui.components.DateFormatters
import com.example.ui.components.FullScreenPhotoViewer
import com.example.ui.components.FullScreenVideoDialog
import com.example.ui.components.LocalPhotoImage
import com.example.ui.components.PeoplePillsRow
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalJournalPalette
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.fontForText
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private data class DayKey(val year: Int, val month: Int, val day: Int)

private fun timestampToDayKey(ms: Long): DayKey {
    val c = Calendar.getInstance().apply { timeInMillis = ms }
    return DayKey(c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH))
}

private sealed interface CalendarMemoryRow {
    val timestamp: Long
    data class EntryItem(val entry: MemoryEntry) : CalendarMemoryRow {
        override val timestamp: Long get() = entry.createdAt
    }
    data class MediaRow(val media: MediaItem) : CalendarMemoryRow {
        override val timestamp: Long get() = media.takenAt
    }
    data class JourneyNodeRow(val journey: Journey, val node: JourneyNode) : CalendarMemoryRow {
        override val timestamp: Long get() = node.arrivedAt
    }
}

@Composable
fun MemoryCalendarScreen(
    entries: List<MemoryEntry>,
    photos: List<MediaItem>,
    videos: List<MediaItem>,
    journeys: List<Journey>,
    onBack: () -> Unit,
    onOpenNotebook: (notebookId: String) -> Unit,
    onOpenJourney: (journeyId: String) -> Unit
) {
    val palette = LocalJournalPalette.current
    val s = LocalAppStrings.current

    val todayKey = remember { timestampToDayKey(System.currentTimeMillis()) }
    var displayYear by remember { mutableIntStateOf(todayKey.year) }
    var displayMonth by remember { mutableIntStateOf(todayKey.month) }
    var selectedDay by remember { mutableStateOf(todayKey) }

    var zoomedPhoto by remember { mutableStateOf<Pair<String, String>?>(null) }
    var playingVideo by remember { mutableStateOf<Pair<String, String>?>(null) }

    val memoriesByDay = remember(entries, photos, videos, journeys) {
        val map = mutableMapOf<DayKey, MutableList<CalendarMemoryRow>>()
        entries.forEach { e ->
            map.getOrPut(timestampToDayKey(e.createdAt)) { mutableListOf() }.add(CalendarMemoryRow.EntryItem(e))
        }
        photos.forEach { p ->
            map.getOrPut(timestampToDayKey(p.takenAt)) { mutableListOf() }.add(CalendarMemoryRow.MediaRow(p))
        }
        videos.forEach { v ->
            map.getOrPut(timestampToDayKey(v.takenAt)) { mutableListOf() }.add(CalendarMemoryRow.MediaRow(v))
        }
        journeys.forEach { j ->
            j.nodes.forEach { n ->
                map.getOrPut(timestampToDayKey(n.arrivedAt)) { mutableListOf() }.add(CalendarMemoryRow.JourneyNodeRow(j, n))
            }
        }
        map.mapValues { (_, list) -> list.sortedByDescending { it.timestamp } }
    }

    val monthLabel = remember(displayYear, displayMonth, s.isBangla) {
        val cal = Calendar.getInstance().apply { set(displayYear, displayMonth, 1) }
        val loc = if (s.isBangla) Locale("bn", "BD") else Locale.getDefault()
        SimpleDateFormat("MMMM yyyy", loc).format(cal.time)
    }

    val calendarCells = remember(displayYear, displayMonth) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, displayYear)
            set(Calendar.MONTH, displayMonth)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val firstDayOfWeek = cal.get(Calendar.DAY_OF_WEEK) - 1 // 0 = Sun
        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        buildList<Int?> {
            repeat(firstDayOfWeek) { add(null) }
            for (d in 1..maxDay) add(d)
            while (size % 7 != 0) add(null)
        }
    }

    val selectedRows = memoriesByDay[selectedDay].orEmpty()
    val weekdayLabels = if (s.isBangla) {
        listOf("রবি", "সোম", "মঙ্গল", "বুধ", "বৃহ", "শুক্র", "শনি")
    } else {
        listOf("S", "M", "T", "W", "T", "F", "S")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("calendar_back_button")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = s.back)
            }
            Text(
                text = s.calendarTitle,
                fontFamily = s.uiFont(LoraFontFamily),
                fontSize = 21.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        HorizontalDivider(thickness = 1.dp, color = palette.hairline)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.paperSurface,
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                        .border(1.dp, palette.hairline, RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        // Month Navigation
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = {
                                if (displayMonth == 0) {
                                    displayMonth = 11
                                    displayYear--
                                } else displayMonth--
                            }) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous month", tint = palette.accent)
                            }
                            Text(
                                text = monthLabel,
                                fontFamily = s.uiFont(LoraFontFamily),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            IconButton(onClick = {
                                if (displayMonth == 11) {
                                    displayMonth = 0
                                    displayYear++
                                } else displayMonth++
                            }) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next month", tint = palette.accent)
                            }
                        }

                        // Weekday headers
                        Row(modifier = Modifier.fillMaxWidth()) {
                            weekdayLabels.forEach { label ->
                                Text(
                                    text = label,
                                    fontFamily = s.uiFont(InterFontFamily),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        // Calendar Grid
                        calendarCells.chunked(7).forEach { week ->
                            Row(modifier = Modifier.fillMaxWidth()) {
                                week.forEach { day ->
                                    if (day == null) {
                                        Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                                    } else {
                                        val key = DayKey(displayYear, displayMonth, day)
                                        val hasMemories = memoriesByDay.containsKey(key)
                                        val isSelected = selectedDay == key
                                        val isToday = todayKey == key

                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1f)
                                                .padding(2.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(if (isSelected) palette.accentSoft else Color.Transparent)
                                                .border(
                                                    width = if (isSelected || isToday) 1.dp else 0.dp,
                                                    color = when {
                                                        isSelected -> palette.accent
                                                        isToday -> palette.hairline
                                                        else -> Color.Transparent
                                                    },
                                                    shape = RoundedCornerShape(10.dp)
                                                )
                                                .clickable { selectedDay = key },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Text(
                                                    text = day.toString(),
                                                    fontFamily = InterFontFamily,
                                                    fontSize = 13.sp,
                                                    fontWeight = if (isSelected || hasMemories) FontWeight.SemiBold else FontWeight.Normal,
                                                    color = if (isSelected) palette.accent else MaterialTheme.colorScheme.onSurface
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .size(5.dp)
                                                        .clip(CircleShape)
                                                        .background(if (hasMemories) palette.accent else Color.Transparent)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Selected Day Heading
            item {
                val cal = Calendar.getInstance().apply { set(selectedDay.year, selectedDay.month, selectedDay.day) }
                Row(
                    modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = DateFormatters.fullDate(cal.timeInMillis),
                        fontFamily = s.uiFont(LoraFontFamily),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (selectedRows.isNotEmpty()) {
                        Text(
                            text = "${selectedRows.size} ${s.memoriesOnDateSuffix}",
                            fontFamily = s.uiFont(InterFontFamily),
                            fontSize = 12.sp,
                            color = palette.accent
                        )
                    }
                }
            }

            if (selectedRows.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .widthIn(max = 640.dp)
                            .fillMaxWidth()
                            .border(1.dp, palette.hairline, RoundedCornerShape(12.dp))
                    ) {
                        Text(
                            text = s.noMemoriesOnDate,
                            fontFamily = s.uiFont(InterFontFamily),
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(24.dp)
                        )
                    }
                }
            } else {
                items(selectedRows) { row ->
                    when (row) {
                        is CalendarMemoryRow.EntryItem -> {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .widthIn(max = 640.dp)
                                    .fillMaxWidth()
                                    .border(1.dp, palette.hairline, RoundedCornerShape(12.dp))
                                    .clickable { onOpenNotebook(row.entry.notebookId) }
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Outlined.MenuBook, contentDescription = null, tint = palette.accent, modifier = Modifier.size(15.dp))
                                        Text(DateFormatters.time(row.entry.createdAt), fontFamily = InterFontFamily, fontSize = 11.sp, color = palette.accent)
                                    }
                                    Text(row.entry.title, fontFamily = fontForText(row.entry.title, LoraFontFamily), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (row.entry.previewText.isNotBlank()) {
                                        Text(row.entry.previewText, fontFamily = fontForText(row.entry.previewText, InterFontFamily), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                    PeoplePillsRow(row.entry.people)
                                }
                            }
                        }
                        is CalendarMemoryRow.MediaRow -> {
                            val item = row.media
                            val isVideo = item.type == MediaItemType.VIDEO
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .widthIn(max = 640.dp)
                                    .fillMaxWidth()
                                    .border(1.dp, palette.hairline, RoundedCornerShape(12.dp))
                                    .clickable {
                                        if (isVideo) playingVideo = item.filePath to item.caption
                                        else zoomedPhoto = item.filePath to item.caption
                                    }
                            ) {
                                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color(0xFF101318)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        val imgPath = if (isVideo) item.thumbnailPath ?: "" else item.filePath
                                        if (imgPath.isNotBlank()) {
                                            LocalPhotoImage(imgPath, item.caption, Modifier.fillMaxSize())
                                        }
                                        if (isVideo) {
                                            Icon(Icons.Outlined.PlayCircleOutline, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            text = if (isVideo) s.videosTitle else s.photosTitle,
                                            fontFamily = s.uiFont(InterFontFamily),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = palette.accent
                                        )
                                        Text(
                                            text = item.caption.ifBlank { DateFormatters.time(item.takenAt) },
                                            fontFamily = fontForText(item.caption, s.uiFont(InterFontFamily)),
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (!item.locationName.isNullOrBlank()) {
                                            Text(item.locationName, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                        }
                                        PeoplePillsRow(item.people)
                                    }
                                }
                            }
                        }
                        is CalendarMemoryRow.JourneyNodeRow -> {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .widthIn(max = 640.dp)
                                    .fillMaxWidth()
                                    .border(1.dp, palette.hairline, RoundedCornerShape(12.dp))
                                    .clickable { onOpenJourney(row.journey.id) }
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Outlined.AltRoute, contentDescription = null, tint = palette.accent, modifier = Modifier.size(15.dp))
                                        Text(
                                            text = "${row.journey.title} • ${DateFormatters.time(row.node.arrivedAt)}",
                                            fontFamily = fontForText(row.journey.title, s.uiFont(InterFontFamily)),
                                            fontSize = 11.sp,
                                            color = palette.accent,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(row.node.title, fontFamily = fontForText(row.node.title, LoraFontFamily), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                    if (row.node.notes.isNotBlank()) {
                                        Text(row.node.notes, fontFamily = fontForText(row.node.notes, InterFontFamily), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                    PeoplePillsRow(row.node.people)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    zoomedPhoto?.let { (path, cap) ->
        FullScreenPhotoViewer(photoPath = path, caption = cap, onDismiss = { zoomedPhoto = null })
    }

    playingVideo?.let { (path, cap) ->
        FullScreenVideoDialog(videoPath = path, caption = cap, onDismiss = { playingVideo = null })
    }
}
