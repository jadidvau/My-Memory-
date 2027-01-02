package com.example.ui.screens.shelf

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AltRoute
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.FieldSession
import com.example.data.model.Journey
import com.example.data.model.JourneyNode
import com.example.data.model.MediaItem
import com.example.data.model.MediaItemType
import com.example.data.model.MemoryEntry
import com.example.data.model.Notebook
import com.example.data.service.FieldPhase
import com.example.data.service.LfeScheduleTemplate
import com.example.ui.components.AnimatedProgressRing
import com.example.ui.components.DateFormatters
import com.example.ui.components.FullScreenPhotoViewer
import com.example.ui.components.FullScreenVideoDialog
import com.example.ui.components.HardcoverNotebookCard
import com.example.ui.components.LocalPhotoImage
import com.example.ui.components.NewNotebookDialog
import com.example.data.service.LiveWeather
import com.example.data.service.WalkTrackingState
import com.example.ui.components.LiveWeatherPill
import com.example.ui.components.PeoplePillsRow
import com.example.ui.components.ambientPaperShimmer
import com.example.ui.screens.journey.CreateEditJourneyDialog
import com.example.ui.screens.journey.JournalTreeCard
import com.example.ui.screens.journey.JournalTreeEmptyCard
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalJournalPalette
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.fontForText

@Composable
fun ShelfScreen(
    notebooks: List<Notebook>,
    journeys: List<Journey>,
    filteredEntries: List<MemoryEntry>,
    searchQuery: String,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onSearchChange: (String) -> Unit,
    onOpenNotebook: (String) -> Unit,
    onOpenMemory: (notebookId: String, entryId: String) -> Unit,
    onSaveNotebook: (title: String, subtitle: String, coverHex: String, iconName: String, existingId: String?) -> Unit,
    onDeleteNotebook: (String) -> Unit,
    onOpenJourney: (String) -> Unit,
    onViewJourneyOnMap: (String) -> Unit,
    onSaveJourney: (title: String, subtitle: String, startLabel: String, destLabel: String, coverHex: String, existingId: String?) -> Unit,
    onDeleteJourney: (String) -> Unit,
    allPeople: List<String> = emptyList(),
    filteredMedia: List<MediaItem> = emptyList(),
    filteredJourneyNodes: List<Pair<Journey, JourneyNode>> = emptyList(),
    onOpenCalendar: () -> Unit = {},
    fieldSessions: List<FieldSession> = emptyList(),
    onOpenFieldPlan: () -> Unit = {},
    onCreateFromLfe201: (() -> Unit)? = null,
    liveWeather: LiveWeather? = null,
    isRefreshingWeather: Boolean = false,
    onRefreshWeather: () -> Unit = {},
    walkTrackingState: WalkTrackingState = WalkTrackingState(),
    walkHistoryCount: Int = 0,
    onOpenStepTracker: () -> Unit = {}
) {
    val palette = LocalJournalPalette.current
    val s = LocalAppStrings.current

    var selectedSection by remember { mutableIntStateOf(0) } // 0 = Notebooks, 1 = Journal Tree
    var showCreateNotebookDialog by remember { mutableStateOf(false) }
    var editingNotebook by remember { mutableStateOf<Notebook?>(null) }
    var deletingNotebook by remember { mutableStateOf<Notebook?>(null) }

    var showCreateJourneyDialog by remember { mutableStateOf(false) }
    var editingJourney by remember { mutableStateOf<Journey?>(null) }
    var deletingJourney by remember { mutableStateOf<Journey?>(null) }
    var zoomedPhoto by remember { mutableStateOf<Pair<String, String>?>(null) }
    var playingVideo by remember { mutableStateOf<Pair<String, String>?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        // Minimal Masthead
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = s.appTitle,
                    fontFamily = s.uiFont(LoraFontFamily),
                    fontSize = 27.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (selectedSection == 0) {
                            if (notebooks.isEmpty()) s.shelfTagline
                            else "${notebooks.size} ${if (notebooks.size == 1) s.notebookCountSingular else s.notebookCountPlural}"
                        } else {
                            "${journeys.size} ${s.journalTreeTab}"
                        },
                        fontFamily = s.uiFont(InterFontFamily),
                        fontSize = 12.sp,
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
            val haptics = LocalHapticFeedback.current
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenCalendar()
                    },
                    modifier = Modifier.testTag("shelf_calendar_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CalendarMonth,
                        contentDescription = s.calendarTitle,
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleTheme()
                    },
                    modifier = Modifier.testTag("theme_toggle_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Palette,
                        contentDescription = "Switch theme",
                        tint = palette.accent
                    )
                }
            }
        }

        // Clean segmented switcher: Notebooks | Journal Tree
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 12.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(palette.subtleSurface)
                .border(1.dp, palette.hairline, RoundedCornerShape(12.dp))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(
                s.notebooksTab to "shelf_tab_notebooks",
                s.journalTreeTab to "shelf_tab_journal_tree",
                s.fieldPlanTab to "shelf_tab_lfe_201"
            ).forEachIndexed { idx, (label, tag) ->
                val active = selectedSection == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (active) MaterialTheme.colorScheme.surface else androidx.compose.ui.graphics.Color.Transparent)
                        .border(
                            width = if (active) 1.dp else 0.dp,
                            color = if (active) palette.hairline else androidx.compose.ui.graphics.Color.Transparent,
                            shape = RoundedCornerShape(9.dp)
                        )
                        .clickable {
                            if (idx == 2) onOpenFieldPlan() else selectedSection = idx
                        }
                        .testTag(tag),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        fontFamily = s.uiFont(InterFontFamily),
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (active) palette.accent else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = palette.hairline)

        AnimatedContent(
            targetState = selectedSection,
            transitionSpec = {
                val forward = targetState > initialState
                (fadeIn(tween(240)) + slideInHorizontally(tween(240)) { if (forward) it / 8 else -it / 8 }) togetherWith
                    (fadeOut(tween(180)) + slideOutHorizontally(tween(180)) { if (forward) -it / 8 else it / 8 })
            },
            label = "shelf_section_anim"
        ) { section ->
        if (section == 0) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Live LFE 201 Companion Banner
                item {
                    val live = remember(fieldSessions) { LfeScheduleTemplate.computeLiveStatus(fieldSessions) }
                    val subtitle = when {
                        fieldSessions.isEmpty() -> "${LfeScheduleTemplate.PROGRAM_DATE_SPAN} • 12-day schedule"
                        live.phase == FieldPhase.ACTIVE && live.activeSession != null ->
                            "Day ${live.currentDayNumber} • ${live.activeSession.title}"
                        live.phase == FieldPhase.UPCOMING ->
                            "Starts in ${live.daysUntilStart} ${if (live.daysUntilStart == 1) "day" else "days"} • ${live.totalCompleted}/${live.totalSessions}"
                        else -> "${live.totalCompleted}/${live.totalSessions} completed"
                    }
                    val ringProgress = if (live.totalSessions > 0) live.totalCompleted.toFloat() / live.totalSessions.toFloat() else 0f
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .widthIn(max = 680.dp)
                            .fillMaxWidth()
                            .border(1.dp, palette.accent.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                            .clickable(onClick = onOpenFieldPlan)
                            .testTag("shelf_lfe_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .background(palette.accentSoft)
                                .ambientPaperShimmer(palette.accent, alphaPeak = 0.06f)
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AnimatedProgressRing(
                                progress = ringProgress,
                                accentColor = palette.accent,
                                trackColor = MaterialTheme.colorScheme.surface,
                                size = 40.dp,
                                strokeWidth = 3.5.dp
                            ) {
                                Icon(Icons.Outlined.Explore, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = LfeScheduleTemplate.PROGRAM_CODE,
                                    fontFamily = LoraFontFamily,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = subtitle,
                                    fontFamily = s.uiFont(InterFontFamily),
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "→",
                                fontSize = 16.sp,
                                color = palette.accent,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                // Compact Field Walk / Step Tracker quick-launch card
                item {
                    val isLive = walkTrackingState.isTracking
                    val walkSubtitle = if (isLive) {
                        val badge = if (walkTrackingState.isPaused) s.walkPausedBadge else s.walkLiveBadge
                        "$badge • ${walkTrackingState.steps} ${s.walkStepsUnit} • ${"%.2f".format(java.util.Locale.US, walkTrackingState.totalDistanceKm)} km"
                    } else if (walkHistoryCount > 0) {
                        "${s.stepTrackerSubtitle} • $walkHistoryCount"
                    } else {
                        s.stepTrackerSubtitle
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .widthIn(max = 680.dp)
                            .fillMaxWidth()
                            .border(
                                width = 1.dp,
                                color = if (isLive) palette.positive.copy(alpha = 0.6f) else palette.hairline,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable(onClick = onOpenStepTracker)
                            .testTag("shelf_step_tracker_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .background(if (isLive) palette.positive.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface)
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isLive) palette.positive.copy(alpha = 0.16f) else palette.accentSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.DirectionsWalk,
                                    contentDescription = s.stepTrackerTitle,
                                    tint = if (isLive) palette.positive else palette.accent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(
                                    text = s.stepTrackerTitle,
                                    fontFamily = s.uiFont(LoraFontFamily),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = walkSubtitle,
                                    fontFamily = s.uiFont(InterFontFamily),
                                    fontSize = 11.sp,
                                    color = if (isLive) palette.positive else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "→",
                                fontSize = 15.sp,
                                color = if (isLive) palette.positive else palette.accent,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                if (notebooks.isNotEmpty()) {
                    item {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = onSearchChange,
                            placeholder = { Text(s.searchPlaceholder, fontFamily = s.uiFont(InterFontFamily), fontSize = 13.sp) },
                            leadingIcon = {
                                Icon(Icons.Outlined.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { onSearchChange("") }) {
                                        Icon(Icons.Outlined.Close, contentDescription = s.clear, modifier = Modifier.size(18.dp))
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                focusedBorderColor = palette.accent,
                                unfocusedBorderColor = palette.hairline
                            ),
                            modifier = Modifier
                                .widthIn(max = 680.dp)
                                .fillMaxWidth()
                                .testTag("shelf_search_input")
                        )
                    }
                }

                if (allPeople.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier
                                .widthIn(max = 680.dp)
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            allPeople.take(15).forEach { person ->
                                val active = searchQuery.equals(person, ignoreCase = true)
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (active) palette.accentSoft else MaterialTheme.colorScheme.surface)
                                        .border(1.dp, if (active) palette.accent else palette.hairline, RoundedCornerShape(8.dp))
                                        .clickable { onSearchChange(if (active) "" else person) }
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Outlined.PersonOutline, contentDescription = null, tint = if (active) palette.accent else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(13.dp))
                                    Text(
                                        text = person,
                                        fontFamily = fontForText(person, s.uiFont(InterFontFamily)),
                                        fontSize = 11.sp,
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (active) palette.accent else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    AnimatedVisibility(visible = searchQuery.isNotBlank()) {
                        Column(
                            modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (filteredEntries.isEmpty() && filteredMedia.isEmpty() && filteredJourneyNodes.isEmpty()) {
                                Text(
                                    text = s.noMatchingEntries,
                                    fontFamily = s.uiFont(InterFontFamily),
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            } else {
                                filteredEntries.forEach { entry ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .border(1.dp, palette.hairline, RoundedCornerShape(12.dp))
                                            .clickable { onOpenMemory(entry.notebookId, entry.id) }
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(DateFormatters.shortDate(entry.createdAt), fontFamily = InterFontFamily, fontSize = 10.sp, color = palette.accent)
                                            Text(
                                                text = entry.title,
                                                fontFamily = fontForText(entry.title, LoraFontFamily),
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (entry.previewText.isNotBlank()) {
                                                Text(
                                                    text = entry.previewText,
                                                    fontFamily = fontForText(entry.previewText, InterFontFamily),
                                                    fontSize = 12.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            PeoplePillsRow(entry.people)
                                        }
                                    }
                                }

                                if (filteredJourneyNodes.isNotEmpty()) {
                                    Text(s.matchingStops, fontFamily = s.uiFont(InterFontFamily), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = palette.accent, modifier = Modifier.padding(top = 6.dp))
                                    filteredJourneyNodes.forEach { (jrn, node) ->
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .border(1.dp, palette.hairline, RoundedCornerShape(12.dp))
                                                .clickable { onOpenJourney(jrn.id) }
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                                    Icon(Icons.Outlined.AltRoute, contentDescription = null, tint = palette.accent, modifier = Modifier.size(13.dp))
                                                    Text(jrn.title, fontSize = 10.sp, color = palette.accent)
                                                }
                                                Text(node.title, fontFamily = fontForText(node.title, LoraFontFamily), fontSize = 15.sp, fontWeight = FontWeight.Medium)
                                                PeoplePillsRow(node.people)
                                            }
                                        }
                                    }
                                }

                                if (filteredMedia.isNotEmpty()) {
                                    Text(s.matchingPhotosVideos, fontFamily = s.uiFont(InterFontFamily), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = palette.accent, modifier = Modifier.padding(top = 6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        filteredMedia.forEach { item ->
                                            val isVid = item.type == MediaItemType.VIDEO
                                            Box(
                                                modifier = Modifier
                                                    .size(86.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(androidx.compose.ui.graphics.Color(0xFF101318))
                                                    .border(1.dp, palette.hairline, RoundedCornerShape(10.dp))
                                                    .clickable {
                                                        if (isVid) playingVideo = item.filePath to item.caption
                                                        else zoomedPhoto = item.filePath to item.caption
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                val p = if (isVid) item.thumbnailPath ?: "" else item.filePath
                                                if (p.isNotBlank()) LocalPhotoImage(p, item.caption, Modifier.fillMaxSize())
                                                if (isVid) Icon(Icons.Outlined.PlayCircleOutline, contentDescription = null, tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(26.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (notebooks.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .widthIn(max = 420.dp)
                                .fillMaxWidth()
                                .padding(top = 48.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            NewNotebookCreatorCard(
                                label = s.newNotebook,
                                onClick = { showCreateNotebookDialog = true },
                                modifier = Modifier.fillMaxWidth(0.56f).testTag("new_notebook_card")
                            )
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(s.quietShelfTitle, fontFamily = s.uiFont(LoraFontFamily), fontSize = 19.sp, fontWeight = FontWeight.Medium)
                                Text(s.quietShelfBody, fontFamily = s.uiFont(InterFontFamily), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                } else {
                    val slots: List<Notebook?> = notebooks + listOf(null)
                    val rows = slots.chunked(2)

                    items(rows) { pair ->
                        Row(
                            modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            pair.forEach { nb ->
                                if (nb != null) {
                                    HardcoverNotebookCard(
                                        notebook = nb,
                                        onClick = { onOpenNotebook(nb.id) },
                                        onLongClick = { editingNotebook = nb },
                                        modifier = Modifier.weight(1f).testTag("notebook_card_${nb.id}")
                                    )
                                } else {
                                    NewNotebookCreatorCard(
                                        label = s.newNotebook,
                                        onClick = { showCreateNotebookDialog = true },
                                        modifier = Modifier.weight(1f).testTag("new_notebook_card")
                                    )
                                }
                            }
                            if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        } else {
            // Journal Tree section
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (journeys.isEmpty()) {
                    item {
                        JournalTreeEmptyCard(
                            onCreateJourney = { showCreateJourneyDialog = true },
                            modifier = Modifier.widthIn(max = 460.dp)
                        )
                    }
                } else {
                    item {
                        Row(
                            modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Button(
                                onClick = { showCreateJourneyDialog = true },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = MaterialTheme.colorScheme.onPrimary),
                                modifier = Modifier.height(48.dp).testTag("new_journey_button")
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(s.newJourney, fontFamily = s.uiFont(InterFontFamily), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            }
                        }
                    }
                    items(journeys, key = { it.id }) { journey ->
                        JournalTreeCard(
                            journey = journey,
                            onOpen = { onOpenJourney(journey.id) },
                            onViewOnMap = { onViewJourneyOnMap(journey.id) },
                            onEdit = { editingJourney = journey },
                            onDelete = { deletingJourney = journey },
                            modifier = Modifier.widthIn(max = 680.dp)
                        )
                    }
                }
            }
        }
        }
    }

    if (showCreateNotebookDialog) {
        NewNotebookDialog(
            onDismiss = { showCreateNotebookDialog = false },
            onSave = { title, subtitle, hex, icon ->
                onSaveNotebook(title, subtitle, hex, icon, null)
                showCreateNotebookDialog = false
            }
        )
    }

    editingNotebook?.let { nb ->
        NewNotebookDialog(
            initialNotebook = nb,
            onDismiss = { editingNotebook = null },
            onDelete = {
                deletingNotebook = nb
                editingNotebook = null
            },
            onSave = { title, subtitle, hex, icon ->
                onSaveNotebook(title, subtitle, hex, icon, nb.id)
                editingNotebook = null
            }
        )
    }

    deletingNotebook?.let { nb ->
        AlertDialog(
            onDismissRequest = { deletingNotebook = null },
            title = { Text(s.deleteNotebookTitle, fontFamily = s.uiFont(LoraFontFamily)) },
            text = { Text("\"${nb.title}\"", fontFamily = s.uiFont(InterFontFamily)) },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteNotebook(nb.id)
                    deletingNotebook = null
                }) { Text(s.delete, color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deletingNotebook = null }) { Text(s.cancel) }
            }
        )
    }

    if (showCreateJourneyDialog || editingJourney != null) {
        val current = editingJourney
        CreateEditJourneyDialog(
            initialJourney = current,
            onDismiss = {
                showCreateJourneyDialog = false
                editingJourney = null
            },
            onSave = { title, subtitle, startLabel, destLabel, coverHex ->
                onSaveJourney(title, subtitle, startLabel, destLabel, coverHex, current?.id)
                showCreateJourneyDialog = false
                editingJourney = null
            },
            onCreateFromLfe201 = onCreateFromLfe201?.let { action ->
                {
                    showCreateJourneyDialog = false
                    editingJourney = null
                    action()
                }
            }
        )
    }

    deletingJourney?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingJourney = null },
            title = { Text(s.deleteJourneyTitle, fontFamily = s.uiFont(LoraFontFamily)) },
            text = { Text(s.deleteJourneyBody, fontFamily = s.uiFont(InterFontFamily)) },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteJourney(target.id)
                    deletingJourney = null
                }) { Text(s.delete, color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deletingJourney = null }) { Text(s.cancel) }
            }
        )
    }

    zoomedPhoto?.let { (path, cap) ->
        FullScreenPhotoViewer(photoPath = path, caption = cap, onDismiss = { zoomedPhoto = null })
    }

    playingVideo?.let { (path, cap) ->
        FullScreenVideoDialog(videoPath = path, caption = cap, onDismiss = { playingVideo = null })
    }
}

@Composable
private fun NewNotebookCreatorCard(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalJournalPalette.current
    val s = LocalAppStrings.current
    Box(
        modifier = modifier
            .height(210.dp)
            .clip(RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 12.dp, bottomEnd = 12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, palette.hairline, RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 12.dp, bottomEnd = 12.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Outlined.Add, contentDescription = label, tint = palette.accent, modifier = Modifier.size(28.dp))
            Text(
                text = label,
                fontFamily = s.uiFont(LoraFontFamily),
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
