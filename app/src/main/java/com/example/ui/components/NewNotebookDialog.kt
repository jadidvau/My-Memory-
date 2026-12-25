package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.Notebook
import com.example.data.model.NotebookIconType
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalJournalPalette
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.NotebookCoverPalettes

@Composable
fun NewNotebookDialog(
    initialNotebook: Notebook? = null,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onSave: (title: String, subtitle: String, coverHex: String, iconName: String) -> Unit
) {
    val palette = LocalJournalPalette.current
    var title by remember { mutableStateOf(initialNotebook?.title ?: "") }
    var subtitle by remember { mutableStateOf(initialNotebook?.subtitle ?: "") }
    var selectedHex by remember { mutableStateOf(initialNotebook?.coverHex ?: NotebookCoverPalettes.first().coverHex) }
    var selectedIcon by remember { mutableStateOf(initialNotebook?.iconName ?: NotebookIconType.BOOK.name) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .border(1.dp, palette.hairline, RoundedCornerShape(16.dp))
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (initialNotebook == null) "New Notebook" else "Edit Notebook",
                        fontFamily = LoraFontFamily,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    HardcoverNotebookCard(
                        notebook = Notebook(
                            id = "preview",
                            title = title.ifBlank { "Title" },
                            subtitle = subtitle,
                            coverHex = selectedHex,
                            iconName = selectedIcon,
                            createdAt = 0L,
                            entryCount = initialNotebook?.entryCount ?: 0
                        ),
                        onClick = {},
                        modifier = Modifier.width(152.dp)
                    )
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.hairline
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("notebook_title_input")
                )

                OutlinedTextField(
                    value = subtitle,
                    onValueChange = { subtitle = it },
                    label = { Text("Subtitle (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.hairline
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("notebook_subtitle_input")
                )

                Text("COVER", fontFamily = InterFontFamily, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 1.sp)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    NotebookCoverPalettes.forEach { swatch ->
                        val selected = swatch.coverHex.equals(selectedHex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(swatch.coverColor)
                                .border(if (selected) 2.dp else 1.dp, if (selected) palette.accent else palette.hairline, CircleShape)
                                .clickable { selectedHex = swatch.coverHex },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(Icons.Rounded.Check, contentDescription = swatch.label, tint = swatch.foilColor, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                Text("ICON", fontFamily = InterFontFamily, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 1.sp)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NotebookIconType.entries.forEach { iconType ->
                        val selected = selectedIcon.equals(iconType.name, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) palette.accentSoft else Color.Transparent)
                                .border(1.dp, if (selected) palette.accent else palette.hairline, RoundedCornerShape(10.dp))
                                .clickable { selectedIcon = iconType.name },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(iconType.icon, contentDescription = iconType.label, tint = if (selected) palette.accent else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (onDelete != null) {
                        TextButton(onClick = onDelete, modifier = Modifier.height(48.dp)) {
                            Text("Delete", color = MaterialTheme.colorScheme.error, fontFamily = InterFontFamily)
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Button(
                        onClick = {
                            if (title.isNotBlank()) {
                                onSave(title.trim(), subtitle.trim(), selectedHex, selectedIcon)
                            }
                        },
                        enabled = title.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = MaterialTheme.colorScheme.onPrimary),
                        modifier = Modifier.height(48.dp).testTag("save_notebook_button")
                    ) {
                        Text(if (initialNotebook == null) "Create" else "Save", fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
