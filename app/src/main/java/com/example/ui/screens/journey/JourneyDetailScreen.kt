package com.example.ui.screens.journey

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.VideoCall
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.data.model.AppThemeId
import com.example.data.model.AvailableMoods
import com.example.data.model.Journey
import com.example.data.model.JourneyNode
import com.example.data.model.JourneyNodeRole
import com.example.data.model.TripExpense
import com.example.data.model.moodById
import com.example.data.service.AudioPlayerManager
import com.example.data.service.AudioRecorderManager
import com.example.data.service.LiveWeather
import com.example.data.service.LocationHelper
import com.example.data.service.MapSearchService
import com.example.data.service.NominatimPlaceResult
import com.example.data.service.PdfBookExporter
import com.example.data.service.RouteResult
import com.example.ui.components.AudioVoiceNoteCard
import com.example.ui.components.BookCompilerDialog
import com.example.ui.components.DateFormatters
import com.example.ui.components.FullScreenPhotoViewer
import com.example.ui.components.FullScreenVideoDialog
import com.example.ui.components.LinkPreviewChips
import com.example.ui.components.LocalPhotoImage
import com.example.ui.components.PeoplePillsRow
import com.example.ui.components.PeopleTagsInput
import com.example.ui.components.SmartDailyPageData
import com.example.ui.components.SmartDailyPageDialog
import com.example.ui.components.TranslateBnEnButton
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalJournalPalette
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.fontForText
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.UUID

@Composable
fun JourneyDetailScreen(
    journey: Journey,
    audioRecorder: AudioRecorderManager,
    audioPlayer: AudioPlayerManager,
    onBack: () -> Unit,
    onEditJourney: (title: String, subtitle: String, startLabel: String, destLabel: String, coverHex: String) -> Unit,
    onDeleteJourney: () -> Unit,
    onSaveNode: (JourneyNode) -> Unit,
    onDeleteNode: (String) -> Unit,
    onReorderNodes: (List<String>) -> Unit,
    onViewRouteOnMap: () -> Unit,
    onFocusCoordOnMap: (Double, Double) -> Unit,
    onCopyMedia: suspend (Uri, Boolean) -> Result<String>,
    onShowMessage: (String) -> Unit,
    savedPeople: List<String> = emptyList(),
    onSaveExpense: (TripExpense) -> Unit = {},
    onDeleteExpense: (String) -> Unit = {},
    onExportPdf: () -> Unit = {},
    currentThemeId: AppThemeId = AppThemeId.ALABASTER,
    onCompileBook: (title: String, author: String, themeId: AppThemeId) -> Unit = { _, _, _ -> },
    liveWeather: LiveWeather? = null
) {
    val palette = LocalJournalPalette.current
    val s = LocalAppStrings.current
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Stops, 1 = Expenses
    var showEditJourneyDialog by remember { mutableStateOf(false) }
    var showDeleteJourneyConfirm by remember { mutableStateOf(false) }
    var showSmartPage by remember { mutableStateOf(false) }
    var showBookCompiler by remember { mutableStateOf(false) }
    var editingNode by remember { mutableStateOf<JourneyNode?>(null) }
    var isCreatingNode by remember { mutableStateOf(false) }
    var deletingNode by remember { mutableStateOf<JourneyNode?>(null) }
    var isCreatingExpense by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<TripExpense?>(null) }
    var deletingExpense by remember { mutableStateOf<TripExpense?>(null) }
    var zoomedPhoto by remember { mutableStateOf<Pair<String, String>?>(null) }
    var playingVideo by remember { mutableStateOf<Pair<String, String>?>(null) }

    val playingId by audioPlayer.playingId.collectAsState()
    val isPlaying by audioPlayer.isPlaying.collectAsState()
    val playProgress by audioPlayer.progress.collectAsState()
    val playSpeed by audioPlayer.playbackSpeed.collectAsState()

    val nodes = journey.nodes
    var journeyRoute by remember { mutableStateOf<RouteResult?>(null) }
    androidx.compose.runtime.LaunchedEffect(nodes) {
        val pts = nodes.mapNotNull { n ->
            if (n.latitude != null && n.longitude != null) n.latitude to n.longitude else null
        }
        journeyRoute = if (pts.size >= 2) MapSearchService.fetchRoute(pts) else null
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .statusBarsPadding()
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("journey_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = s.back)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = journey.title,
                        fontFamily = fontForText(journey.title, s.uiFont(LoraFontFamily)),
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val stopWord = if (nodes.size == 1) s.stopsSingular else s.stopsPlural
                    Text(
                        text = "${nodes.size} $stopWord • ${DateFormatters.shortDate(journey.startedAt)}",
                        fontFamily = s.uiFont(InterFontFamily),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { showSmartPage = true },
                    modifier = Modifier.testTag("journey_smart_page_button")
                ) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = s.smartPageView, tint = palette.accent, modifier = Modifier.size(20.dp))
                }
                IconButton(
                    onClick = { showBookCompiler = true },
                    modifier = Modifier.testTag("journey_compile_book_button")
                ) {
                    Icon(Icons.Outlined.AutoStories, contentDescription = s.build12DayBook, tint = palette.accent, modifier = Modifier.size(20.dp))
                }
                IconButton(
                    onClick = onExportPdf,
                    modifier = Modifier.testTag("export_journey_pdf_button")
                ) {
                    Icon(Icons.Outlined.PictureAsPdf, contentDescription = s.exportPdfBook, tint = palette.accent, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = { showEditJourneyDialog = true }) {
                    Icon(Icons.Outlined.Edit, contentDescription = s.editJourney, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = { showDeleteJourneyConfirm = true }) {
                    Icon(Icons.Outlined.Delete, contentDescription = s.deleteJourneyTitle, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                }
            }
            HorizontalDivider(thickness = 1.dp, color = palette.hairline)

            // Route header bar with "View Route on Map" button
            Surface(
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val startTxt = journey.startLabel.ifBlank { nodes.firstOrNull()?.placeName.orEmpty() }
                    val destTxt = journey.destinationLabel.ifBlank { nodes.lastOrNull()?.placeName.orEmpty() }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${startTxt.ifBlank { "—" }} → ${destTxt.ifBlank { "—" }}",
                            fontFamily = fontForText("$startTxt $destTxt", s.uiFont(InterFontFamily)),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val routeSummary = journeyRoute?.let { MapSearchService.formatRoadSummary(it, s.isBangla) }
                        if (routeSummary != null) {
                            Text(
                                text = "${s.roadRouteBadge}: $routeSummary",
                                fontFamily = s.uiFont(InterFontFamily),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else if (journey.subtitle.isNotBlank()) {
                            Text(
                                text = journey.subtitle,
                                fontFamily = fontForText(journey.subtitle, s.uiFont(InterFontFamily)),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Button(
                        onClick = onViewRouteOnMap,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = MaterialTheme.colorScheme.onPrimary),
                        modifier = Modifier.height(48.dp).testTag("view_route_on_map_button")
                    ) {
                        Icon(Icons.Outlined.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(s.viewRouteOnMap, fontFamily = s.uiFont(InterFontFamily), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            HorizontalDivider(thickness = 1.dp, color = palette.hairline)

            // Clean Stops | Expenses Switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.subtleSurface)
                    .border(1.dp, palette.hairline, RoundedCornerShape(10.dp))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val expTotal = journey.totalExpenseBdt
                val expLabel = if (expTotal > 0.0) "${s.expensesTab} • ৳${PdfBookExporter.formatBdt(expTotal)}" else s.expensesTab
                listOf(s.stopsTab to "journey_tab_stops", expLabel to "journey_tab_expenses").forEachIndexed { idx, (label, tag) ->
                    val active = selectedTab == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (active) MaterialTheme.colorScheme.surface else Color.Transparent)
                            .border(
                                width = if (active) 1.dp else 0.dp,
                                color = if (active) palette.hairline else Color.Transparent,
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable { selectedTab = idx }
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
                targetState = selectedTab,
                transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
                label = "journey_tab_anim",
                modifier = Modifier.weight(1f)
            ) { tab ->
            if (tab == 1) {
                JourneyExpensesSection(
                    journey = journey,
                    onAddClick = { isCreatingExpense = true },
                    onEditExpense = { editingExpense = it },
                    onDeleteExpense = { deletingExpense = it }
                )
            } else if (nodes.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(s.emptyJourneyNodesTitle, fontFamily = s.uiFont(LoraFontFamily), fontSize = 20.sp, fontWeight = FontWeight.Medium)
                        Text(s.emptyJourneyNodesBody, fontFamily = s.uiFont(InterFontFamily), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(6.dp))
                        Button(
                            onClick = { isCreatingNode = true },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = MaterialTheme.colorScheme.onPrimary),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(s.addStopNode, fontFamily = s.uiFont(InterFontFamily), fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    itemsIndexed(nodes, key = { _, n -> n.id }) { index, node ->
                        val isFirst = index == 0
                        val isLast = index == nodes.lastIndex
                        val mood = moodById(node.moodId)

                        Row(
                            modifier = Modifier
                                .widthIn(max = 680.dp)
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min)
                        ) {
                            // Vertical Tree Spine + Role Node Marker
                            Column(
                                modifier = Modifier.width(34.dp).fillMaxHeight(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(2.dp)
                                        .height(22.dp)
                                        .background(if (isFirst) Color.Transparent else palette.accent.copy(alpha = 0.55f))
                                )
                                when (node.role) {
                                    JourneyNodeRole.START -> {
                                        Box(
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clip(CircleShape)
                                                .background(palette.accent)
                                        )
                                    }
                                    JourneyNodeRole.DESTINATION -> {
                                        Box(
                                            modifier = Modifier
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .background(palette.positive),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Outlined.Flag, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                                        }
                                    }
                                    JourneyNodeRole.STOP -> {
                                        Box(
                                            modifier = Modifier
                                                .size(15.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.background)
                                                .border(2.5.dp, palette.accent, CircleShape)
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .width(2.dp)
                                        .weight(1f)
                                        .background(if (isLast) Color.Transparent else palette.accent.copy(alpha = 0.55f))
                                )
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            // Node Story Card
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = palette.paperSurface,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(bottom = 16.dp)
                                    .border(1.dp, palette.hairline, RoundedCornerShape(14.dp))
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    val roleLabel = when (node.role) {
                                        JourneyNodeRole.START -> s.roleStart
                                        JourneyNodeRole.STOP -> "${s.roleStop} ${index + 1}"
                                        JourneyNodeRole.DESTINATION -> s.roleDestination
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(
                                                text = roleLabel.uppercase(),
                                                fontFamily = s.uiFont(InterFontFamily),
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (node.role == JourneyNodeRole.DESTINATION) palette.positive else palette.accent,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(palette.accentSoft)
                                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                                            )
                                            Text(
                                                text = if (s.isBangla) mood.labelBn else mood.label,
                                                fontFamily = s.uiFont(InterFontFamily),
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = "${DateFormatters.shortDate(node.arrivedAt)} • ${DateFormatters.time(node.arrivedAt)}",
                                            fontFamily = s.uiFont(InterFontFamily),
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Text(
                                        text = node.title,
                                        fontFamily = fontForText(node.title, s.uiFont(LoraFontFamily)),
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )

                                    if (node.departedAt != null) {
                                        Text(
                                            text = "${s.departedLabel}: ${DateFormatters.time(node.departedAt)}",
                                            fontFamily = s.uiFont(InterFontFamily),
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    if (node.placeName.isNotBlank() || node.hasLocation) {
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(palette.subtleSurface)
                                                .clickable(enabled = node.hasLocation) {
                                                    if (node.latitude != null && node.longitude != null) {
                                                        onFocusCoordOnMap(node.latitude, node.longitude)
                                                    }
                                                }
                                                .padding(horizontal = 8.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = palette.accent, modifier = Modifier.size(14.dp))
                                            Text(
                                                text = buildString {
                                                    if (node.placeName.isNotBlank()) append(node.placeName)
                                                    if (node.latitude != null && node.longitude != null) {
                                                        if (isNotEmpty()) append(" • ")
                                                        append(LocationHelper.formatCoords(node.latitude, node.longitude))
                                                    }
                                                },
                                                fontFamily = fontForText(node.placeName, s.uiFont(InterFontFamily)),
                                                fontSize = 11.sp,
                                                color = palette.accent,
                                                maxLines = 2
                                            )
                                        }
                                    }

                                    if (node.notes.isNotBlank()) {
                                        Text(
                                            text = node.notes,
                                            fontFamily = fontForText(node.notes, s.uiFont(InterFontFamily)),
                                            fontSize = 14.sp,
                                            lineHeight = 21.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }

                                    if (node.photoPaths.isNotEmpty()) {
                                        Row(
                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            node.photoPaths.forEach { path ->
                                                Box(
                                                    modifier = Modifier
                                                        .size(92.dp)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .border(1.dp, palette.hairline, RoundedCornerShape(10.dp))
                                                        .clickable { zoomedPhoto = path to node.title }
                                                ) {
                                                    LocalPhotoImage(path, node.title, Modifier.fillMaxSize())
                                                }
                                            }
                                        }
                                    }

                                    if (node.videoPaths.isNotEmpty()) {
                                        Row(
                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            node.videoPaths.forEachIndexed { vIdx, path ->
                                                Box(
                                                    modifier = Modifier
                                                        .size(width = 132.dp, height = 84.dp)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(Color(0xFF101318))
                                                        .border(1.dp, palette.hairline, RoundedCornerShape(10.dp))
                                                        .clickable { playingVideo = path to "${node.title} #${vIdx + 1}" },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Play video", tint = Color.White, modifier = Modifier.size(30.dp))
                                                }
                                            }
                                        }
                                    }

                                    if (!node.audioPath.isNullOrBlank()) {
                                        AudioVoiceNoteCard(
                                            caption = s.voiceNoteLabel,
                                            durationMs = node.audioDurationMs,
                                            waveformCsv = node.audioWaveformData,
                                            isPlaying = playingId == node.id && isPlaying,
                                            progressFraction = if (playingId == node.id) playProgress else 0f,
                                            playbackSpeed = playSpeed,
                                            onTogglePlay = { audioPlayer.togglePlay(node.id, node.audioPath, scope) },
                                            onCycleSpeed = { audioPlayer.cycleSpeed() }
                                        )
                                    }

                                    PeoplePillsRow(node.people)

                                    HorizontalDivider(thickness = 1.dp, color = palette.hairline)

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (!isFirst) {
                                            IconButton(onClick = {
                                                val mutable = nodes.map { it.id }.toMutableList()
                                                val tmp = mutable[index - 1]
                                                mutable[index - 1] = mutable[index]
                                                mutable[index] = tmp
                                                onReorderNodes(mutable)
                                            }) {
                                                Icon(Icons.Outlined.ArrowUpward, contentDescription = s.moveUp, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                        if (!isLast) {
                                            IconButton(onClick = {
                                                val mutable = nodes.map { it.id }.toMutableList()
                                                val tmp = mutable[index + 1]
                                                mutable[index + 1] = mutable[index]
                                                mutable[index] = tmp
                                                onReorderNodes(mutable)
                                            }) {
                                                Icon(Icons.Outlined.ArrowDownward, contentDescription = s.moveDown, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                        IconButton(onClick = { editingNode = node }) {
                                            Icon(Icons.Outlined.Edit, contentDescription = s.editStopNode, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { deletingNode = node }) {
                                            Icon(Icons.Outlined.Delete, contentDescription = s.deleteNodeTitle, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            }
        }

        FloatingActionButton(
            onClick = { if (selectedTab == 1) isCreatingExpense = true else isCreatingNode = true },
            containerColor = palette.accent,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 20.dp, bottom = 20.dp)
                .testTag(if (selectedTab == 1) "add_expense_fab" else "add_journey_node_fab")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = if (selectedTab == 1) s.addExpense else s.addStopNode)
        }
    }

    if (showSmartPage) {
        SmartDailyPageDialog(
            data = remember(journey, s.isBangla, liveWeather) {
                SmartDailyPageData.fromJourney(journey, s.isBangla, liveWeather?.formatStamp(s.isBangla).orEmpty())
            },
            onDismiss = { showSmartPage = false }
        )
    }

    if (showBookCompiler) {
        BookCompilerDialog(
            defaultTitle = journey.title,
            defaultThemeId = currentThemeId,
            chapterCount = nodes.size.coerceAtLeast(1),
            photoCount = nodes.sumOf { it.photoPaths.size },
            videoCount = nodes.sumOf { it.videoPaths.size },
            totalExpenseBdt = journey.totalExpenseBdt,
            onDismiss = { showBookCompiler = false },
            onCompile = { title, author, themeId ->
                showBookCompiler = false
                onCompileBook(title, author, themeId)
            }
        )
    }

    if (showEditJourneyDialog) {
        CreateEditJourneyDialog(
            initialJourney = journey,
            onDismiss = { showEditJourneyDialog = false },
            onSave = { title, subtitle, startLabel, destLabel, coverHex ->
                onEditJourney(title, subtitle, startLabel, destLabel, coverHex)
                showEditJourneyDialog = false
            }
        )
    }

    if (showDeleteJourneyConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteJourneyConfirm = false },
            title = { Text(s.deleteJourneyTitle, fontFamily = s.uiFont(LoraFontFamily)) },
            text = { Text(s.deleteJourneyBody, fontFamily = s.uiFont(InterFontFamily)) },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteJourneyConfirm = false
                    onDeleteJourney()
                }) { Text(s.delete, color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteJourneyConfirm = false }) { Text(s.cancel) }
            }
        )
    }

    deletingNode?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingNode = null },
            title = { Text(s.deleteNodeTitle, fontFamily = s.uiFont(LoraFontFamily)) },
            text = { Text(s.deleteNodeBody, fontFamily = s.uiFont(InterFontFamily)) },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteNode(target.id)
                    deletingNode = null
                }) { Text(s.delete, color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deletingNode = null }) { Text(s.cancel) }
            }
        )
    }

    if (isCreatingNode || editingNode != null) {
        val suggestedRole = when {
            editingNode != null -> editingNode!!.role
            nodes.isEmpty() -> JourneyNodeRole.START
            else -> JourneyNodeRole.STOP
        }
        JourneyNodeEditorDialog(
            journeyId = journey.id,
            existingNode = editingNode,
            defaultRole = suggestedRole,
            defaultSortOrder = editingNode?.sortOrder ?: nodes.size,
            audioRecorder = audioRecorder,
            savedPeople = savedPeople,
            onCopyMedia = onCopyMedia,
            onShowMessage = onShowMessage,
            onDismiss = {
                isCreatingNode = false
                editingNode = null
            },
            onSave = { node ->
                onSaveNode(node)
                isCreatingNode = false
                editingNode = null
            }
        )
    }

    if (isCreatingExpense || editingExpense != null) {
        val payerSuggestions = remember(savedPeople, journey.expenses, journey.nodes) {
            (savedPeople + journey.expenses.map { it.payerName } + journey.nodes.flatMap { it.people })
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinctBy { it.lowercase() }
        }
        TripExpenseEditorDialog(
            journeyId = journey.id,
            nodes = nodes,
            payerSuggestions = payerSuggestions,
            existing = editingExpense,
            onDismiss = {
                isCreatingExpense = false
                editingExpense = null
            },
            onSave = { exp ->
                onSaveExpense(exp)
                isCreatingExpense = false
                editingExpense = null
            }
        )
    }

    deletingExpense?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingExpense = null },
            title = { Text(s.deleteExpenseTitle, fontFamily = s.uiFont(LoraFontFamily)) },
            text = { Text(s.deleteExpenseBody, fontFamily = s.uiFont(InterFontFamily)) },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteExpense(target.id)
                    deletingExpense = null
                }) { Text(s.delete, color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deletingExpense = null }) { Text(s.cancel) }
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
fun JourneyNodeEditorDialog(
    journeyId: String,
    existingNode: JourneyNode?,
    defaultRole: JourneyNodeRole = JourneyNodeRole.STOP,
    defaultSortOrder: Int = 0,
    initialPlaceName: String = "",
    initialLat: Double? = null,
    initialLon: Double? = null,
    audioRecorder: AudioRecorderManager,
    savedPeople: List<String> = emptyList(),
    onCopyMedia: suspend (Uri, Boolean) -> Result<String>,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: (JourneyNode) -> Unit
) {
    val context = LocalContext.current
    val palette = LocalJournalPalette.current
    val s = LocalAppStrings.current
    val scope = rememberCoroutineScope()

    var role by remember { mutableStateOf(existingNode?.role ?: defaultRole) }
    var title by remember { mutableStateOf(existingNode?.title ?: "") }
    var placeName by remember { mutableStateOf(existingNode?.placeName ?: initialPlaceName) }
    var lat by remember { mutableStateOf(existingNode?.latitude ?: initialLat) }
    var lon by remember { mutableStateOf(existingNode?.longitude ?: initialLon) }
    var arrivedAt by remember { mutableStateOf(existingNode?.arrivedAt ?: System.currentTimeMillis()) }
    var departedAt by remember { mutableStateOf(existingNode?.departedAt) }
    var notes by remember { mutableStateOf(existingNode?.notes ?: "") }
    var moodId by remember { mutableStateOf(existingNode?.moodId ?: "calm") }
    val photoPaths = remember { mutableStateListOf<String>().apply { addAll(existingNode?.photoPaths.orEmpty()) } }
    val videoPaths = remember { mutableStateListOf<String>().apply { addAll(existingNode?.videoPaths.orEmpty()) } }
    val people = remember { mutableStateListOf<String>().apply { addAll(existingNode?.people.orEmpty()) } }
    var audioPath by remember { mutableStateOf(existingNode?.audioPath) }
    var audioDurationMs by remember { mutableStateOf(existingNode?.audioDurationMs ?: 0L) }
    var audioWaveform by remember { mutableStateOf(existingNode?.audioWaveformData ?: "") }
    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<NominatimPlaceResult>>(emptyList()) }

    val isRecording by audioRecorder.isRecording.collectAsState()

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 12)
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                uris.forEach { uri ->
                    onCopyMedia(uri, false).onSuccess { photoPaths.add(it) }
                }
            }
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5)
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                uris.forEach { uri ->
                    onCopyMedia(uri, true).onSuccess { videoPaths.add(it) }
                }
            }
        }
    }

    val locPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val ok = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (ok) {
            scope.launch {
                LocationHelper.getLastKnownLocation(context)
                    .onSuccess {
                        lat = it.latitude
                        lon = it.longitude
                        placeName = it.placeName
                    }
                    .onFailure { onShowMessage(s.waitingForGps) }
            }
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) audioRecorder.startRecording(scope)
    }

    fun pickDateTime(currentMs: Long, onPicked: (Long) -> Unit) {
        val cal = Calendar.getInstance().apply { timeInMillis = currentMs }
        DatePickerDialog(context, { _, y, m, d ->
            TimePickerDialog(context, { _, hr, min ->
                val out = Calendar.getInstance().apply {
                    set(y, m, d, hr, min, 0)
                }
                onPicked(out.timeInMillis)
            }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), false).show()
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 28.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .border(1.dp, palette.hairline, RoundedCornerShape(16.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (existingNode == null) s.addStopNode else s.editStopNode,
                        fontFamily = s.uiFont(LoraFontFamily),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = s.close)
                    }
                }

                // Role selector
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    JourneyNodeRole.entries.forEach { r ->
                        val active = role == r
                        val label = when (r) {
                            JourneyNodeRole.START -> s.roleStart
                            JourneyNodeRole.STOP -> s.roleStop
                            JourneyNodeRole.DESTINATION -> s.roleDestination
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) palette.accentSoft else palette.subtleSurface)
                                .border(1.dp, if (active) palette.accent else palette.hairline, RoundedCornerShape(10.dp))
                                .clickable { role = r },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                fontFamily = s.uiFont(InterFontFamily),
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (active) palette.accent else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(s.pinTitleLabel, fontFamily = s.uiFont(InterFontFamily)) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = palette.accent, unfocusedBorderColor = palette.hairline),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = placeName,
                    onValueChange = { placeName = it },
                    label = { Text(s.placeNameLabel, fontFamily = s.uiFont(InterFontFamily)) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = palette.accent, unfocusedBorderColor = palette.hairline),
                    modifier = Modifier.fillMaxWidth()
                )

                // Quick GPS + Nominatim place search
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                scope.launch {
                                    LocationHelper.getLastKnownLocation(context)
                                        .onSuccess {
                                            lat = it.latitude
                                            lon = it.longitude
                                            placeName = it.placeName
                                        }
                                        .onFailure { onShowMessage(s.waitingForGps) }
                                }
                            } else {
                                locPermLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Outlined.MyLocation, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(s.useCurrentGps, fontFamily = s.uiFont(InterFontFamily), fontSize = 12.sp, color = palette.accent)
                    }
                    if (lat != null && lon != null) {
                        Text(
                            text = LocationHelper.formatCoords(lat!!, lon!!),
                            fontFamily = InterFontFamily,
                            fontSize = 11.sp,
                            color = palette.positive,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                    }
                }

                // Inline Nominatim search
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(s.searchPlaceHint, fontFamily = s.uiFont(InterFontFamily), fontSize = 12.sp) },
                    trailingIcon = {
                        IconButton(onClick = {
                            scope.launch {
                                MapSearchService.searchPlaces(searchQuery).onSuccess { searchResults = it }
                            }
                        }) {
                            Icon(Icons.Outlined.Search, contentDescription = s.searchPlaceHint, tint = palette.accent)
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = palette.accent, unfocusedBorderColor = palette.hairline),
                    modifier = Modifier.fillMaxWidth()
                )
                if (searchResults.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.subtleSurface)
                            .border(1.dp, palette.hairline, RoundedCornerShape(10.dp))
                    ) {
                        searchResults.take(4).forEach { res ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        placeName = res.shortName
                                        lat = res.latitude
                                        lon = res.longitude
                                        searchResults = emptyList()
                                        searchQuery = ""
                                    }
                                    .padding(horizontal = 12.dp, vertical = 9.dp)
                            ) {
                                Text(res.shortName, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                Text(res.displayName, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = palette.hairline)
                        }
                    }
                }

                // Arrival / Departure Timestamps
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { pickDateTime(arrivedAt) { arrivedAt = it } },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(15.dp), tint = palette.accent)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("${s.arrivedLabel}: ${DateFormatters.time(arrivedAt)}", fontFamily = s.uiFont(InterFontFamily), fontSize = 11.sp, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { pickDateTime(departedAt ?: arrivedAt) { departedAt = it } },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text(
                            text = if (departedAt == null) "${s.departedLabel} (${s.optional})" else "${s.departedLabel}: ${DateFormatters.time(departedAt!!)}",
                            fontFamily = s.uiFont(InterFontFamily),
                            fontSize = 11.sp,
                            maxLines = 1
                        )
                    }
                }

                // Mood chips
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AvailableMoods.forEach { mood ->
                        val active = moodId == mood.id
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) palette.accentSoft else palette.subtleSurface)
                                .border(1.dp, if (active) palette.accent else palette.hairline, RoundedCornerShape(8.dp))
                                .clickable { moodId = mood.id }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = if (s.isBangla) mood.labelBn else mood.label,
                                fontFamily = s.uiFont(InterFontFamily),
                                fontSize = 11.sp,
                                color = if (active) palette.accent else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(s.notesLabel, fontFamily = s.uiFont(InterFontFamily), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TranslateBnEnButton(
                        textProvider = { notes },
                        onTranslated = { translated, _, toLang ->
                            notes = translated
                            onShowMessage("${s.translateReplacedMsg} ${if (toLang == "bn") s.langBanglaLabel else s.langEnglishLabel}")
                        },
                        onError = onShowMessage
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(s.notesLabel, fontFamily = s.uiFont(InterFontFamily)) },
                    minLines = 3,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = palette.accent, unfocusedBorderColor = palette.hairline),
                    modifier = Modifier.fillMaxWidth()
                )
                LinkPreviewChips(text = notes)

                PeopleTagsInput(
                    people = people.toList(),
                    suggestions = savedPeople,
                    onAddPerson = { name -> if (people.none { it.equals(name, ignoreCase = true) }) people.add(name) },
                    onRemovePerson = { name -> people.remove(name) }
                )

                // Real Photos, Videos & Voice Note pickers
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp), tint = palette.accent)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("${s.photosLabel} (${photoPaths.size})", fontFamily = s.uiFont(InterFontFamily), fontSize = 11.sp, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Outlined.VideoCall, contentDescription = null, modifier = Modifier.size(16.dp), tint = palette.accent)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("${s.videosLabel} (${videoPaths.size})", fontFamily = s.uiFont(InterFontFamily), fontSize = 11.sp, maxLines = 1)
                    }
                }

                OutlinedButton(
                    onClick = {
                        if (isRecording) {
                            val res = audioRecorder.stopAndSave()
                            if (res != null) {
                                audioPath = res.filePath
                                audioDurationMs = res.durationMs
                                audioWaveform = res.waveformCsv
                            }
                        } else {
                            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                            if (granted) audioRecorder.startRecording(scope)
                            else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(
                        imageVector = if (isRecording) Icons.Outlined.Stop else Icons.Outlined.Mic,
                        contentDescription = null,
                        tint = if (isRecording) MaterialTheme.colorScheme.error else palette.accent,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = when {
                            isRecording -> s.stopRecording
                            !audioPath.isNullOrBlank() -> "${s.voiceNoteLabel} ✓"
                            else -> s.recordVoice
                        },
                        fontFamily = s.uiFont(InterFontFamily),
                        color = if (isRecording) MaterialTheme.colorScheme.error else palette.accent
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = onDismiss, modifier = Modifier.weight(1f).height(48.dp)) {
                        Text(s.cancel, fontFamily = s.uiFont(InterFontFamily))
                    }
                    Button(
                        onClick = {
                            onSave(
                                JourneyNode(
                                    id = existingNode?.id ?: "node_${UUID.randomUUID().toString().take(8)}",
                                    journeyId = journeyId,
                                    role = role,
                                    title = title.trim().ifBlank { placeName.ifBlank { s.roleStop } },
                                    placeName = placeName.trim(),
                                    latitude = lat,
                                    longitude = lon,
                                    arrivedAt = arrivedAt,
                                    departedAt = departedAt,
                                    notes = notes.trim(),
                                    moodId = moodId,
                                    photoPaths = photoPaths.toList(),
                                    videoPaths = videoPaths.toList(),
                                    audioPath = audioPath,
                                    audioDurationMs = audioDurationMs,
                                    audioWaveformData = audioWaveform,
                                    sortOrder = existingNode?.sortOrder ?: defaultSortOrder,
                                    people = people.toList()
                                )
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = MaterialTheme.colorScheme.onPrimary),
                        modifier = Modifier.weight(1.4f).height(48.dp)
                    ) {
                        Text(s.save, fontFamily = s.uiFont(InterFontFamily), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
