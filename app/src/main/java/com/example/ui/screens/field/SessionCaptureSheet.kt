package com.example.ui.screens.field

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.speech.RecognizerIntent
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.data.model.FieldSession
import com.example.data.service.LocationHelper
import com.example.data.service.PdfBookExporter
import com.example.data.service.SmartJournalParser
import com.example.ui.components.FullScreenPhotoViewer
import com.example.ui.components.FullScreenVideoDialog
import com.example.ui.components.LinkPreviewChips
import com.example.ui.components.LocalPhotoImage
import com.example.ui.components.LocationPickerDialog
import com.example.ui.components.PeopleTagsInput
import com.example.ui.components.SmartInsightsStrip
import com.example.ui.components.TranslateBnEnButton
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalJournalPalette
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.fontForText
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionCaptureSheet(
    session: FieldSession,
    savedPeople: List<String>,
    onCopyMedia: suspend (Uri, Boolean) -> Result<String>,
    onToggleReminder: (session: FieldSession, enabled: Boolean) -> Unit,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: (FieldSession) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val palette = LocalJournalPalette.current
    val s = LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var isCompleted by remember(session.id) { mutableStateOf(session.isCompleted) }
    var reminderEnabled by remember(session.id) { mutableStateOf(session.reminderEnabled) }
    var notes by remember(session.id) { mutableStateOf(session.notes) }
    var areaVillage by remember(session.id) { mutableStateOf(session.areaVillage) }
    var personMet by remember(session.id) { mutableStateOf(session.personMet) }
    var keyObservation by remember(session.id) { mutableStateOf(session.keyObservation) }
    var actionItem by remember(session.id) { mutableStateOf(session.actionItem) }
    var photoPaths by remember(session.id) { mutableStateOf(session.photoPaths) }
    var videoPaths by remember(session.id) { mutableStateOf(session.videoPaths) }
    var locationName by remember(session.id) { mutableStateOf(session.locationName) }
    var latitude by remember(session.id) { mutableStateOf(session.latitude) }
    var longitude by remember(session.id) { mutableStateOf(session.longitude) }
    var people by remember(session.id) { mutableStateOf(session.people) }
    var expenseText by remember(session.id) {
        mutableStateOf(if (session.expenseBdt > 0.0) {
            if (session.expenseBdt % 1.0 == 0.0) session.expenseBdt.toInt().toString()
            else session.expenseBdt.toString()
        } else "")
    }
    var expenseNote by remember(session.id) { mutableStateOf(session.expenseNote) }
    var speechLangBangla by remember { mutableStateOf(s.isBangla) }
    var showStructured by remember(session.id) { mutableStateOf(session.isFieldFocused || session.hasStructuredData) }
    var isFetchingGps by remember { mutableStateOf(false) }
    var showMapPicker by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var zoomedPhoto by remember { mutableStateOf<String?>(null) }
    var playingVideo by remember { mutableStateOf<String?>(null) }

    fun fetchGpsNow() {
        isFetchingGps = true
        scope.launch {
            LocationHelper.getLastKnownLocation(context)
                .onSuccess { loc ->
                    latitude = loc.latitude
                    longitude = loc.longitude
                    locationName = loc.placeName
                }
                .onFailure { err ->
                    onShowMessage(err.localizedMessage ?: s.waitingForGps)
                }
            isFetchingGps = false
        }
    }

    val locationPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val ok = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (ok) fetchGpsNow() else onShowMessage(s.locationDeniedMsg)
    }

    val notificationPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            reminderEnabled = true
            onToggleReminder(session, true)
        } else {
            onShowMessage(if (s.isBangla) "রিমাইন্ডারের জন্য নোটিফিকেশন অনুমতি প্রয়োজন।" else "Notification permission is needed for reminders.")
        }
    }

    val speechLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val matches = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()?.trim()
            if (!spoken.isNullOrBlank()) {
                notes = if (notes.isBlank()) spoken else "$notes\n$spoken"
            }
        }
    }

    fun launchSpeechToText() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (speechLangBangla) "bn-BD" else "en-US")
            putExtra(
                RecognizerIntent.EXTRA_PROMPT,
                if (speechLangBangla) "বাংলা বা ইংরেজিতে বলুন…" else "Speak field notes…"
            )
        }
        try {
            speechLauncher.launch(intent)
        } catch (_: Exception) {
            onShowMessage(if (s.isBangla) "এই ডিভাইসে ভয়েস-টু-টেক্সট পাওয়া যায়নি।" else "Voice-to-text is not available on this device.")
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchSpeechToText()
        else onShowMessage(if (s.isBangla) "মাইক্রোফোন অনুমতি দেওয়া হয়নি।" else "Microphone permission denied.")
    }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(10)
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val added = uris.mapNotNull { onCopyMedia(it, false).getOrNull() }
                if (added.isNotEmpty()) photoPaths = photoPaths + added
            }
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(5)
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val added = uris.mapNotNull { onCopyMedia(it, true).getOrNull() }
                if (added.isNotEmpty()) videoPaths = videoPaths + added
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { saved ->
        val uri = pendingCameraUri
        if (saved && uri != null) {
            scope.launch {
                onCopyMedia(uri, false).onSuccess { path ->
                    photoPaths = photoPaths + path
                }
            }
        }
        pendingCameraUri = null
    }

    fun launchCamera() {
        try {
            val dir = File(context.cacheDir, "camera_captures").apply { mkdirs() }
            val file = File(dir, "lfe_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            pendingCameraUri = uri
            cameraLauncher.launch(uri)
        } catch (e: Exception) {
            onShowMessage(e.localizedMessage ?: "Camera unavailable")
        }
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchCamera()
        else onShowMessage(if (s.isBangla) "ক্যামেরা অনুমতি দেওয়া হয়নি।" else "Camera permission denied.")
    }

    fun buildUpdatedSession(): FieldSession {
        val parsedExpense = expenseText.replace(",", "").trim().toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
        return session.copy(
            isCompleted = isCompleted,
            completedAt = if (isCompleted) (session.completedAt ?: System.currentTimeMillis()) else null,
            notes = notes,
            areaVillage = areaVillage,
            personMet = personMet,
            keyObservation = keyObservation,
            actionItem = actionItem,
            photoPaths = photoPaths,
            videoPaths = videoPaths,
            locationName = locationName,
            latitude = latitude,
            longitude = longitude,
            people = people,
            expenseBdt = parsedExpense,
            expenseNote = expenseNote,
            reminderEnabled = reminderEnabled
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "DAY ${session.dayNumber} • ${session.timeRangeLabel}",
                        fontFamily = InterFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.accent
                    )
                    Text(
                        text = session.title,
                        fontFamily = fontForText(session.title, LoraFontFamily),
                        fontSize = 21.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = session.dayLabel,
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = s.close)
                }
            }

            // Completion + Reminder quick strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isCompleted) palette.positive.copy(alpha = 0.14f) else palette.subtleSurface)
                        .border(
                            1.dp,
                            if (isCompleted) palette.positive.copy(alpha = 0.5f) else palette.hairline,
                            RoundedCornerShape(10.dp)
                        )
                        .clickable {
                            isCompleted = !isCompleted
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                        .padding(horizontal = 12.dp)
                        .testTag("session_complete_toggle"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (isCompleted) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (isCompleted) palette.positive else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (isCompleted) s.fieldCompleted else s.fieldMarkComplete,
                        fontFamily = s.uiFont(InterFontFamily),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isCompleted) palette.positive else MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(
                    modifier = Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.subtleSurface)
                        .border(1.dp, palette.hairline, RoundedCornerShape(10.dp))
                        .padding(start = 10.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (reminderEnabled) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsOff,
                        contentDescription = s.fieldReminderLabel,
                        tint = if (reminderEnabled) palette.accent else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Switch(
                        checked = reminderEnabled,
                        onCheckedChange = { want ->
                            if (want && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                            ) {
                                notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                reminderEnabled = want
                                onToggleReminder(session, want)
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = palette.accent
                        ),
                        modifier = Modifier.testTag("session_reminder_switch")
                    )
                }
            }

            // Field Notes + Voice-to-Text (Bangla/English)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = s.fieldNotesLabel,
                        fontFamily = s.uiFont(InterFontFamily),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TranslateBnEnButton(
                            textProvider = { notes },
                            onTranslated = { translated, _, toLang ->
                                notes = translated
                                onShowMessage("${s.translateReplacedMsg} ${if (toLang == "bn") s.langBanglaLabel else s.langEnglishLabel}")
                            },
                            onError = onShowMessage
                        )
                        Box(
                            modifier = Modifier
                                .height(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.subtleSurface)
                                .border(1.dp, palette.hairline, RoundedCornerShape(8.dp))
                                .clickable { speechLangBangla = !speechLangBangla }
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (speechLangBangla) "বাংলা" else "EN",
                                fontFamily = if (speechLangBangla) s.uiFont(InterFontFamily) else InterFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.accent
                            )
                        }
                        IconButton(
                            onClick = {
                                if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                                    launchSpeechToText()
                                } else {
                                    micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(palette.accentSoft)
                                .testTag("session_voice_to_text_button")
                        ) {
                            Icon(Icons.Outlined.Mic, contentDescription = s.voiceToText, tint = palette.accent, modifier = Modifier.size(20.dp))
                        }
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    placeholder = { Text(s.fieldNotesHint, fontFamily = s.uiFont(InterFontFamily), fontSize = 13.sp) },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.hairline
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("session_notes_input")
                )
                LinkPreviewChips(text = notes)

                val smartAnalysis = remember(notes, keyObservation, savedPeople) {
                    SmartJournalParser.analyze(
                        rawText = listOf(notes, keyObservation).filter { it.isNotBlank() }.joinToString("\n"),
                        savedPeople = savedPeople
                    )
                }
                SmartInsightsStrip(
                    analysis = smartAnalysis,
                    existingPeople = people,
                    onAddPerson = { name -> if (people.none { it.equals(name, ignoreCase = true) }) people = people + name },
                    onApplyPlace = { place ->
                        if (areaVillage.isBlank()) areaVillage = place
                        else if (locationName.isNullOrBlank()) locationName = place
                    },
                    onAddExpense = { exp ->
                        val prevAmt = expenseText.replace(",", "").toDoubleOrNull() ?: 0.0
                        val nextAmt = prevAmt + exp.amountBdt
                        expenseText = if (nextAmt % 1.0 == 0.0) nextAmt.toInt().toString() else nextAmt.toString()
                        expenseNote = if (expenseNote.isBlank()) exp.note else "$expenseNote, ${exp.note}"
                        onShowMessage("Added ৳${PdfBookExporter.formatBdt(exp.amountBdt)} (${exp.note})")
                    }
                )
            }

            // Structured quick fields (Area/Village, Person Met, Key Observation, Action Item)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showStructured = !showStructured }
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = s.fieldQuickFieldsTitle,
                        fontFamily = s.uiFont(InterFontFamily),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.accent
                    )
                    Text(
                        text = if (showStructured) "−" else "+",
                        fontFamily = InterFontFamily,
                        fontSize = 16.sp,
                        color = palette.accent
                    )
                }

                if (showStructured) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = areaVillage,
                            onValueChange = { areaVillage = it },
                            label = { Text(s.fieldAreaVillage, fontSize = 11.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = palette.accent, unfocusedBorderColor = palette.hairline),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = personMet,
                            onValueChange = { personMet = it },
                            label = { Text(s.fieldPersonMet, fontSize = 11.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = palette.accent, unfocusedBorderColor = palette.hairline),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = keyObservation,
                        onValueChange = { keyObservation = it },
                        label = { Text(s.fieldKeyObservation, fontSize = 11.sp) },
                        maxLines = 3,
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = palette.accent, unfocusedBorderColor = palette.hairline),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = actionItem,
                        onValueChange = { actionItem = it },
                        label = { Text(s.fieldActionItem, fontSize = 11.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = palette.accent, unfocusedBorderColor = palette.hairline),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            HorizontalDivider(thickness = 1.dp, color = palette.hairline)

            // GPS Location Auto-Tag & Map Pick
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = s.placeNameLabel,
                    fontFamily = s.uiFont(InterFontFamily),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!locationName.isNullOrBlank() || (latitude != null && longitude != null)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.subtleSurface)
                            .border(1.dp, palette.hairline, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = locationName ?: LocationHelper.formatCoords(latitude ?: 0.0, longitude ?: 0.0),
                                fontFamily = fontForText(locationName.orEmpty(), InterFontFamily),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                            if (latitude != null && longitude != null) {
                                Text(
                                    text = LocationHelper.formatCoords(latitude!!, longitude!!),
                                    fontFamily = InterFontFamily,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(onClick = { locationName = null; latitude = null; longitude = null }) {
                            Icon(Icons.Outlined.Close, contentDescription = s.clear, modifier = Modifier.size(16.dp))
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                            val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                            if (fine || coarse) fetchGpsNow()
                            else locationPermLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        if (isFetchingGps) {
                            CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp, color = palette.accent)
                        } else {
                            Icon(Icons.Outlined.MyLocation, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(s.useCurrentGps, fontSize = 12.sp, color = palette.accent)
                    }
                    OutlinedButton(
                        onClick = { showMapPicker = true },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Outlined.Map, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(s.searchPlaceHint, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }

            // Photos & Videos attachments
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${s.photosLabel} & ${s.videosLabel}",
                    fontFamily = s.uiFont(InterFontFamily),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                                launchCamera()
                            } else {
                                cameraPermLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(s.fieldCamera, fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(s.photosLabel, fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = { videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Outlined.Videocam, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(s.videosLabel, fontSize = 12.sp)
                    }
                }

                if (photoPaths.isNotEmpty() || videoPaths.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        photoPaths.forEach { path ->
                            Box(
                                modifier = Modifier
                                    .size(76.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, palette.hairline, RoundedCornerShape(10.dp))
                                    .clickable { zoomedPhoto = path }
                            ) {
                                LocalPhotoImage(path, session.title, Modifier.fillMaxSize())
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(2.dp)
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.65f))
                                        .clickable { photoPaths = photoPaths.filterNot { it == path } },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Outlined.Close, contentDescription = s.delete, tint = Color.White, modifier = Modifier.size(13.dp))
                                }
                            }
                        }
                        videoPaths.forEach { path ->
                            Box(
                                modifier = Modifier
                                    .size(76.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF14171D))
                                    .border(1.dp, palette.hairline, RoundedCornerShape(10.dp))
                                    .clickable { playingVideo = path },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Outlined.PlayCircleOutline, contentDescription = s.videosLabel, tint = Color.White, modifier = Modifier.size(28.dp))
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(2.dp)
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.65f))
                                        .clickable { videoPaths = videoPaths.filterNot { it == path } },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Outlined.Close, contentDescription = s.delete, tint = Color.White, modifier = Modifier.size(13.dp))
                                }
                            }
                        }
                    }
                }
            }

            // Quick Expense (BDT ৳)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = expenseText,
                    onValueChange = { expenseText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text(s.amountBdtLabel, fontSize = 11.sp) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = palette.accent, unfocusedBorderColor = palette.hairline),
                    modifier = Modifier.weight(0.9f)
                )
                OutlinedTextField(
                    value = expenseNote,
                    onValueChange = { expenseNote = it },
                    label = { Text(s.expenseNoteLabel, fontSize = 11.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = palette.accent, unfocusedBorderColor = palette.hairline),
                    modifier = Modifier.weight(1.3f)
                )
            }

            // Friends / People tagging
            PeopleTagsInput(
                people = people,
                suggestions = savedPeople,
                onAddPerson = { name -> people = (people + name).distinct() },
                onRemovePerson = { name -> people = people.filterNot { it == name } }
            )

            // Save button
            Button(
                onClick = { onSave(buildUpdatedSession()) },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("session_save_button")
            ) {
                Text(s.save, fontFamily = s.uiFont(InterFontFamily), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            }
        }
    }

    if (showMapPicker) {
        LocationPickerDialog(
            initialName = locationName,
            initialLat = latitude ?: 23.8103,
            initialLon = longitude ?: 90.4125,
            onDismiss = { showMapPicker = false },
            onConfirm = { name, lat, lon ->
                locationName = name
                latitude = lat
                longitude = lon
                showMapPicker = false
            }
        )
    }

    zoomedPhoto?.let { path ->
        FullScreenPhotoViewer(photoPath = path, caption = session.title, onDismiss = { zoomedPhoto = null })
    }

    playingVideo?.let { path ->
        FullScreenVideoDialog(videoPath = path, caption = session.title, onDismiss = { playingVideo = null })
    }
}
