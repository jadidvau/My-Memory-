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
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Notes
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Stop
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
import com.example.data.model.BlockType
import com.example.data.model.MediaBlock
import com.example.data.model.MemoryEntry
import com.example.data.model.SmartSuggestion
import com.example.data.model.SuggestionKind
import com.example.data.service.AudioPlayerManager
import com.example.data.service.AudioRecorderManager
import com.example.data.service.LiveWeather
import com.example.data.service.PdfBookExporter
import com.example.data.service.SmartJournalParser
import com.example.data.service.SmartSuggestionEngine
import com.example.ui.components.AudioVoiceNoteCard
import com.example.ui.components.LinkPreviewChips
import com.example.ui.components.SmartInsightsStrip
import com.example.ui.components.TranslateBnEnButton
import com.example.ui.components.DateFormatters
import com.example.ui.components.FramedPhotoCard
import com.example.ui.components.FullScreenPhotoViewer
import com.example.ui.components.LocationPickerDialog
import com.example.ui.components.PeopleTagsInput
import com.example.ui.components.VideoPlayerCard
import com.example.ui.components.WaveformBars
import com.example.ui.components.formatDuration
import com.example.ui.components.paperTexture
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalAppStrings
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
    savedPeople: List<String> = emptyList(),
    audioRecorder: AudioRecorderManager,
    audioPlayer: AudioPlayerManager,
    onCopyMedia: suspend (Uri, Boolean) -> Result<String>,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit,
    onSave: (MemoryEntry) -> Unit,
    liveWeather: LiveWeather? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val palette = LocalJournalPalette.current
    val s = LocalAppStrings.current

    val entryId = remember(existingEntry) { existingEntry?.id ?: "mem_${UUID.randomUUID().toString().take(8)}" }
    var title by remember(existingEntry) { mutableStateOf(existingEntry?.title ?: "") }
    var createdAt by remember(existingEntry) { mutableLongStateOf(existingEntry?.createdAt ?: System.currentTimeMillis()) }
    var moodId by remember(existingEntry) { mutableStateOf(existingEntry?.moodId ?: AvailableMoods.first().id) }
    var isFavorite by remember(existingEntry) { mutableStateOf(existingEntry?.isFavorite ?: false) }
    var paperStyle by remember(existingEntry) { mutableStateOf(existingEntry?.paperStyle ?: "PLAIN") }
    var locationName by remember(existingEntry) { mutableStateOf(existingEntry?.locationName) }
    var latitude by remember(existingEntry) { mutableStateOf(existingEntry?.latitude) }
    var longitude by remember(existingEntry) { mutableStateOf(existingEntry?.longitude) }
    val weatherStamp = remember(existingEntry, liveWeather, s.isBangla) {
        existingEntry?.weatherLabel?.takeIf { it.isNotBlank() }
            ?: liveWeather?.formatStamp(s.isBangla).orEmpty()
    }

    val tags = remember(existingEntry) { mutableStateListOf<String>().apply { addAll(existingEntry?.tags.orEmpty()) } }
    val people = remember(existingEntry) { mutableStateListOf<String>().apply { addAll(existingEntry?.people.orEmpty()) } }
    var customTagInput by remember { mutableStateOf("") }

    val blocks = remember(existingEntry) {
        mutableStateListOf<MediaBlock>().apply {
            if (existingEntry != null && existingEntry.blocks.isNotEmpty()) {
                addAll(existingEntry.blocks)
            } else {
                add(MediaBlock(id = "blk_${UUID.randomUUID().toString().take(8)}", entryId = entryId, type = BlockType.TEXT, content = ""))
            }
        }
    }

    var focusedTextBlockId by remember { mutableStateOf(blocks.firstOrNull { it.type == BlockType.TEXT }?.id) }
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

    val activeText = blocks.firstOrNull { it.id == focusedTextBlockId }?.content
        ?: blocks.lastOrNull { it.type == BlockType.TEXT }?.content.orEmpty()

    val allTextContent = blocks.filter { it.type == BlockType.TEXT }.joinToString("\n") { it.content }
    val smartAnalysis = remember(allTextContent, savedPeople, savedPlaces) {
        SmartJournalParser.analyze(allTextContent, savedPeople, savedPlaces)
    }

    val suggestions = remember(activeText, learnedWords, savedPlaces, savedTags) {
        SmartSuggestionEngine.getSuggestions(activeText, learnedWords, savedPlaces, savedTags)
    }

    fun applySuggestion(suggestion: SmartSuggestion) {
        suggestion.triggerTag?.let { t -> if (tags.none { it.equals(t, ignoreCase = true) }) tags.add(t) }
        if (suggestion.kind == SuggestionKind.LOCATION) {
            locationName = suggestion.insertText
            return
        }
        if (suggestion.insertText.isBlank()) return
        val idx = blocks.indexOfFirst { it.id == focusedTextBlockId && it.type == BlockType.TEXT }
            .takeIf { it >= 0 } ?: blocks.indexOfLast { it.type == BlockType.TEXT }
        if (idx < 0) return

        val cur = blocks[idx].content
        val updated = if (suggestion.isFullReplacement) {
            val trimmed = cur.trimEnd()
            val lastSpace = trimmed.lastIndexOfAny(charArrayOf(' ', '\n'))
            if (lastSpace >= 0) trimmed.substring(0, lastSpace + 1) + suggestion.insertText + " "
            else suggestion.insertText + " "
        } else cur + suggestion.insertText
        blocks[idx] = blocks[idx].copy(content = updated)
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                onCopyMedia(uri, false).onSuccess { path ->
                    blocks.add(MediaBlock(id = "blk_${UUID.randomUUID().toString().take(8)}", entryId = entryId, type = BlockType.PHOTO, content = path))
                }.onFailure { onShowMessage("Could not attach photo.") }
            }
        }
    }

    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                onCopyMedia(uri, true).onSuccess { path ->
                    blocks.add(MediaBlock(id = "blk_${UUID.randomUUID().toString().take(8)}", entryId = entryId, type = BlockType.VIDEO, content = path, caption = "Video"))
                }.onFailure { onShowMessage("Could not attach video.") }
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val file = pendingCameraFile
        if (ok && file != null && file.exists()) {
            scope.launch {
                onCopyMedia(Uri.fromFile(file), false).onSuccess { path ->
                    blocks.add(MediaBlock(id = "blk_${UUID.randomUUID().toString().take(8)}", entryId = entryId, type = BlockType.PHOTO, content = path))
                }
            }
        }
        pendingCameraFile = null
    }

    fun launchCamera() {
        try {
            val dir = File(context.cacheDir, "camera_captures").apply { mkdirs() }
            val file = File(dir, "cap_${System.currentTimeMillis()}.jpg")
            pendingCameraFile = file
            cameraLauncher.launch(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file))
        } catch (_: Exception) {
            onShowMessage("Camera unavailable.")
        }
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) launchCamera() else onShowMessage("Camera permission denied.")
    }

    val audioPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) audioRecorder.startRecording(scope) else onShowMessage("Microphone permission denied.")
    }

    fun pickDate() {
        val cal = Calendar.getInstance().apply { timeInMillis = createdAt }
        DatePickerDialog(context, { _, y, m, d ->
            cal.set(y, m, d)
            createdAt = cal.timeInMillis
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.paperSurface)
            .paperTexture(paperStyle, palette.paperDot, palette.ruledLine)
            .imePadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .statusBarsPadding()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = if (existingEntry == null) "New Entry" else "Edit Entry",
                fontFamily = LoraFontFamily,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { isFavorite = !isFavorite }) {
                Icon(
                    imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    contentDescription = "Favorite",
                    tint = if (isFavorite) palette.accent else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(
                onClick = {
                    onSave(
                        MemoryEntry(
                            id = entryId,
                            notebookId = notebookId,
                            title = title.trim().ifBlank { DateFormatters.shortDate(createdAt) },
                            createdAt = createdAt,
                            updatedAt = System.currentTimeMillis(),
                            moodId = moodId,
                            weatherLabel = weatherStamp,
                            tags = tags.toList(),
                            isFavorite = isFavorite,
                            locationName = locationName,
                            latitude = latitude,
                            longitude = longitude,
                            paperStyle = paperStyle,
                            people = people.toList(),
                            blocks = blocks.toList()
                        )
                    )
                },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = MaterialTheme.colorScheme.onPrimary),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                modifier = Modifier.padding(end = 6.dp).height(42.dp).testTag("save_memory_button")
            ) {
                Text("Save", fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold)
            }
        }
        HorizontalDivider(thickness = 1.dp, color = palette.hairline)

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .border(1.dp, palette.hairline, RoundedCornerShape(8.dp))
                            .clickable { pickDate() }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Outlined.CalendarToday, contentDescription = null, tint = palette.accent, modifier = Modifier.size(14.dp))
                        Text(DateFormatters.fullDate(createdAt), fontFamily = InterFontFamily, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        TranslateBnEnButton(
                            textProvider = {
                                blocks.firstOrNull { it.id == focusedTextBlockId && it.type == BlockType.TEXT }?.content
                                    ?: blocks.firstOrNull { it.type == BlockType.TEXT }?.content.orEmpty()
                            },
                            onTranslated = { translated, _, toLang ->
                                val idx = blocks.indexOfFirst { it.id == focusedTextBlockId && it.type == BlockType.TEXT }
                                    .takeIf { it >= 0 } ?: blocks.indexOfFirst { it.type == BlockType.TEXT }
                                if (idx >= 0) {
                                    blocks[idx] = blocks[idx].copy(content = translated)
                                    onShowMessage("${s.translateReplacedMsg} ${if (toLang == "bn") s.langBanglaLabel else s.langEnglishLabel}")
                                }
                            },
                            onError = onShowMessage
                        )
                        Text(
                            text = paperStyle.lowercase().replaceFirstChar { it.uppercase() },
                            fontFamily = InterFontFamily,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .border(1.dp, palette.hairline, RoundedCornerShape(8.dp))
                                .clickable {
                                    paperStyle = when (paperStyle) {
                                        "PLAIN" -> "RULED"
                                        "RULED" -> "DOTTED"
                                        else -> "PLAIN"
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }
                if (weatherStamp.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = weatherStamp,
                        fontFamily = s.uiFont(InterFontFamily),
                        fontSize = 11.sp,
                        color = palette.accent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(palette.accentSoft.copy(alpha = 0.6f))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            item {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = { Text("Title", fontFamily = LoraFontFamily, fontSize = 22.sp, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)) },
                    textStyle = TextStyle(fontFamily = fontForText(title, LoraFontFamily), fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("editor_title_input")
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AvailableMoods.forEach { mood ->
                        val selected = moodId == mood.id
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) palette.accentSoft else Color.Transparent)
                                .border(1.dp, if (selected) palette.accent else palette.hairline, RoundedCornerShape(8.dp))
                                .clickable { moodId = mood.id }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = mood.label,
                                fontFamily = InterFontFamily,
                                fontSize = 12.sp,
                                color = if (selected) palette.accent else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            itemsIndexed(blocks, key = { _, b -> b.id }) { idx, block ->
                when (block.type) {
                    BlockType.TEXT -> {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = block.content,
                                onValueChange = { updated ->
                                    focusedTextBlockId = block.id
                                    blocks[idx] = block.copy(content = updated)
                                },
                                placeholder = { Text("Begin writing… (Bangla, English, or Banglish)", fontFamily = InterFontFamily, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)) },
                                textStyle = TextStyle(fontFamily = fontForText(block.content, InterFontFamily), fontSize = 15.sp, lineHeight = 24.sp, color = MaterialTheme.colorScheme.onSurface),
                                minLines = 5,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Color.Transparent,
                                    unfocusedBorderColor = Color.Transparent,
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent
                                ),
                                modifier = Modifier.fillMaxWidth().testTag("editor_story_input_$idx")
                            )
                            LinkPreviewChips(text = block.content)
                        }
                    }
                    BlockType.PHOTO -> {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            FramedPhotoCard(
                                filePath = block.content,
                                caption = block.caption,
                                onClick = { zoomedPhoto = block.content to block.caption }
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = block.caption,
                                    onValueChange = { blocks[idx] = block.copy(caption = it) },
                                    placeholder = { Text("Caption (optional)", fontSize = 12.sp) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { blocks.removeAt(idx) }) {
                                    Icon(Icons.Outlined.Delete, contentDescription = "Remove photo", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                    BlockType.VIDEO -> {
                        VideoPlayerCard(
                            videoPath = block.content,
                            caption = block.caption,
                            durationMs = block.durationMs,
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

            item(key = "smart_insights_strip") {
                SmartInsightsStrip(
                    analysis = smartAnalysis,
                    currentMoodId = moodId,
                    existingTags = tags.toList(),
                    existingPeople = people.toList(),
                    onApplyMood = { moodId = it },
                    onAddTag = { t -> if (tags.none { it.equals(t, ignoreCase = true) }) tags.add(t) },
                    onAddPerson = { p -> if (people.none { it.equals(p, ignoreCase = true) }) people.add(p) },
                    onApplyPlace = { place -> locationName = place },
                    onAddExpense = { exp ->
                        val tag = "#৳${PdfBookExporter.formatBdt(exp.amountBdt)}"
                        if (tags.none { it.equals(tag, ignoreCase = true) }) tags.add(tag)
                        onShowMessage("Detected ৳${PdfBookExporter.formatBdt(exp.amountBdt)} (${exp.note})")
                    }
                )
            }

            if (!locationName.isNullOrBlank()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.subtleSurface)
                            .border(1.dp, palette.hairline, RoundedCornerShape(10.dp))
                            .clickable { showLocationDialog = true }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(locationName!!, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                        IconButton(onClick = { locationName = null; latitude = null; longitude = null }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Remove location", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (tags.isNotEmpty()) {
                        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            tags.forEach { tag ->
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(palette.subtleSurface)
                                        .clickable { tags.remove(tag) }
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(tag, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface)
                                    Icon(Icons.Rounded.Close, contentDescription = "Remove tag", modifier = Modifier.size(12.dp))
                                }
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = customTagInput,
                            onValueChange = { customTagInput = it },
                            placeholder = { Text("Add tag", fontSize = 12.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = palette.accent, unfocusedBorderColor = palette.hairline),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                val raw = customTagInput.trim()
                                if (raw.isNotEmpty()) {
                                    val t = if (raw.startsWith("#")) raw else "#$raw"
                                    if (tags.none { it.equals(t, ignoreCase = true) }) tags.add(t)
                                    customTagInput = ""
                                }
                            }
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Add tag", tint = palette.accent)
                        }
                    }
                    PeopleTagsInput(
                        people = people.toList(),
                        suggestions = savedPeople,
                        onAddPerson = { name -> if (people.none { it.equals(name, ignoreCase = true) }) people.add(name) },
                        onRemovePerson = { name -> people.remove(name) }
                    )
                }
            }
        }

        // Live Audio Recording Strip
        AnimatedVisibility(visible = isRecording) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF3A1D1D))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(Color(0xFFE0645A)))
                Text(formatDuration(recordingElapsedMs), color = Color.White, fontFamily = InterFontFamily, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                WaveformBars(liveAmps, 1f, Color(0xFFFFB2AB), Color(0x44FFFFFF), Modifier.weight(1f))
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
                                    caption = "Voice Note",
                                    durationMs = saved.durationMs,
                                    waveformData = saved.waveformCsv
                                )
                            )
                        } else if (recError != null) onShowMessage(recError!!)
                    },
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE0645A))
                ) {
                    Icon(Icons.Rounded.Stop, contentDescription = "Stop", modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Save", fontSize = 12.sp)
                }
            }
        }

        // Learned Word Suggestion Bar (strictly from real user entries — hidden when empty)
        AnimatedVisibility(visible = suggestions.isNotEmpty()) {
            Column {
                HorizontalDivider(thickness = 1.dp, color = palette.hairline)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    suggestions.forEach { chip ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.subtleSurface)
                                .clickable { applySuggestion(chip) }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = chip.displayText,
                                fontFamily = fontForText(chip.displayText, InterFontFamily),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Flat Hairline Attachment Toolbar
        HorizontalDivider(thickness = 1.dp, color = palette.hairline)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .navigationBarsPadding()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            IconButton(onClick = {
                val nb = MediaBlock(id = "blk_${UUID.randomUUID().toString().take(8)}", entryId = entryId, type = BlockType.TEXT, content = "")
                blocks.add(nb)
                focusedTextBlockId = nb.id
            }) { Icon(Icons.Outlined.Notes, contentDescription = "Add text", tint = MaterialTheme.colorScheme.onSurfaceVariant) }

            IconButton(onClick = {
                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }) { Icon(Icons.Outlined.PhotoLibrary, contentDescription = "Pick photo", tint = MaterialTheme.colorScheme.onSurfaceVariant) }

            IconButton(onClick = {
                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                if (granted) launchCamera() else cameraPermLauncher.launch(Manifest.permission.CAMERA)
            }) { Icon(Icons.Outlined.CameraAlt, contentDescription = "Take photo", tint = MaterialTheme.colorScheme.onSurfaceVariant) }

            IconButton(onClick = {
                videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
            }) { Icon(Icons.Outlined.Videocam, contentDescription = "Pick video", tint = MaterialTheme.colorScheme.onSurfaceVariant) }

            IconButton(onClick = {
                if (isRecording) {
                    audioRecorder.stopAndSave()?.let { saved ->
                        blocks.add(MediaBlock(id = "blk_${UUID.randomUUID().toString().take(8)}", entryId = entryId, type = BlockType.AUDIO, content = saved.filePath, caption = "Voice Note", durationMs = saved.durationMs, waveformData = saved.waveformCsv))
                    }
                } else {
                    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                    if (granted) audioRecorder.startRecording(scope) else audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            }) {
                Icon(
                    imageVector = if (isRecording) Icons.Rounded.Stop else Icons.Outlined.Mic,
                    contentDescription = "Record audio",
                    tint = if (isRecording) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(onClick = { showLocationDialog = true }) {
                Icon(Icons.Outlined.LocationOn, contentDescription = "Pick location", tint = MaterialTheme.colorScheme.onSurfaceVariant)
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

    zoomedPhoto?.let { (path, cap) ->
        FullScreenPhotoViewer(photoPath = path, caption = cap, onDismiss = { zoomedPhoto = null })
    }
}
