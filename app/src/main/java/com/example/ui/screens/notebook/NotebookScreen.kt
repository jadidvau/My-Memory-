package com.example.ui.screens.notebook

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.example.data.model.BlockType
import com.example.data.model.MemoryEntry
import com.example.data.model.Notebook
import com.example.data.model.NotebookIconType
import com.example.data.model.moodById
import com.example.data.service.AudioPlayerManager
import com.example.ui.components.AudioVoiceNoteCard
import com.example.ui.components.DateFormatters
import com.example.ui.components.FullScreenPhotoViewer
import com.example.ui.components.NewNotebookDialog
import com.example.ui.components.PolaroidPhotoCard
import com.example.ui.components.VideoPlayerCard
import com.example.ui.components.paperTexture
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalJournalPalette
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.findCoverPalette
import com.example.ui.theme.fontForText
import kotlin.math.absoluteValue

@Composable
fun NotebookScreen(
    notebook: Notebook,
    entries: List<MemoryEntry>,
    highlightEntryId: String?,
    audioPlayer: AudioPlayerManager,
    onBack: () -> Unit,
    onEditNotebook: (title: String, subtitle: String, hex: String, icon: String) -> Unit,
    onDeleteNotebook: () -> Unit,
    onWriteNewEntry: () -> Unit,
    onEditEntry: (String) -> Unit,
    onToggleFavorite: (MemoryEntry) -> Unit,
    onDeleteEntry: (String) -> Unit,
    onOpenOnMap: (entryId: String) -> Unit
) {
    val journalPalette = LocalJournalPalette.current
    val coverPalette = findCoverPalette(notebook.coverHex)
    val iconType = NotebookIconType.fromName(notebook.iconName)
    val scope = rememberCoroutineScope()

    var isPageFlipMode by remember { mutableStateOf(false) }
    var showEditNotebookDialog by remember { mutableStateOf(false) }
    var showDeleteNotebookConfirm by remember { mutableStateOf(false) }
    var entryPendingDelete by remember { mutableStateOf<MemoryEntry?>(null) }
    var zoomedPhoto by remember { mutableStateOf<Pair<String, String>?>(null) }

    val playingId by audioPlayer.playingId.collectAsState()
    val isPlaying by audioPlayer.isPlaying.collectAsState()
    val playProgress by audioPlayer.progress.collectAsState()
    val playSpeed by audioPlayer.playbackSpeed.collectAsState()

    val initialIndex = remember(highlightEntryId, entries) {
        if (highlightEntryId != null) {
            entries.indexOfFirst { it.id == highlightEntryId }.coerceAtLeast(0)
        } else 0
    }

    LaunchedEffect(highlightEntryId) {
        if (highlightEntryId != null && entries.size > 1) {
            isPageFlipMode = true
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Hardcover colored top banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(coverPalette.spineColor, coverPalette.coverColor)
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 10.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("notebook_back_button")) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back to shelf",
                                tint = coverPalette.foilColor
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(coverPalette.foilColor.copy(alpha = 0.16f))
                                .border(1.dp, coverPalette.foilColor.copy(alpha = 0.45f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = iconType.icon,
                                contentDescription = null,
                                tint = coverPalette.foilColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = notebook.title,
                                fontFamily = fontForText(notebook.title, LoraFontFamily),
                                fontSize = 20.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFFBF3E3),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = notebook.subtitle.ifBlank { "${entries.size} journal pages" },
                                fontFamily = fontForText(notebook.subtitle, InterFontFamily),
                                fontSize = 11.sp,
                                color = coverPalette.foilColor.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        IconButton(onClick = { isPageFlipMode = !isPageFlipMode }) {
                            Icon(
                                imageVector = if (isPageFlipMode) Icons.Rounded.ViewAgenda else Icons.Rounded.ViewCarousel,
                                contentDescription = if (isPageFlipMode) "Switch to timeline scroll" else "Switch to page flip mode",
                                tint = coverPalette.foilColor
                            )
                        }
                        IconButton(onClick = { showEditNotebookDialog = true }) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Edit notebook cover",
                                tint = coverPalette.foilColor
                            )
                        }
                    }
                }
            }

            // Gold foil thin divider line
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, coverPalette.foilColor, Color.Transparent)
                        )
                    )
            )

            if (entries.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .paperTexture("DOTTED", journalPalette.paperDot, journalPalette.ruledLine)
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .background(journalPalette.goldWash),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoStories,
                                contentDescription = null,
                                tint = journalPalette.goldAccent,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                        Text(
                            text = "Blank First Page",
                            fontFamily = LoraFontFamily,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Start writing your story in Bangla, English, or Banglish—attach photos, videos, voice notes, or a map pin.",
                            fontFamily = InterFontFamily,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 20.sp
                        )
                        TextButton(onClick = { showDeleteNotebookConfirm = true }) {
                            Text(
                                text = "Delete empty notebook",
                                color = MaterialTheme.colorScheme.error,
                                fontFamily = InterFontFamily,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            } else {
                AnimatedContent(
                    targetState = isPageFlipMode,
                    transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
                    label = "journal_view_mode",
                    modifier = Modifier.weight(1f)
                ) { flipMode ->
                    if (flipMode) {
                        val pagerState = rememberPagerState(initialPage = initialIndex, pageCount = { entries.size })
                        Column(modifier = Modifier.fillMaxSize()) {
                            HorizontalPager(
                                state = pagerState,
                                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                                pageSpacing = 12.dp,
                                modifier = Modifier.weight(1f)
                            ) { pageIndex ->
                                val entry = entries[pageIndex]
                                val pageOffset = ((pagerState.currentPage - pageIndex) + pagerState.currentPageOffsetFraction).absoluteValue
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer {
                                            val s = lerp(0.92f, 1f, 1f - pageOffset.coerceIn(0f, 1f))
                                            scaleX = s
                                            scaleY = s
                                            alpha = lerp(0.65f, 1f, 1f - pageOffset.coerceIn(0f, 1f))
                                            rotationY = ((pagerState.currentPage - pageIndex) + pagerState.currentPageOffsetFraction) * -6f
                                            cameraDistance = 14f * density
                                        }
                                        .verticalScroll(rememberScrollState())
                                        .padding(bottom = 90.dp)
                                ) {
                                    JournalPageCard(
                                        entry = entry,
                                        pageNumber = entries.size - pageIndex,
                                        playingId = playingId,
                                        isPlaying = isPlaying,
                                        playProgress = playProgress,
                                        playSpeed = playSpeed,
                                        onToggleAudio = { id, path -> audioPlayer.togglePlay(id, path, scope) },
                                        onCycleSpeed = { audioPlayer.cycleSpeed() },
                                        onToggleFavorite = { onToggleFavorite(entry) },
                                        onEdit = { onEditEntry(entry.id) },
                                        onDelete = { entryPendingDelete = entry },
                                        onPhotoZoom = { ref, cap -> zoomedPhoto = ref to cap },
                                        onLocationTap = { onOpenOnMap(entry.id) }
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 96.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Page ${pagerState.currentPage + 1} of ${entries.size}  •  Swipe to turn",
                                    fontFamily = LoraFontFamily,
                                    fontStyle = FontStyle.Italic,
                                    fontSize = 12.sp,
                                    color = journalPalette.goldAccent
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 112.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            itemsIndexed(entries, key = { _, e -> e.id }) { idx, entry ->
                                JournalPageCard(
                                    entry = entry,
                                    pageNumber = entries.size - idx,
                                    playingId = playingId,
                                    isPlaying = isPlaying,
                                    playProgress = playProgress,
                                    playSpeed = playSpeed,
                                    onToggleAudio = { id, path -> audioPlayer.togglePlay(id, path, scope) },
                                    onCycleSpeed = { audioPlayer.cycleSpeed() },
                                    onToggleFavorite = { onToggleFavorite(entry) },
                                    onEdit = { onEditEntry(entry.id) },
                                    onDelete = { entryPendingDelete = entry },
                                    onPhotoZoom = { ref, cap -> zoomedPhoto = ref to cap },
                                    onLocationTap = { onOpenOnMap(entry.id) },
                                    modifier = Modifier.widthIn(max = 680.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = onWriteNewEntry,
            icon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
            text = { Text("Write Page", fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold) },
            containerColor = journalPalette.goldAccent,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 20.dp, bottom = 20.dp)
                .testTag("write_page_fab")
        )
    }

    if (showEditNotebookDialog) {
        NewNotebookDialog(
            initialNotebook = notebook,
            onDismiss = { showEditNotebookDialog = false },
            onSave = { title, subtitle, hex, icon ->
                onEditNotebook(title, subtitle, hex, icon)
                showEditNotebookDialog = false
            }
        )
    }

    if (showDeleteNotebookConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteNotebookConfirm = false },
            title = { Text("Delete Notebook?", fontFamily = LoraFontFamily) },
            text = { Text("This will remove \"${notebook.title}\" from your shelf.", fontFamily = InterFontFamily) },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteNotebookConfirm = false
                    onDeleteNotebook()
                }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteNotebookConfirm = false }) { Text("Cancel") }
            }
        )
    }

    entryPendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { entryPendingDelete = null },
            title = { Text("Tear Out Page?", fontFamily = LoraFontFamily) },
            text = { Text("Remove \"${target.title}\" permanently from this notebook?", fontFamily = InterFontFamily) },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteEntry(target.id)
                    entryPendingDelete = null
                }) {
                    Text("Remove", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { entryPendingDelete = null }) { Text("Keep") }
            }
        )
    }

    zoomedPhoto?.let { (ref, cap) ->
        FullScreenPhotoViewer(photoRef = ref, caption = cap, onDismiss = { zoomedPhoto = null })
    }
}

@Composable
private fun JournalPageCard(
    entry: MemoryEntry,
    pageNumber: Int,
    playingId: String?,
    isPlaying: Boolean,
    playProgress: Float,
    playSpeed: Float,
    onToggleAudio: (blockId: String, filePath: String) -> Unit,
    onCycleSpeed: () -> Unit,
    onToggleFavorite: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onPhotoZoom: (ref: String, caption: String) -> Unit,
    onLocationTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val journalPalette = LocalJournalPalette.current
    val mood = moodById(entry.moodId)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (journalPalette.isDark) 10.dp else 5.dp,
                shape = RoundedCornerShape(18.dp),
                ambientColor = journalPalette.spineShadow
            )
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, journalPalette.goldAccent.copy(alpha = 0.2f), RoundedCornerShape(18.dp)),
        color = journalPalette.paperSurface
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .paperTexture(entry.paperStyle, journalPalette.paperDot, journalPalette.ruledLine)
                .padding(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Top Row: Vintage Date Stamp + Mood + Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Date Stamp Badge
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(journalPalette.goldWash)
                            .border(1.dp, journalPalette.goldAccent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = DateFormatters.monthShort(entry.createdAt),
                            fontFamily = InterFontFamily,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            color = journalPalette.goldAccent
                        )
                        Text(
                            text = DateFormatters.dayTwoDigit(entry.createdAt),
                            fontFamily = LoraFontFamily,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = DateFormatters.yearFourDigit(entry.createdAt),
                            fontFamily = InterFontFamily,
                            fontSize = 9.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "PAGE $pageNumber  •  ${DateFormatters.time(entry.createdAt)}",
                            fontFamily = InterFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.8.sp,
                            color = journalPalette.goldAccent
                        )
                        Text(
                            text = entry.title,
                            fontFamily = fontForText(entry.title, LoraFontFamily),
                            fontSize = 20.sp,
                            lineHeight = 26.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "${mood.emoji} ${mood.label}",
                                fontFamily = InterFontFamily,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "• ${entry.weatherLabel}",
                                fontFamily = InterFontFamily,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    IconButton(onClick = onToggleFavorite) {
                        Icon(
                            imageVector = if (entry.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = if (entry.isFavorite) "Remove favorite" else "Mark favorite",
                            tint = if (entry.isFavorite) journalPalette.goldAccent else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Multimodal Content Blocks
                entry.blocks.forEachIndexed { bIdx, block ->
                    when (block.type) {
                        BlockType.TEXT -> {
                            if (block.content.isNotBlank()) {
                                Text(
                                    text = block.content,
                                    fontFamily = fontForText(block.content, InterFontFamily),
                                    fontSize = 15.sp,
                                    lineHeight = 24.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.94f)
                                )
                            }
                        }

                        BlockType.PHOTO -> {
                            PolaroidPhotoCard(
                                photoRef = block.content,
                                caption = block.caption,
                                isPolaroid = block.isPolaroid,
                                tiltDegrees = if (block.isPolaroid) (if (bIdx % 2 == 0) -0.9f else 0.9f) else 0f,
                                onClick = { onPhotoZoom(block.content, block.caption) },
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }

                        BlockType.VIDEO -> {
                            VideoPlayerCard(
                                videoPath = block.content,
                                caption = block.caption
                            )
                        }

                        BlockType.AUDIO -> {
                            AudioVoiceNoteCard(
                                caption = block.caption,
                                durationMs = block.durationMs,
                                waveformCsv = block.waveformData,
                                isPlaying = playingId == block.id && isPlaying,
                                progressFraction = if (playingId == block.id) playProgress else 0f,
                                playbackSpeed = playSpeed,
                                onTogglePlay = { onToggleAudio(block.id, block.content) },
                                onCycleSpeed = onCycleSpeed
                            )
                        }
                    }
                }

                // Location Pin Link
                if (!entry.locationName.isNullOrBlank()) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(journalPalette.goldWash.copy(alpha = 0.65f))
                            .clickable(onClick = onLocationTap)
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = "View on tour map",
                            tint = journalPalette.goldAccent,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = entry.locationName,
                            fontFamily = fontForText(entry.locationName, InterFontFamily),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = journalPalette.goldAccent
                        )
                    }
                }

                // Tag Pills & Footer Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        entry.tags.forEach { tag ->
                            Text(
                                text = tag,
                                fontFamily = InterFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = journalPalette.goldAccent,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(journalPalette.goldWash)
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    IconButton(onClick = onEdit) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit page",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete page",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}
