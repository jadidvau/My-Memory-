package com.example.ui.screens.notebook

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.BlockType
import com.example.data.model.MemoryEntry
import com.example.data.model.Notebook
import com.example.data.model.moodById
import com.example.data.service.AudioPlayerManager
import com.example.ui.components.AudioVoiceNoteCard
import com.example.ui.components.DateFormatters
import com.example.ui.components.FramedPhotoCard
import com.example.ui.components.FullScreenPhotoViewer
import com.example.ui.components.LinkPreviewChips
import com.example.ui.components.NewNotebookDialog
import com.example.ui.components.PeoplePillsRow
import com.example.ui.components.SmartDailyPageData
import com.example.ui.components.SmartDailyPageDialog
import com.example.ui.components.VideoPlayerCard
import com.example.ui.components.paperTexture
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalJournalPalette
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.fontForText

@Composable
fun NotebookScreen(
    notebook: Notebook,
    entries: List<MemoryEntry>,
    audioPlayer: AudioPlayerManager,
    onBack: () -> Unit,
    onEditNotebook: (title: String, subtitle: String, hex: String, icon: String) -> Unit,
    onDeleteNotebook: () -> Unit,
    onWriteNewEntry: () -> Unit,
    onEditEntry: (String) -> Unit,
    onToggleFavorite: (MemoryEntry) -> Unit,
    onDeleteEntry: (String) -> Unit,
    onOpenOnMap: (lat: Double, lon: Double) -> Unit,
    onExportPdf: () -> Unit = {}
) {
    val palette = LocalJournalPalette.current
    val s = LocalAppStrings.current
    val scope = rememberCoroutineScope()

    var showEditNotebookDialog by remember { mutableStateOf(false) }
    var showDeleteNotebookConfirm by remember { mutableStateOf(false) }
    var entryPendingDelete by remember { mutableStateOf<MemoryEntry?>(null) }
    var smartPageEntry by remember { mutableStateOf<MemoryEntry?>(null) }
    var zoomedPhoto by remember { mutableStateOf<Pair<String, String>?>(null) }

    val playingId by audioPlayer.playingId.collectAsState()
    val isPlaying by audioPlayer.isPlaying.collectAsState()
    val playProgress by audioPlayer.progress.collectAsState()
    val playSpeed by audioPlayer.playbackSpeed.collectAsState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .statusBarsPadding()
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("notebook_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = notebook.title,
                        fontFamily = fontForText(notebook.title, LoraFontFamily),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (notebook.subtitle.isNotBlank()) {
                        Text(
                            text = notebook.subtitle,
                            fontFamily = fontForText(notebook.subtitle, InterFontFamily),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onExportPdf,
                    modifier = Modifier.testTag("export_notebook_pdf_button")
                ) {
                    Icon(Icons.Outlined.PictureAsPdf, contentDescription = s.exportPdfBook, tint = palette.accent, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = { showEditNotebookDialog = true }) {
                    Icon(Icons.Outlined.Edit, contentDescription = "Edit notebook", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = { showDeleteNotebookConfirm = true }) {
                    Icon(Icons.Outlined.Delete, contentDescription = "Delete notebook", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                }
            }
            HorizontalDivider(thickness = 1.dp, color = palette.hairline)

            if (entries.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(s.noEntriesYet, fontFamily = s.uiFont(LoraFontFamily), fontSize = 20.sp, fontWeight = FontWeight.Medium)
                        Text(
                            "${s.writeFirstEntryPrefix} ${notebook.title}",
                            fontFamily = s.uiFont(InterFontFamily),
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    itemsIndexed(entries, key = { _, e -> e.id }) { _, entry ->
                        val mood = moodById(entry.moodId)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = palette.paperSurface,
                            modifier = Modifier
                                .widthIn(max = 680.dp)
                                .fillMaxWidth()
                                .border(1.dp, palette.hairline, RoundedCornerShape(14.dp))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .paperTexture(entry.paperStyle, palette.paperDot, palette.ruledLine)
                                    .padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            text = buildString {
                                                append(DateFormatters.fullDate(entry.createdAt))
                                                append(" • ")
                                                append(mood.label)
                                                if (entry.weatherLabel.isNotBlank()) {
                                                    append(" • ")
                                                    append(entry.weatherLabel)
                                                }
                                            },
                                            fontFamily = s.uiFont(InterFontFamily),
                                            fontSize = 11.sp,
                                            color = palette.accent
                                        )
                                        Text(
                                            text = entry.title,
                                            fontFamily = fontForText(entry.title, LoraFontFamily),
                                            fontSize = 20.sp,
                                            lineHeight = 26.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    IconButton(onClick = { onToggleFavorite(entry) }) {
                                        Icon(
                                            imageVector = if (entry.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                            contentDescription = "Favorite",
                                            tint = if (entry.isFavorite) palette.accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }

                                entry.blocks.forEach { block ->
                                    when (block.type) {
                                        BlockType.TEXT -> {
                                            if (block.content.isNotBlank()) {
                                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    Text(
                                                        text = block.content,
                                                        fontFamily = fontForText(block.content, InterFontFamily),
                                                        fontSize = 15.sp,
                                                        lineHeight = 24.sp,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                    LinkPreviewChips(text = block.content)
                                                }
                                            }
                                        }
                                        BlockType.PHOTO -> {
                                            FramedPhotoCard(
                                                filePath = block.content,
                                                caption = block.caption,
                                                onClick = { zoomedPhoto = block.content to block.caption }
                                            )
                                        }
                                        BlockType.VIDEO -> {
                                            VideoPlayerCard(
                                                videoPath = block.content,
                                                caption = block.caption,
                                                durationMs = block.durationMs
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
                                                onTogglePlay = { audioPlayer.togglePlay(block.id, block.content, scope) },
                                                onCycleSpeed = { audioPlayer.cycleSpeed() }
                                            )
                                        }
                                    }
                                }

                                if (!entry.locationName.isNullOrBlank() && entry.latitude != null && entry.longitude != null) {
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(palette.accentSoft)
                                            .clickable { onOpenOnMap(entry.latitude, entry.longitude) }
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = palette.accent, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(entry.locationName, fontSize = 12.sp, color = palette.accent, fontFamily = fontForText(entry.locationName, InterFontFamily))
                                    }
                                }

                                PeoplePillsRow(entry.people)

                                HorizontalDivider(thickness = 1.dp, color = palette.hairline)

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        entry.tags.forEach { tag ->
                                            Text(
                                                text = tag,
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(palette.subtleSurface)
                                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { smartPageEntry = entry },
                                        modifier = Modifier.testTag("entry_smart_page_${entry.id}")
                                    ) {
                                        Icon(Icons.Outlined.AutoAwesome, contentDescription = s.smartPageView, tint = palette.accent, modifier = Modifier.size(19.dp))
                                    }
                                    IconButton(onClick = { onEditEntry(entry.id) }) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Edit entry", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
                                    }
                                    IconButton(onClick = { entryPendingDelete = entry }) {
                                        Icon(Icons.Outlined.Delete, contentDescription = "Delete entry", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = onWriteNewEntry,
            containerColor = palette.accent,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 20.dp, bottom = 20.dp)
                .testTag("write_page_fab")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "New entry")
        }
    }

    if (showEditNotebookDialog) {
        NewNotebookDialog(
            initialNotebook = notebook,
            onDismiss = { showEditNotebookDialog = false },
            onDelete = {
                showEditNotebookDialog = false
                showDeleteNotebookConfirm = true
            },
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
            text = { Text("Delete \"${notebook.title}\" and all entries inside it?", fontFamily = InterFontFamily) },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteNotebookConfirm = false
                    onDeleteNotebook()
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteNotebookConfirm = false }) { Text("Cancel") }
            }
        )
    }

    entryPendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { entryPendingDelete = null },
            title = { Text("Delete Entry?", fontFamily = LoraFontFamily) },
            text = { Text("Permanently remove \"${target.title}\"?", fontFamily = InterFontFamily) },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteEntry(target.id)
                    entryPendingDelete = null
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { entryPendingDelete = null }) { Text("Cancel") }
            }
        )
    }

    zoomedPhoto?.let { (path, cap) ->
        FullScreenPhotoViewer(photoPath = path, caption = cap, onDismiss = { zoomedPhoto = null })
    }

    smartPageEntry?.let { entry ->
        SmartDailyPageDialog(
            data = remember(entry) { SmartDailyPageData.fromEntry(entry, s.isBangla) },
            onDismiss = { smartPageEntry = null }
        )
    }
}
