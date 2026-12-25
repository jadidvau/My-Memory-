package com.example.ui.screens.shelf

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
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
import com.example.data.model.MemoryEntry
import com.example.data.model.Notebook
import com.example.ui.components.DateFormatters
import com.example.ui.components.HardcoverNotebookCard
import com.example.ui.components.NewNotebookDialog
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalJournalPalette
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.fontForText

@Composable
fun ShelfScreen(
    notebooks: List<Notebook>,
    filteredEntries: List<MemoryEntry>,
    searchQuery: String,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onSearchChange: (String) -> Unit,
    onOpenNotebook: (String) -> Unit,
    onOpenMemory: (notebookId: String, entryId: String) -> Unit,
    onSaveNotebook: (title: String, subtitle: String, coverHex: String, iconName: String, existingId: String?) -> Unit,
    onDeleteNotebook: (String) -> Unit
) {
    val palette = LocalJournalPalette.current
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingNotebook by remember { mutableStateOf<Notebook?>(null) }
    var deletingNotebook by remember { mutableStateOf<Notebook?>(null) }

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
            Column {
                Text(
                    text = "Perfect Memory",
                    fontFamily = LoraFontFamily,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = if (notebooks.isEmpty()) "Your private journal shelf"
                    else "${notebooks.size} ${if (notebooks.size == 1) "notebook" else "notebooks"}",
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onToggleTheme,
                modifier = Modifier.testTag("theme_toggle_button")
            ) {
                Icon(
                    imageVector = if (isDarkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                    contentDescription = "Toggle theme",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        HorizontalDivider(thickness = 1.dp, color = palette.hairline)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Show search only when user actually has notebooks
            if (notebooks.isNotEmpty()) {
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        placeholder = { Text("Search entries, tags, places…", fontSize = 13.sp) },
                        leadingIcon = {
                            Icon(Icons.Outlined.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchChange("") }) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Clear search", modifier = Modifier.size(18.dp))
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

            // Search results
            item {
                AnimatedVisibility(visible = searchQuery.isNotBlank()) {
                    Column(
                        modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (filteredEntries.isEmpty()) {
                            Text(
                                text = "No matching entries found.",
                                fontFamily = InterFontFamily,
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
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            text = DateFormatters.shortDate(entry.createdAt),
                                            fontFamily = InterFontFamily,
                                            fontSize = 10.sp,
                                            color = palette.accent
                                        )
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
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (notebooks.isEmpty()) {
                // Clean, calm empty state — ONLY the "+ New Notebook" creator card and subtle prompt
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
                            onClick = { showCreateDialog = true },
                            modifier = Modifier.fillMaxWidth(0.56f).testTag("new_notebook_card")
                        )
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "A quiet shelf",
                                fontFamily = LoraFontFamily,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Create your first notebook to begin writing offline.",
                                fontFamily = InterFontFamily,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                val slots: List<Notebook?> = notebooks + listOf(null)
                val rows = slots.chunked(2)

                items(rows) { pair ->
                    Row(
                        modifier = Modifier
                            .widthIn(max = 680.dp)
                            .fillMaxWidth(),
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
                                    onClick = { showCreateDialog = true },
                                    modifier = Modifier.weight(1f).testTag("new_notebook_card")
                                )
                            }
                        }
                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        NewNotebookDialog(
            onDismiss = { showCreateDialog = false },
            onSave = { title, subtitle, hex, icon ->
                onSaveNotebook(title, subtitle, hex, icon, null)
                showCreateDialog = false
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
            title = { Text("Delete Notebook?", fontFamily = LoraFontFamily) },
            text = { Text("Delete \"${nb.title}\" and all entries inside it?", fontFamily = InterFontFamily) },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteNotebook(nb.id)
                    deletingNotebook = null
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deletingNotebook = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun NewNotebookCreatorCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalJournalPalette.current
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
            Icon(
                imageVector = Icons.Outlined.Add,
                contentDescription = "New notebook",
                tint = palette.accent,
                modifier = Modifier.size(28.dp)
            )
            Text(
                text = "New Notebook",
                fontFamily = LoraFontFamily,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
