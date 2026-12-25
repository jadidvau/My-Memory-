package com.example.ui.screens.media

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.VideoCall
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.MediaItem
import com.example.data.model.Notebook
import com.example.ui.components.DateFormatters
import com.example.ui.components.FullScreenVideoDialog
import com.example.ui.components.LocalPhotoImage
import com.example.ui.components.PeoplePillsRow
import com.example.ui.components.PeopleTagsInput
import com.example.ui.components.formatBytes
import com.example.ui.components.formatDuration
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalJournalPalette
import com.example.ui.theme.LoraFontFamily

@Composable
fun VideosTimelineScreen(
    videos: List<MediaItem>,
    notebooks: List<Notebook>,
    isImporting: Boolean,
    onImportVideos: (List<Uri>) -> Unit,
    onUpdateVideoMeta: (item: MediaItem, caption: String, locationName: String?, notebookId: String?, people: List<String>) -> Unit,
    onDeleteVideo: (MediaItem) -> Unit,
    savedPeople: List<String> = emptyList()
) {
    val palette = LocalJournalPalette.current
    val s = LocalAppStrings.current

    var activeVideo by remember { mutableStateOf<MediaItem?>(null) }
    var editingVideo by remember { mutableStateOf<MediaItem?>(null) }
    var deletingVideo by remember { mutableStateOf<MediaItem?>(null) }

    val multiVideoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10)
    ) { uris ->
        if (uris.isNotEmpty()) onImportVideos(uris)
    }

    val grouped = remember(videos) {
        videos.groupBy { DateFormatters.timelineGroupLabel(it.takenAt) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = s.videosTitle,
                    fontFamily = s.uiFont(LoraFontFamily),
                    fontSize = 28.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (videos.isNotEmpty()) {
                    Text(
                        text = "${videos.size} ${s.savedOffline}",
                        fontFamily = s.uiFont(InterFontFamily),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Button(
                onClick = {
                    multiVideoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = MaterialTheme.colorScheme.onPrimary),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier.height(48.dp).testTag("add_videos_button")
            ) {
                Icon(Icons.Outlined.VideoCall, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(s.add, fontFamily = s.uiFont(InterFontFamily), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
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

        if (videos.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(36.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.VideoLibrary,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = s.noVideosTitle,
                        fontFamily = s.uiFont(LoraFontFamily),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = s.noVideosBody,
                        fontFamily = s.uiFont(InterFontFamily),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 20.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = {
                            multiVideoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = MaterialTheme.colorScheme.onPrimary),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(s.importVideos, fontFamily = s.uiFont(InterFontFamily), fontWeight = FontWeight.SemiBold)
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
                    item(key = "vgroup_$label") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = label,
                                fontFamily = LoraFontFamily,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            groupItems.forEach { video ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.surface)
                                        .border(1.dp, palette.hairline, RoundedCornerShape(12.dp))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(16f / 9f)
                                            .background(Color(0xFF0E1014))
                                            .clickable { activeVideo = video }
                                    ) {
                                        if (!video.thumbnailPath.isNullOrBlank()) {
                                            LocalPhotoImage(
                                                filePath = video.thumbnailPath,
                                                contentDescription = video.caption.ifBlank { "Video thumbnail" },
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(Color.Black.copy(alpha = 0.2f))
                                        )
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.Center)
                                                .size(50.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.68f))
                                                .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Play video", tint = Color.White, modifier = Modifier.size(28.dp))
                                        }
                                        if (video.durationMs > 0L) {
                                            Text(
                                                text = formatDuration(video.durationMs),
                                                color = Color.White,
                                                fontFamily = InterFontFamily,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium,
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .padding(10.dp)
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(Color.Black.copy(alpha = 0.72f))
                                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = video.caption.ifBlank { DateFormatters.shortDate(video.takenAt) },
                                                fontFamily = LoraFontFamily,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = buildString {
                                                    append(DateFormatters.time(video.takenAt))
                                                    if (video.sizeBytes > 0L) append(" • ${formatBytes(video.sizeBytes)}")
                                                    if (!video.locationName.isNullOrBlank()) append(" • ${video.locationName}")
                                                },
                                                fontFamily = InterFontFamily,
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            PeoplePillsRow(video.people, modifier = Modifier.padding(top = 4.dp))
                                        }
                                        IconButton(onClick = { editingVideo = video }) {
                                            Icon(Icons.Outlined.Edit, contentDescription = "Edit video details", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
                                        }
                                        IconButton(onClick = { deletingVideo = video }) {
                                            Icon(Icons.Outlined.Delete, contentDescription = "Delete video", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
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

    activeVideo?.let { video ->
        FullScreenVideoDialog(
            videoPath = video.filePath,
            caption = video.caption.ifBlank { DateFormatters.shortDate(video.takenAt) },
            onDismiss = { activeVideo = null }
        )
    }

    editingVideo?.let { item ->
        var caption by remember(item) { mutableStateOf(item.caption) }
        var locName by remember(item) { mutableStateOf(item.locationName ?: "") }
        var selectedNbId by remember(item) { mutableStateOf(item.notebookId) }
        var people by remember(item) { mutableStateOf(item.people) }

        AlertDialog(
            onDismissRequest = { editingVideo = null },
            title = { Text(s.videoDetails, fontFamily = s.uiFont(LoraFontFamily)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = caption,
                        onValueChange = { caption = it },
                        label = { Text("Title / Caption") },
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
                    onUpdateVideoMeta(item, caption, locName, selectedNbId, people)
                    editingVideo = null
                }) { Text(s.save, color = palette.accent) }
            },
            dismissButton = {
                TextButton(onClick = { editingVideo = null }) { Text("Cancel") }
            }
        )
    }

    deletingVideo?.let { item ->
        AlertDialog(
            onDismissRequest = { deletingVideo = null },
            title = { Text("Delete Video?", fontFamily = LoraFontFamily) },
            text = { Text("This permanently deletes the saved offline copy from Perfect Memory.", fontFamily = InterFontFamily) },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteVideo(item)
                    deletingVideo = null
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deletingVideo = null }) { Text("Cancel") }
            }
        )
    }
}
