package com.example.ui.screens.editor

import android.Manifest
import android.app.DatePickerDialog
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notes
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.data.local.LearnedWordEntity
import com.example.data.model.AvailableMoods
import com.example.data.model.AvailableWeathers
import com.example.data.model.BlockType
import com.example.data.model.MediaBlock
import com.example.data.model.MemoryEntry
import com.example.data.model.SmartSuggestion
import com.example.data.model.SuggestionKind
import com.example.data.service.AudioPlayerManager
import com.example.data.service.AudioRecorderManager
import com.example.data.service.SmartSuggestionEngine
import com.example.ui.components.AudioVoiceNoteCard
import com.example.ui.components.DateFormatters
import com.example.ui.components.FullScreenPhotoViewer
import com.example.ui.components.LocationPickerDialog
import com.example.ui.components.PolaroidPhotoCard
import com.example.ui.components.VideoPlayerCard
import com.example.ui.components.WaveformBars
import com.example.ui.components.formatDuration
import com.example.ui.components.paperTexture
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalJournalPalette
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.fontForText
import kotlinx.coroutines.launch
import java.io.File
import java.util.Calendar
import java.util.UUID

@Composable
fun MemoryEditorScreen(
    notebookId: String,
    existingEntry: MemoryEntry?,
    learnedWords: List<LearnedWordEntity>,
    savedPlaces: List<String>,
    savedTags: List<String>,
    audioRecorder: AudioRecorderManager,
    audioPlayer: AudioPlayerManager,
    onCopyMedia: suspend (Uri, String) -> Result<String>,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit,
    onSave: (MemoryEntry) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val journalPalette = LocalJournalPalette.current

    val entryId = remember(existingEntry) { existingEntry?.id ?: "mem_${UUID.randomUUID().toString().take(8)}" }
    var title by remember(existingEntry) { mutableStateOf(existingEntry?.title ?: "") }
    var createdAt by remember(existingEntry) { mutableLongStateOf(existingEntry?.createdAt ?: System.currentTimeMillis()) }
    var moodId by remember(existingEntry) { mutableStateOf(existingEntry?.moodId ?: AvailableMoods.first().id) }
    var weatherLabel by remember(existingEntry) { mutableStateOf(existingEntry?.weatherLabel ?: AvailableWeathers.first().let { "${it.emoji} ${it.label}" }) }
    var isFavorite by remember(existingEntry) { mutableStateOf(existingEntry?.isFavorite ?: false) }
    var paperStyle by remember(existingEntry) { mutableStateOf(existingEntry?.paperStyle ?: "DOTTED") }
    var locationName by remember(existingEntry) { mutableStateOf(existingEntry?.locationName) }
    var latitude by remember(existingEntry) { mutableStateOf(existingEntry?.latitude) }
    var longitude by remember(existingEntry) { mutableStateOf(existingEntry?.longitude) }

    val tags = remember(existingEntry) {
        mutableStateListOf<String>().apply {
            addAll(existingEntry?.tags ?: listOf("#Campus"))
        }
    }
    var customTagInput by remember { mutableStateOf("") }

    val blocks = remember(existingEntry) {
        mutableStateListOf<MediaBlock>().apply {
            if (existingEntry != null && existingEntry.blocks.isNotEmpty()) {
                addAll(existingEntry.blocks)
            } else {
                add(
                    MediaBlock(
                        id = "blk_${UUID.randomUUID().toString().take(8)}",
                        entryId = entryId,
                        type = BlockType.TEXT,
                        content = ""
                    )
                )
            }
        }
    }

    var focusedTextBlockId by remember {
        mutableStateOf(blocks.firstOrNull { it.type == BlockType.TEXT }?.id)
    }

    var showLocationDialog by remember { mutableStateOf(false) }
    var zoomedPhoto by remember { mutableStateOf<Pair<String, String>?>(null) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }

    val isRecording by audioRecorder.isRecording.collectAsState()
    val recordingElapsedMs by audioRecorder.elapsedMs.collectAsState()
    val liveAmps by audioRecorder.liveAmplitudes.collectAsState()
    val recError by audioRecorder.errorMessage.collectAsState()

    val playingId by audioPlayer.playingId.collectAsState()
    val isPlaying by audioPlayer.isPlaying.collectAsState()
    val playProgress by audioPlayer.progress.collectAsState()
    val playSpeed by audioPlayer.playbackSpeed.collectAsState()

    DisposableEffect(Unit) {
        onDispose {
            if (audioRecorder.isRecording.value) audioRecorder.stopAndDiscard()
            audioPlayer.stop()
        }
    }

    // Active text block content drives Smart Bangla/English/Banglish suggestion bar
    val activeTextContent = blocks.firstOrNull { it.id == focusedTextBlockId }?.content
        ?: blocks.lastOrNull { it.type == BlockType.TEXT }?.content.orEmpty()

    val suggestions = remember(activeTextContent, learnedWords, savedPlaces, savedTags) {
        SmartSuggestionEngine.getSuggestions(
            currentText = activeTextContent,
            learnedWords = learnedWords,
            savedPlaces = savedPlaces,
            savedTags = savedTags
        )
    }

    fun applySuggestion(suggestion: SmartSuggestion) {
        // Apply metadata triggers if attached
        suggestion.triggerMoodId?.let { moodId = it }
        suggestion.triggerWeather?.let { weatherLabel = it }
        suggestion.triggerTag?.let { newTag ->
            if (tags.none { it.equals(newTag, ignoreCase = true) }) tags.add(newTag)
        }
        if (suggestion.kind == SuggestionKind.LOCATION) {
            locationName = suggestion.insertText
            onShowMessage("Location set to ${suggestion.insertText}")
            return
        }
        if (suggestion.insertText.isBlank()) return

        var targetIdx = blocks.indexOfFirst { it.id == focusedTextBlockId && it.type == BlockType.TEXT }
        if (targetIdx == -1) targetIdx = blocks.indexOfLast { it.type == BlockType.TEXT }
        if (targetIdx == -1) {
            val newBlock = MediaBlock(
                id = "blk_${UUID.randomUUID().toString().take(8)}",
                entryId = entryId,
                type = BlockType.TEXT,
                content = suggestion.insertText
            )
            blocks.add(newBlock)
            focusedTextBlockId = newBlock.id
            return
        }

        val current = blocks[targetIdx].content
        val updated = if (suggestion.isFullReplacement) {
            val trimmed = current.trimEnd()
            val lastSpace = trimmed.lastIndexOfAny(charArrayOf(' ', '\n'))
            if (lastSpace >= 0) trimmed.substring(0, lastSpace + 1) + suggestion.insertText + " "
            else suggestion.insertText + " "
        } else {
            val sep = if (current.isEmpty() || current.endsWith(" ") || current.endsWith("\n")) "" else " "
            current + sep + suggestion.insertText
        }
        blocks[targetIdx] = blocks[targetIdx].copy(content = updated)
    }

    // Photo Picker (Zero permission required — Play Policy compliant!)
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                onCopyMedia(uri, "jpg").onSuccess { path ->
                    blocks.add(
                        MediaBlock(
                            id = "blk_${UUID.randomUUID().toString().take(8)}",
                            entryId = entryId,
                            type = BlockType.PHOTO,
                            content = path,
                            isPolaroid = true
                        )
                    )
                }.onFailure {
                    onShowMessage("Could not attach photo.")
                }
            }
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                onCopyMedia(uri, "mp4").onSuccess { path ->
                    blocks.add(
                        MediaBlock(
                            id = "blk_${UUID.randomUUID().toString().take(8)}",
                            entryId = entryId,
                            type = BlockType.VIDEO,
                            content = path,
                            caption = "Video Moment"
                        )
                    )
                }.onFailure {
                    onShowMessage("Could not attach video.")
                }
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val file = pendingCameraFile
        if (success && file != null && file.exists()) {
            scope.launch {
                val uri = Uri.fromFile(file)
                onCopyMedia(uri, "jpg").onSuccess { savedPath ->
                    blocks.add(
                        MediaBlock(
                            id = "blk_${UUID.randomUUID().toString().take(8)}",
                            entryId = entryId,
                            type = BlockType.PHOTO,
                            content = savedPath,
                            isPolaroid = true
                        )
                    )
                }
            }
        }
        pendingCameraFile = null
    }

    fun launchCameraCapture() {
        try {
            val dir = File(context.cacheDir, "camera_captures").apply { mkdirs() }
            val photoFile = File(dir, "capture_${System.currentTimeMillis()}.jpg")
            pendingCameraFile = photoFile
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
            cameraLauncher.launch(uri)
        } catch (e: Exception) {
            onShowMessage("Camera unavailable on this device.")
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchCameraCapture()
        else onShowMessage("Camera permission denied. Use Gallery picker instead!")
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            audioRecorder.startRecording(scope)
        } else {
            onShowMessage("Microphone permission denied. Enable it in Settings to record voice notes.")
        }
    }

    fun openDatePicker() {
        val cal = Calendar.getInstance().apply { timeInMillis = createdAt }
        DatePickerDialog(
            context,
            { _, year, month, day ->
                cal.set(Calendar.YEAR, year)
                cal.set(Calendar.MONTH, month)
                cal.set(Calendar.DAY_OF_MONTH, day)
                createdAt = cal.timeInMillis
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(journalPalette.paperSurface)
            .paperTexture(paperStyle, journalPalette.paperDot, journalPalette.ruledLine)
            .imePadding()
    ) {
        // Editor Top Bar
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Discard and go back")
                }
                Text(
                    text = if (existingEntry == null) "New Journal Page" else "Edit Page",
                    fontFamily = LoraFontFamily,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { isFavorite = !isFavorite }) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = "Favorite toggle",
                        tint = if (isFavorite) journalPalette.goldAccent else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = {
                        val finalEntry = MemoryEntry(
                            id = entryId,
                            notebookId = notebookId,
                            title = title.trim().ifBlank { DateFormatters.shortDate(createdAt) },
                            createdAt = createdAt,
                            updatedAt = System.currentTimeMillis(),
                            moodId = moodId,
                            weatherLabel = weatherLabel,
                            tags = tags.toList(),
                            isFavorite = isFavorite,
                            locationName = locationName,
                            latitude = latitude,
                            longitude = longitude,
                            paperStyle = paperStyle,
                            blocks = blocks.toList()
                        )
                        onSave(finalEntry)
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = journalPalette.goldAccent,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    modifier = Modifier
                        .padding(end = 6.dp)
                        .height(44.dp)
                        .testTag("save_memory_button")
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Save", fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Scrollable Journal Editor Canvas
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Date & Paper Style Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(journalPalette.goldWash)
                            .clickable { openDatePicker() }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.CalendarToday, contentDescription = "Pick date", tint = journalPalette.goldAccent, modifier = Modifier.size(14.dp))
                        Text(
                            text = DateFormatters.fullDate(createdAt),
                            fontFamily = LoraFontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = journalPalette.goldAccent
                        )
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                            .clickable { paperStyle = if (paperStyle == "DOTTED") "RULED" else "DOTTED" }
                            .padding(horizontal = 10.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = if (paperStyle == "DOTTED") "Dotted Paper" else "Ruled Paper",
                            fontFamily = InterFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Entry Title Input
            item {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = {
                        Text(
                            "Give this memory a title… / শিরোনাম লিখুন",
                            fontFamily = LoraFontFamily,
                            fontSize = 19.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        )
                    },
                    textStyle = TextStyle(
                        fontFamily = fontForText(title, LoraFontFamily),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = journalPalette.goldAccent,
                        unfocusedBorderColor = Color.Transparent,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("editor_title_input")
                )
            }

            // Mood Selector Strip
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AvailableMoods.forEach { mood ->
                        val selected = moodId == mood.id
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) journalPalette.goldAccent else MaterialTheme.colorScheme.surface.copy(alpha = 0.8f))
                                .border(1.dp, if (selected) journalPalette.goldAccent else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                                .clickable { moodId = mood.id }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(mood.emoji, fontSize = 14.sp)
                            Text(
                                text = mood.label,
                                fontFamily = InterFontFamily,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Weather Strip
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AvailableWeathers.forEach { w ->
                        val full = "${w.emoji} ${w.label}"
                        val selected = weatherLabel == full
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) journalPalette.goldWash else Color.Transparent)
                                .border(1.dp, if (selected) journalPalette.goldAccent else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                .clickable { weatherLabel = full }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = full,
                                fontFamily = InterFontFamily,
                                fontSize = 11.sp,
                                color = if (selected) journalPalette.goldAccent else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Multimodal Blocks
            itemsIndexed(blocks, key = { _, b -> b.id }) { idx, block ->
                when (block.type) {
                    BlockType.TEXT -> {
                        OutlinedTextField(
                            value = block.content,
                            onValueChange = { updated ->
                                focusedTextBlockId = block.id
                                blocks[idx] = block.copy(content = updated)
                            },
                            placeholder = {
                                Text(
                                    "Write in Bangla, English, or Banglish… (Try typing 'ajke', 'tour', 'bristi', 'bondhu')",
                                    fontFamily = InterFontFamily,
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                )
                            },
                            textStyle = TextStyle(
                                fontFamily = fontForText(block.content, InterFontFamily),
                                fontSize = 15.sp,
                                lineHeight = 24.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            minLines = 4,
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = journalPalette.goldAccent.copy(alpha = 0.65f),
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                                focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.45f),
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.25f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("editor_story_input_$idx")
                        )
                    }

                    BlockType.PHOTO -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.55f))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PolaroidPhotoCard(
                                photoRef = block.content,
                                caption = block.caption,
                                isPolaroid = block.isPolaroid,
                                onClick = { zoomedPhoto = block.content to block.caption }
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Polaroid Frame", fontFamily = InterFontFamily, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Switch(
                                        checked = block.isPolaroid,
                                        onCheckedChange = { checked -> blocks[idx] = block.copy(isPolaroid = checked) },
                                        colors = SwitchDefaults.colors(checkedTrackColor = journalPalette.goldAccent)
                                    )
                                }
                                IconButton(onClick = { blocks.removeAt(idx) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove photo", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            OutlinedTextField(
                                value = block.caption,
                                onValueChange = { blocks[idx] = block.copy(caption = it) },
                                placeholder = { Text("Add a Polaroid caption…", fontSize = 12.sp) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    BlockType.VIDEO -> {
                        VideoPlayerCard(
                            videoPath = block.content,
                            caption = block.caption,
                            onRemove = { blocks.removeAt(idx) }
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
                            onCycleSpeed = { audioPlayer.cycleSpeed() },
                            onRemove = { blocks.removeAt(idx) }
                        )
                    }
                }
            }

            // Location Tag Card
            item {
                if (!locationName.isNullOrBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(journalPalette.goldWash)
                            .border(1.dp, journalPalette.goldAccent.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                            .clickable { showLocationDialog = true }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = journalPalette.goldAccent, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = locationName!!,
                            fontFamily = fontForText(locationName!!, InterFontFamily),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = {
                            locationName = null
                            latitude = null
                            longitude = null
                        }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Remove location", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // Tags Section
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        tags.forEach { tag ->
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(journalPalette.goldWash)
                                    .clickable { tags.remove(tag) }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(tag, fontFamily = InterFontFamily, fontSize = 12.sp, color = journalPalette.goldAccent, fontWeight = FontWeight.Medium)
                                Icon(Icons.Rounded.Close, contentDescription = "Remove tag $tag", tint = journalPalette.goldAccent, modifier = Modifier.size(13.dp))
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = customTagInput,
                            onValueChange = { customTagInput = it },
                            placeholder = { Text("Add tag (e.g., #Sylhet)", fontSize = 12.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                val raw = customTagInput.trim()
                                if (raw.isNotEmpty()) {
                                    val formatted = if (raw.startsWith("#")) raw else "#$raw"
                                    if (tags.none { it.equals(formatted, ignoreCase = true) }) {
                                        tags.add(formatted)
                                    }
                                    customTagInput = ""
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(journalPalette.goldWash)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Add tag", tint = journalPalette.goldAccent)
                        }
                    }
                }
            }
        }

        // Live Audio Recording Bar
        AnimatedVisibility(visible = isRecording) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF3E1C1C))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFF6B6B))
                )
                Text(
                    text = formatDuration(recordingElapsedMs),
                    color = Color.White,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
                WaveformBars(
                    amplitudes = liveAmps,
                    progressFraction = 1f,
                    activeColor = Color(0xFFFFA8A8),
                    inactiveColor = Color(0x44FFFFFF),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        val saved = audioRecorder.stopAndSave()
                        if (saved != null) {
                            blocks.add(
                                MediaBlock(
                                    id = "blk_${UUID.randomUUID().toString().take(8)}",
                                    entryId = entryId,
                                    type = BlockType.AUDIO,
                                    content = saved.filePath,
                                    caption = "Voice Memo",
                                    durationMs = saved.durationMs,
                                    waveformData = saved.waveformCsv
                                )
                            )
                        } else if (recError != null) {
                            onShowMessage(recError!!)
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF6B6B))
                ) {
                    Icon(Icons.Rounded.Stop, contentDescription = "Stop recording", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Save", fontFamily = InterFontFamily, fontSize = 12.sp)
                }
            }
        }

        // SMART OFFLINE BANGLA / ENGLISH / BANGLISH SUGGESTION BAR
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            tonalElevation = 4.dp,
            modifier = Modifier
                .fillMaxWidth()
                .border(0.75.dp, journalPalette.goldAccent.copy(alpha = 0.25f))
                .testTag("smart_suggestion_bar")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = "Smart suggestions",
                    tint = journalPalette.goldAccent,
                    modifier = Modifier.size(16.dp)
                )
                suggestions.forEach { chip ->
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(journalPalette.goldWash)
                            .border(0.8.dp, journalPalette.goldAccent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                            .clickable { applySuggestion(chip) }
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = chip.displayText,
                            fontFamily = fontForText(chip.displayText, InterFontFamily),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                        if (chip.badge != null) {
                            Text(
                                text = chip.badge,
                                fontFamily = InterFontFamily,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = journalPalette.goldAccent
                            )
                        }
                    }
                }
            }
        }

        // Multimodal Attachment Toolbar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    val nb = MediaBlock(
                        id = "blk_${UUID.randomUUID().toString().take(8)}",
                        entryId = entryId,
                        type = BlockType.TEXT,
                        content = ""
                    )
                    blocks.add(nb)
                    focusedTextBlockId = nb.id
                }) {
                    Icon(Icons.Rounded.Notes, contentDescription = "Add note block", tint = journalPalette.goldAccent)
                }
                IconButton(onClick = {
                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = "Pick photo from gallery", tint = journalPalette.goldAccent)
                }
                IconButton(onClick = {
                    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                    if (granted) launchCameraCapture()
                    else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                }) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = "Capture photo", tint = journalPalette.goldAccent)
                }
                IconButton(onClick = {
                    videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                }) {
                    Icon(Icons.Rounded.Videocam, contentDescription = "Pick video", tint = journalPalette.goldAccent)
                }
                IconButton(onClick = {
                    if (isRecording) {
                        val saved = audioRecorder.stopAndSave()
                        if (saved != null) {
                            blocks.add(
                                MediaBlock(
                                    id = "blk_${UUID.randomUUID().toString().take(8)}",
                                    entryId = entryId,
                                    type = BlockType.AUDIO,
                                    content = saved.filePath,
                                    caption = "Voice Memo",
                                    durationMs = saved.durationMs,
                                    waveformData = saved.waveformCsv
                                )
                            )
                        }
                    } else {
                        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                        if (granted) audioRecorder.startRecording(scope)
                        else audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }) {
                    Icon(
                        imageVector = if (isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        contentDescription = if (isRecording) "Stop recording" else "Record voice note",
                        tint = if (isRecording) Color(0xFFFF6B6B) else journalPalette.goldAccent
                    )
                }
                IconButton(onClick = { showLocationDialog = true }) {
                    Icon(Icons.Rounded.LocationOn, contentDescription = "Pin location", tint = journalPalette.goldAccent)
                }
            }
        }
    }

    if (showLocationDialog) {
        LocationPickerDialog(
            initialName = locationName,
            initialLat = latitude,
            initialLon = longitude,
            onDismiss = { showLocationDialog = false },
            onConfirm = { name, lat, lon ->
                locationName = name
                latitude = lat
                longitude = lon
                showLocationDialog = false
            }
        )
    }

    zoomedPhoto?.let { (ref, cap) ->
        FullScreenPhotoViewer(photoRef = ref, caption = cap, onDismiss = { zoomedPhoto = null })
    }
}
