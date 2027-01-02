package com.example.ui.screens.field

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.AltRoute
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppThemeId
import com.example.data.model.FieldSession
import com.example.data.service.FieldLiveStatus
import com.example.data.service.FieldPhase
import com.example.data.service.LfeScheduleTemplate
import com.example.data.service.LiveWeather
import com.example.data.service.PdfBookExporter
import com.example.ui.components.AnimatedProgressRing
import com.example.ui.components.BookCompilerDialog
import com.example.ui.components.LiveWeatherPill
import com.example.ui.components.SmartDailyPageData
import com.example.ui.components.SmartDailyPageDialog
import com.example.ui.components.ambientPaperShimmer
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalJournalPalette
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.fontForText
import kotlinx.coroutines.delay

@Composable
fun FieldPlanScreen(
    sessions: List<FieldSession>,
    savedPeople: List<String>,
    onBack: () -> Unit,
    onLoadTemplate: () -> Unit,
    onResetSchedule: () -> Unit,
    onSaveSession: (FieldSession) -> Unit,
    onToggleCompleted: (sessionId: String, completed: Boolean) -> Unit,
    onToggleReminder: (session: FieldSession, enabled: Boolean) -> Unit,
    onCopyMedia: suspend (Uri, Boolean) -> Result<String>,
    onExportDayPdf: (dayNumber: Int, dayLabel: String, daySessions: List<FieldSession>) -> Unit,
    onExportFullPdf: () -> Unit,
    onCreateOrOpenJourney: () -> Unit,
    onShowMessage: (String) -> Unit,
    currentThemeId: AppThemeId = AppThemeId.ALABASTER,
    onCompile12DayBook: (title: String, author: String, themeId: AppThemeId) -> Unit = { _, _, _ -> },
    liveWeather: LiveWeather? = null,
    isRefreshingWeather: Boolean = false,
    onRefreshWeather: () -> Unit = {},
    onOpenStepTracker: () -> Unit = {}
) {
    val palette = LocalJournalPalette.current
    val s = LocalAppStrings.current
    val haptics = LocalHapticFeedback.current

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    val liveStatus = remember(sessions, nowMs) {
        LfeScheduleTemplate.computeLiveStatus(sessions, nowMs)
    }

    var selectedDay by remember { mutableIntStateOf(liveStatus.currentDayNumber.coerceIn(1, LfeScheduleTemplate.TOTAL_DAYS)) }
    var activeSheetSession by remember { mutableStateOf<FieldSession?>(null) }
    var showResetDialog by remember { mutableStateOf(false) }
    var showSmartDayPage by remember { mutableStateOf(false) }
    var showBookCompiler by remember { mutableStateOf(false) }

    val daySessions = remember(sessions, selectedDay) {
        sessions.filter { it.dayNumber == selectedDay }.sortedBy { it.sortOrder }
    }
    val dayLabel = daySessions.firstOrNull()?.dayLabel ?: "Day $selectedDay"
    val dayDoneCount = daySessions.count { it.isCompleted }
    val dayExpenseTotal = daySessions.sumOf { it.expenseBdt }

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
            IconButton(onClick = onBack, modifier = Modifier.testTag("field_plan_back_button")) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = s.back)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = LfeScheduleTemplate.PROGRAM_CODE,
                    fontFamily = LoraFontFamily,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = LfeScheduleTemplate.PROGRAM_DATE_SPAN,
                        fontFamily = s.uiFont(InterFontFamily),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    LiveWeatherPill(
                        weather = liveWeather,
                        isRefreshing = isRefreshingWeather,
                        onRefresh = onRefreshWeather
                    )
                }
            }
            IconButton(
                onClick = onOpenStepTracker,
                modifier = Modifier.testTag("field_open_step_tracker_button")
            ) {
                Icon(Icons.AutoMirrored.Outlined.DirectionsWalk, contentDescription = s.stepTrackerTitle, tint = palette.accent)
            }
            if (sessions.isNotEmpty()) {
                IconButton(
                    onClick = { showBookCompiler = true },
                    modifier = Modifier.testTag("field_compile_book_button")
                ) {
                    Icon(Icons.Outlined.AutoStories, contentDescription = s.build12DayBook, tint = palette.accent)
                }
                IconButton(
                    onClick = onExportFullPdf,
                    modifier = Modifier.testTag("field_export_full_pdf_button")
                ) {
                    Icon(Icons.Outlined.PictureAsPdf, contentDescription = s.exportFullLfePdf, tint = palette.accent)
                }
                IconButton(
                    onClick = { showResetDialog = true },
                    modifier = Modifier.testTag("field_reset_schedule_button")
                ) {
                    Icon(Icons.Outlined.RestartAlt, contentDescription = s.fieldResetSchedule, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = palette.hairline)

        if (sessions.isEmpty()) {
            // Opt-in Template Loader
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, palette.hairline, RoundedCornerShape(18.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(60.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(palette.accentSoft)
                                .border(1.dp, palette.accent.copy(alpha = 0.35f), RoundedCornerShape(16.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.Explore, contentDescription = null, tint = palette.accent, modifier = Modifier.size(30.dp))
                        }
                        Text(
                            text = LfeScheduleTemplate.PROGRAM_CODE,
                            fontFamily = LoraFontFamily,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = s.fieldEmptyDesc,
                            fontFamily = s.uiFont(InterFontFamily),
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onLoadTemplate,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = MaterialTheme.colorScheme.onPrimary),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("load_lfe_schedule_button")
                        ) {
                            Text(s.fieldLoadTemplate, fontFamily = s.uiFont(InterFontFamily), fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Live "Now & Up Next" Card
                item {
                    LiveStatusCard(
                        status = liveStatus,
                        totalExpenseBdt = sessions.sumOf { it.expenseBdt },
                        onJumpToToday = { selectedDay = liveStatus.currentDayNumber },
                        onOpenActiveSession = { liveStatus.activeSession?.let { activeSheetSession = it } },
                        onOpenJourney = onCreateOrOpenJourney,
                        onOpenBookCompiler = { showBookCompiler = true },
                        hasLinkedJourney = sessions.any { !it.linkedJourneyId.isNullOrBlank() }
                    )
                }

                // Horizontal Day Filter Strip (Day 1..12 with completion dots)
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for (day in 1..LfeScheduleTemplate.TOTAL_DAYS) {
                            val itemsForDay = sessions.filter { it.dayNumber == day }
                            val done = itemsForDay.count { it.isCompleted }
                            val allDone = itemsForDay.isNotEmpty() && done == itemsForDay.size
                            val hasAny = done > 0 || itemsForDay.any { it.hasContent }
                            val selected = selectedDay == day
                            val isToday = liveStatus.phase == FieldPhase.ACTIVE && liveStatus.currentDayNumber == day

                            Column(
                                modifier = Modifier
                                    .height(50.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) palette.accent else MaterialTheme.colorScheme.surface)
                                    .border(
                                        1.dp,
                                        when {
                                            selected -> palette.accent
                                            isToday -> palette.accent.copy(alpha = 0.65f)
                                            else -> palette.hairline
                                        },
                                        RoundedCornerShape(12.dp)
                                    )
                                    .clickable { selectedDay = day }
                                    .padding(horizontal = 14.dp)
                                    .testTag("field_day_pill_$day"),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = if (s.isBangla) "দিন $day" else "Day $day",
                                    fontFamily = s.uiFont(InterFontFamily),
                                    fontSize = 12.sp,
                                    fontWeight = if (selected || isToday) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                selected -> MaterialTheme.colorScheme.onPrimary
                                                allDone -> palette.positive
                                                hasAny -> palette.accent
                                                else -> palette.hairline
                                            }
                                        )
                                )
                            }
                        }
                    }
                }

                // Selected Day Header + Smart Page + Export Day Report (PDF)
                item {
                    AnimatedContent(
                        targetState = selectedDay,
                        transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
                        label = "field_day_header_anim"
                    ) { d ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.subtleSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, palette.hairline, RoundedCornerShape(14.dp))
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = if (s.isBangla) "দিন $d — $dayLabel" else "Day $d — $dayLabel",
                                    fontFamily = s.uiFont(LoraFontFamily),
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                val sub = buildString {
                                    append("$dayDoneCount / ${daySessions.size} ${s.fieldCompleted.lowercase()}")
                                    if (dayExpenseTotal > 0.0) {
                                        append(" • ৳ ${PdfBookExporter.formatBdt(dayExpenseTotal)}")
                                    }
                                }
                                Text(
                                    text = sub,
                                    fontFamily = s.uiFont(InterFontFamily),
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { showSmartDayPage = true },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = MaterialTheme.colorScheme.onPrimary),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("field_smart_day_page_button")
                                ) {
                                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(s.smartPageView, fontFamily = s.uiFont(InterFontFamily), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { onExportDayPdf(selectedDay, dayLabel, daySessions) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("field_export_day_pdf_button")
                                ) {
                                    Icon(Icons.Outlined.Description, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(s.exportDayReportPdf, fontFamily = s.uiFont(InterFontFamily), fontSize = 12.sp, color = palette.accent, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                }
                            }
                        }
                    }
                    }
                }

                // Session Cards for Selected Day
                items(daySessions, key = { it.id }) { session ->
                    val isActiveNow = liveStatus.activeSession?.id == session.id
                    FieldSessionCard(
                        session = session,
                        isActiveNow = isActiveNow,
                        onOpenCapture = { activeSheetSession = session },
                        onToggleComplete = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onToggleCompleted(session.id, !session.isCompleted)
                        }
                    )
                }
            }
        }
    }

    activeSheetSession?.let { current ->
        SessionCaptureSheet(
            session = current,
            savedPeople = savedPeople,
            onCopyMedia = onCopyMedia,
            onToggleReminder = onToggleReminder,
            onShowMessage = onShowMessage,
            onDismiss = { activeSheetSession = null },
            onSave = { updated ->
                onSaveSession(updated)
                activeSheetSession = null
            }
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text(s.fieldResetTitle, fontFamily = s.uiFont(LoraFontFamily)) },
            text = { Text(s.fieldResetBody, fontFamily = s.uiFont(InterFontFamily)) },
            confirmButton = {
                TextButton(onClick = {
                    showResetDialog = false
                    onResetSchedule()
                }) {
                    Text(s.fieldResetSchedule, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) { Text(s.cancel) }
            }
        )
    }

    if (showSmartDayPage) {
        SmartDailyPageDialog(
            data = remember(selectedDay, dayLabel, daySessions, s.isBangla, liveWeather) {
                SmartDailyPageData.fromFieldDay(selectedDay, dayLabel, daySessions, s.isBangla, liveWeather?.formatStamp(s.isBangla).orEmpty())
            },
            onDismiss = { showSmartDayPage = false }
        )
    }

    if (showBookCompiler) {
        BookCompilerDialog(
            defaultTitle = LfeScheduleTemplate.PROGRAM_CODE,
            defaultThemeId = currentThemeId,
            chapterCount = sessions.map { it.dayNumber }.distinct().size,
            photoCount = sessions.sumOf { it.photoPaths.size },
            videoCount = sessions.sumOf { it.videoPaths.size },
            totalExpenseBdt = sessions.sumOf { it.expenseBdt },
            onDismiss = { showBookCompiler = false },
            onCompile = { title, author, themeId ->
                showBookCompiler = false
                onCompile12DayBook(title, author, themeId)
            }
        )
    }
}

@Composable
private fun LiveStatusCard(
    status: FieldLiveStatus,
    totalExpenseBdt: Double,
    onJumpToToday: () -> Unit,
    onOpenActiveSession: () -> Unit,
    onOpenJourney: () -> Unit,
    onOpenBookCompiler: () -> Unit,
    hasLinkedJourney: Boolean
) {
    val palette = LocalJournalPalette.current
    val s = LocalAppStrings.current
    val progress = if (status.totalSessions > 0) status.totalCompleted.toFloat() / status.totalSessions.toFloat() else 0f

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, palette.accent.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
    ) {
        Column(
            modifier = Modifier
                .background(palette.accentSoft)
                .ambientPaperShimmer(palette.accent, alphaPeak = 0.05f)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = when (status.phase) {
                            FieldPhase.UPCOMING -> if (s.isBangla) "শুরু হতে ${status.daysUntilStart} দিন বাকি" else "STARTS IN ${status.daysUntilStart} ${if (status.daysUntilStart == 1) "DAY" else "DAYS"}"
                            FieldPhase.ACTIVE -> if (s.isBangla) "দিন ${status.currentDayNumber} / ১২ • এখন চলছে" else "DAY ${status.currentDayNumber} OF 12 • LIVE"
                            FieldPhase.COMPLETED -> if (s.isBangla) "সফর সম্পন্ন" else "FIELD VISIT COMPLETE"
                        },
                        fontFamily = s.uiFont(InterFontFamily),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.9.sp,
                        color = palette.accent
                    )
                    Text(
                        text = "${status.totalCompleted} / ${status.totalSessions} ${s.fieldCompleted.lowercase()}",
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                AnimatedProgressRing(
                    progress = progress,
                    accentColor = palette.accent,
                    trackColor = MaterialTheme.colorScheme.surface,
                    size = 48.dp,
                    strokeWidth = 4.dp
                ) {
                    Text(
                        text = "${(progress * 100).toInt()}%",
                        fontFamily = InterFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.accent
                    )
                }
            }

            when (status.phase) {
                FieldPhase.ACTIVE -> {
                    val active = status.activeSession
                    if (active != null) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .border(1.dp, palette.hairline, RoundedCornerShape(10.dp))
                                .clickable(onClick = onOpenActiveSession)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = active.timeRangeLabel,
                                fontFamily = InterFontFamily,
                                fontSize = 11.sp,
                                color = palette.accent,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = active.title,
                                fontFamily = LoraFontFamily,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    status.nextSession?.let { next ->
                        val cd = status.minutesUntilNext?.let { LfeScheduleTemplate.formatCountdown(it, s.isBangla) }.orEmpty()
                        Text(
                            text = if (s.isBangla) "পরবর্তী: ${next.title} (${next.startTimeLabel}${if (cd.isNotBlank()) " • $cd" else ""})"
                            else "Up next: ${next.title} (${next.startTimeLabel}${if (cd.isNotBlank()) " • $cd" else ""})",
                            fontFamily = s.uiFont(InterFontFamily),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                FieldPhase.UPCOMING -> {
                    Text(
                        text = if (s.isBangla) "প্রথম দিন: ২ জানুয়ারি ২০২৭ • সকাল ৯:০০ — On the way" else "Day 1 begins Sat, 2 Jan 2027 • 9:00 AM — On the way",
                        fontFamily = s.uiFont(InterFontFamily),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                FieldPhase.COMPLETED -> {
                    val spend = if (totalExpenseBdt > 0.0) " • ৳ ${PdfBookExporter.formatBdt(totalExpenseBdt)}" else ""
                    Text(
                        text = "${status.totalCompleted} / ${status.totalSessions} ${s.fieldCompleted.lowercase()}$spend",
                        fontFamily = s.uiFont(InterFontFamily),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                color = palette.accent,
                trackColor = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onOpenBookCompiler,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = MaterialTheme.colorScheme.onPrimary),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("field_build_12day_book_button")
                ) {
                    Icon(Icons.Outlined.AutoStories, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = s.build12DayBook,
                        fontFamily = s.uiFont(InterFontFamily),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = onOpenJourney,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(48.dp).testTag("field_link_journey_button")
                ) {
                    Icon(Icons.Outlined.AltRoute, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (hasLinkedJourney) s.journalTreeTab else s.fieldCreateJourney,
                        fontFamily = s.uiFont(InterFontFamily),
                        fontSize = 11.sp,
                        color = palette.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (status.phase == FieldPhase.ACTIVE) {
                TextButton(onClick = onJumpToToday, modifier = Modifier.align(Alignment.End).height(48.dp)) {
                    Text(s.fieldToday, fontFamily = s.uiFont(InterFontFamily), fontSize = 12.sp, color = palette.accent, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun FieldSessionCard(
    session: FieldSession,
    isActiveNow: Boolean,
    onOpenCapture: () -> Unit,
    onToggleComplete: () -> Unit
) {
    val palette = LocalJournalPalette.current
    val s = LocalAppStrings.current

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (isActiveNow) 1.5.dp else 1.dp,
                color = when {
                    isActiveNow -> palette.accent
                    session.isCompleted -> palette.positive.copy(alpha = 0.45f)
                    else -> palette.hairline
                },
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onOpenCapture)
            .testTag("field_session_card_${session.id}")
    ) {
        Row(
            modifier = Modifier.padding(start = 6.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.Top
        ) {
            IconButton(
                onClick = onToggleComplete,
                modifier = Modifier.testTag("field_session_check_${session.id}")
            ) {
                Icon(
                    imageVector = if (session.isCompleted) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                    contentDescription = if (session.isCompleted) s.fieldCompleted else s.fieldMarkComplete,
                    tint = if (session.isCompleted) palette.positive else if (isActiveNow) palette.accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f).padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Outlined.Schedule, contentDescription = null, tint = if (isActiveNow) palette.accent else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(13.dp))
                    Text(
                        text = session.timeRangeLabel,
                        fontFamily = InterFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isActiveNow) palette.accent else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isActiveNow) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(palette.accent)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text("NOW", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary)
                        }
                    }
                    if (session.reminderEnabled) {
                        Icon(Icons.Outlined.NotificationsActive, contentDescription = s.fieldReminderLabel, tint = palette.accent, modifier = Modifier.size(13.dp))
                    }
                }

                Text(
                    text = session.title,
                    fontFamily = fontForText(session.title, LoraFontFamily),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                val snippet = session.keyObservation.ifBlank { session.notes }
                if (snippet.isNotBlank()) {
                    Text(
                        text = snippet,
                        fontFamily = fontForText(snippet, InterFontFamily),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (session.photoPaths.isNotEmpty() || session.videoPaths.isNotEmpty() || session.hasLocation || session.expenseBdt > 0.0 || session.areaVillage.isNotBlank()) {
                    Row(
                        modifier = Modifier.padding(top = 2.dp).horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (session.areaVillage.isNotBlank()) {
                            MetaChip(text = session.areaVillage)
                        }
                        if (session.hasLocation || !session.locationName.isNullOrBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = palette.accent, modifier = Modifier.size(12.dp))
                                Text(
                                    text = session.locationName?.take(22) ?: "GPS",
                                    fontSize = 10.sp,
                                    color = palette.accent
                                )
                            }
                        }
                        if (session.photoPaths.isNotEmpty()) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(12.dp))
                                Text("${session.photoPaths.size}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (session.videoPaths.isNotEmpty()) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                Icon(Icons.Outlined.Videocam, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(12.dp))
                                Text("${session.videoPaths.size}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (session.expenseBdt > 0.0) {
                            Text("৳ ${PdfBookExporter.formatBdt(session.expenseBdt)}", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = palette.accent)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetaChip(text: String) {
    val palette = LocalJournalPalette.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(palette.subtleSurface)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            fontFamily = fontForText(text, InterFontFamily),
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}
