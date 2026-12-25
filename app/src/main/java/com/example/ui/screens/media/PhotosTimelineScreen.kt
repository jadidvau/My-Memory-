package com.example.ui.screens.media

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.data.model.MediaItem
import com.example.data.model.Notebook
import com.example.ui.components.DateFormatters
import com.example.ui.components.FullScreenPhotoPagerViewer
import com.example.ui.components.LocalPhotoImage
import com.example.ui.components.PeopleTagsInput
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalJournalPalette
import com.example.ui.theme.LoraFontFamily
import java.io.File

@Composable
fun PhotosTimelineScreen(
    photos: List<MediaItem>,
    notebooks: List<Notebook>,
    isImporting: Boolean,
    onImportPhotos: (List<Uri>) -> Unit,
    onUpdatePhotoMeta: (item: MediaItem, caption: String, locationName: String?, notebookId: String?, people: List<String>) -> Unit,
    onDeletePhoto: (MediaItem) -> Unit,
    onShowMessage: (String) -> Unit,
    savedPeople: List<String> = emptyList(),
    onOpenCalendar: () -> Unit = {}
) {
    val context = LocalContext.current
    val palette = LocalJournalPalette.current
    val s = LocalAppStrings.current

    var viewerIndex by remember { mutableStateOf<Int?>(null) }
    var editingPhoto by remember { mutableStateOf<MediaItem?>(null) }
    var deletingPhoto by remember { mutableStateOf<MediaItem?>(null) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }

    val multiPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 25)
    ) { uris ->
        if (uris.isNotEmpty()) onImportPhotos(uris)
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { ok ->
        val file = pendingCameraFile
        if (ok && file != null && file.exists()) {
            onImportPhotos(listOf(Uri.fromFile(file)))
        }
        pendingCameraFile = null
    }

    fun openCamera() {
        try {
            val dir = File(context.cacheDir, "camera_captures").apply { mkdirs() }
            val file = File(dir, "cam_${System.currentTimeMillis()}.jpg")
            pendingCameraFile = file
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            cameraLauncher.launch(uri)
        } catch (_: Exception) {
            onShowMessage("Camera unavailable.")
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) openCamera() else onShowMessage("Camera permission denied.")
    }

    val grouped = remember(photos) {
        photos.groupBy { DateFormatters.timelineGroupLabel(it.takenAt) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        // Editorial Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = s.photosTitle,
                    fontFamily = s.uiFont(LoraFontFamily),
                    fontSize = 28.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (photos.isNotEmpty()) {
                    Text(
                        text = "${photos.size} ${s.savedOffline}",
                        fontFamily = s.uiFont(InterFontFamily),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onOpenCalendar, modifier = Modifier.testTag("photos_calendar_button")) {
                    Icon(Icons.Outlined.CalendarMonth, contentDescription = s.calendarTitle, tint = MaterialTheme.colorScheme.onSurface)
                }
                IconButton(
                    onClick = {
                        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                        if (granted) openCamera() else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    }
                ) {
                    Icon(Icons.Outlined.CameraAlt, contentDescription = "Take photo", tint = MaterialTheme.colorScheme.onSurface)
                }
                Button(
                    onClick = {
                        multiPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = MaterialTheme.colorScheme.onPrimary),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier.height(48.dp).testTag("add_photos_button")
                ) {
                    Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(s.add, fontFamily = s.uiFont(InterFontFamily), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = palette.hairline)

        if (isImporting) {
            LinearProgressIndicator(
                color = palette.accent,
                trackColor = palette.accentSoft,
                modifier = Modifier.fillMaxWidth().height(2.dp)
            )
        }

        if (photos.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(36.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PhotoLibrary,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = s.noPhotosTitle,
                        fontFamily = s.uiFont(LoraFontFamily),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = s.noPhotosBody,
                        fontFamily = s.uiFont(InterFontFamily),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 20.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = {
                            multiPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = MaterialTheme.colorScheme.onPrimary),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(s.importPhotos, fontFamily = s.uiFont(InterFontFamily), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                grouped.forEach { (label, groupItems) ->
                    item(key = "header_$label") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = label,
                                    fontFamily = LoraFontFamily,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = "${groupItems.size}",
                                    fontFamily = InterFontFamily,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            groupItems.chunked(3).forEach { row ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    row.forEach { photo ->
                                        val globalIdx = photos.indexOf(photo)
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .border(0.75.dp, palette.hairline, RoundedCornerShape(8.dp))
                                                .clickable { viewerIndex = globalIdx }
                                        ) {
                                            LocalPhotoImage(
                                                filePath = photo.filePath,
                                                contentDescription = photo.caption.ifBlank { DateFormatters.shortDate(photo.takenAt) },
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }
                                    repeat(3 - row.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    viewerIndex?.let { idx ->
        FullScreenPhotoPagerViewer(
            photos = photos,
            initialIndex = idx,
            onDismiss = { viewerIndex = null },
            onEditMeta = { editingPhoto = it },
            onDelete = { deletingPhoto = it }
        )
    }

    editingPhoto?.let { item ->
        var caption by remember(item) { mutableStateOf(item.caption) }
        var locName by remember(item) { mutableStateOf(item.locationName ?: "") }
        var selectedNbId by remember(item) { mutableStateOf(item.notebookId) }
        var people by remember(item) { mutableStateOf(item.people) }

        AlertDialog(
            onDismissRequest = { editingPhoto = null },
            title = { Text(s.photoDetails, fontFamily = s.uiFont(LoraFontFamily)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = DateFormatters.fullDate(item.takenAt),
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = caption,
                        onValueChange = { caption = it },
                        label = { Text("Caption") },
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = palette.accent, unfocusedBorderColor = palette.hairline),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = locName,
                        onValueChange = { locName = it },
                        label = { Text("Location (optional)") },
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = palette.accent, unfocusedBorderColor = palette.hairline),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (notebooks.isNotEmpty()) {
                        Text("Link to notebook", fontFamily = InterFontFamily, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            notebooks.take(3).forEach { nb ->
                                val active = selectedNbId == nb.id
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (active) palette.accentSoft else MaterialTheme.colorScheme.surfaceVariant)
                                        .border(1.dp, if (active) palette.accent else palette.hairline, RoundedCornerShape(8.dp))
                                        .clickable { selectedNbId = if (active) null else nb.id }
                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    Text(nb.title, fontSize = 11.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                    PeopleTagsInput(
                        people = people,
                        suggestions = savedPeople,
                        onAddPerson = { name -> if (people.none { it.equals(name, ignoreCase = true) }) people = people + name },
                        onRemovePerson = { name -> people = people - name }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdatePhotoMeta(item, caption, locName, selectedNbId, people)
                    editingPhoto = null
                }) { Text(s.save, color = palette.accent) }
            },
            dismissButton = {
                TextButton(onClick = { editingPhoto = null }) { Text("Cancel") }
            }
        )
    }

    deletingPhoto?.let { item ->
        AlertDialog(
            onDismissRequest = { deletingPhoto = null },
            title = { Text("Delete Photo?", fontFamily = LoraFontFamily) },
            text = { Text("This permanently deletes the saved offline copy from Perfect Memory.", fontFamily = InterFontFamily) },
            confirmButton = {
                TextButton(onClick = {
                    onDeletePhoto(item)
                    deletingPhoto = null
                    viewerIndex = null
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deletingPhoto = null }) { Text("Cancel") }
            }
        )
    }
}
