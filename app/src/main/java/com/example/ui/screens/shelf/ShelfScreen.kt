package com.example.ui.screens.shelf

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.CornerRadius
import com.example.data.model.MemoryEntry
import com.example.data.model.Notebook
import com.example.data.model.moodById
import com.example.ui.components.DateFormatters
import com.example.ui.components.HardcoverNotebookCard
import com.example.ui.components.MemoryPhotoImage
import com.example.ui.components.NewNotebookDialog
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalJournalPalette
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.fontForText

@Composable
fun ShelfScreen(
    notebooks: List<Notebook>,
    filteredEntries: List<MemoryEntry>,
    throwbackEntry: MemoryEntry?,
    searchQuery: String,
    activeFilterTag: String?,
    availableTags: List<String>,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onSearchChange: (String) -> Unit,
    onTagClick: (String?) -> Unit,
    onOpenNotebook: (String) -> Unit,
    onOpenMemory: (notebookId: String, entryId: String) -> Unit,
    onCreateNotebook: (title: String, subtitle: String, coverHex: String, iconName: String) -> Unit
) {
    val journalPalette = LocalJournalPalette.current
    var showNewNotebookDialog by remember { mutableStateOf(false) }
    val isFiltering = searchQuery.isNotBlank() || activeFilterTag != null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = if (journalPalette.isDark) {
                        listOf(Color(0xFF0A1320), MaterialTheme.colorScheme.background, Color(0xFF09111D))
                    } else {
                        listOf(Color(0xFFFAF5EA), MaterialTheme.colorScheme.background, Color(0xFFEDE3D1))
                    }
                )
            )
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Masthead Header
            item {
                Row(
                    modifier = Modifier
                        .widthIn(max = 720.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(journalPalette.goldAccent)
                            )
                            Text(
                                text = "PERSONAL ARCHIVE",
                                fontFamily = InterFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 1.6.sp,
                                color = journalPalette.goldAccent
                            )
                        }
                        Text(
                            text = "Perfect Memory",
                            fontFamily = LoraFontFamily,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Campus chapters & wanderlust kept offline",
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    IconButton(
                        onClick = onToggleTheme,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface)
                            .border(1.dp, journalPalette.goldAccent.copy(alpha = 0.3f), CircleShape)
                            .testTag("theme_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = if (isDarkTheme) "Switch to Warm Ivory theme" else "Switch to Midnight Navy theme",
                            tint = journalPalette.goldAccent,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }

            // On This Day / Smart Throwback Card
            if (throwbackEntry != null && !isFiltering) {
                item {
                    ThrowbackCard(
                        entry = throwbackEntry,
                        onClick = { onOpenMemory(throwbackEntry.notebookId, throwbackEntry.id) },
                        modifier = Modifier.widthIn(max = 720.dp)
                    )
                }
            }

            // Search & Filter Bar
            item {
                Column(
                    modifier = Modifier
                        .widthIn(max = 720.dp)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        placeholder = {
                            Text(
                                text = "Search stories, tags, places, Bangla…",
                                fontFamily = InterFontFamily,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Search",
                                tint = journalPalette.goldAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchChange("") }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear search",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                            focusedBorderColor = journalPalette.goldAccent,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("shelf_search_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterTagChip(
                            label = "All",
                            selected = activeFilterTag == null,
                            onClick = { onTagClick(null) }
                        )
                        availableTags.forEach { tag ->
                            FilterTagChip(
                                label = tag,
                                selected = activeFilterTag == tag,
                                onClick = { onTagClick(tag) }
                            )
                        }
                    }
                }
            }

            // Search / Tag Filter Results
            item {
                AnimatedVisibility(
                    visible = isFiltering,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "${filteredEntries.size} matching ${if (filteredEntries.size == 1) "memory" else "memories"}",
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = journalPalette.goldAccent
                        )
                        if (filteredEntries.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "No matching pages found yet. Try another word or tag.",
                                    fontFamily = InterFontFamily,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(20.dp)
                                )
                            }
                        } else {
                            filteredEntries.forEach { entry ->
                                val nbTitle = notebooks.firstOrNull { it.id == entry.notebookId }?.title ?: "Journal"
                                SearchResultCard(
                                    entry = entry,
                                    notebookTitle = nbTitle,
                                    onClick = { onOpenMemory(entry.notebookId, entry.id) }
                                )
                            }
                        }
                    }
                }
            }

            // Bookshelf Section Heading
            item {
                Row(
                    modifier = Modifier
                        .widthIn(max = 720.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "My Shelf",
                            fontFamily = LoraFontFamily,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "${notebooks.size} hardcover ${if (notebooks.size == 1) "volume" else "volumes"}",
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = journalPalette.goldWash,
                        modifier = Modifier
                            .border(1.dp, journalPalette.goldAccent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                            .clickable { showNewNotebookDialog = true }
                            .testTag("add_notebook_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "New notebook",
                                tint = journalPalette.goldAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "New Book",
                                fontFamily = InterFontFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = journalPalette.goldAccent
                            )
                        }
                    }
                }
            }

            // Bookshelf Rows (2 volumes per shelf plank with tactile shadow rail underneath)
            val shelfSlots: List<Notebook?> = notebooks + listOf(null) // null represents "+ New Notebook" slot
            val rows = shelfSlots.chunked(2)

            items(rows) { rowItems ->
                Column(
                    modifier = Modifier
                        .widthIn(max = 720.dp)
                        .fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        rowItems.forEach { notebook ->
                            if (notebook != null) {
                                HardcoverNotebookCard(
                                    notebook = notebook,
                                    onClick = { onOpenNotebook(notebook.id) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("notebook_card_${notebook.id}")
                                )
                            } else {
                                AddNotebookShelfSlot(
                                    onClick = { showNewNotebookDialog = true },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("new_notebook_card")
                                )
                            }
                        }
                        if (rowItems.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }

                    // Tactile wooden/brass bookshelf rail under each row
                    Spacer(modifier = Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(12.dp)
                            .shadow(
                                elevation = if (journalPalette.isDark) 8.dp else 4.dp,
                                shape = RoundedCornerShape(6.dp)
                            )
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                Brush.verticalGradient(
                                    colors = if (journalPalette.isDark) {
                                        listOf(Color(0xFF283A52), Color(0xFF142133), Color(0xFF0A121D))
                                    } else {
                                        listOf(Color(0xFFCDBBA0), Color(0xFFA8906F), Color(0xFF836B4E))
                                    }
                                )
                            )
                    ) {
                        // Subtle brass trim highlight
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.5.dp)
                                .background(journalPalette.goldAccent.copy(alpha = 0.45f))
                        )
                    }
                }
            }
        }
    }

    if (showNewNotebookDialog) {
        NewNotebookDialog(
            onDismiss = { showNewNotebookDialog = false },
            onSave = { title, subtitle, hex, icon ->
                onCreateNotebook(title, subtitle, hex, icon)
                showNewNotebookDialog = false
            }
        )
    }
}

@Composable
private fun ThrowbackCard(
    entry: MemoryEntry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val journalPalette = LocalJournalPalette.current
    val mood = moodById(entry.moodId)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .shadow(if (journalPalette.isDark) 10.dp else 5.dp, RoundedCornerShape(22.dp))
            .clip(RoundedCornerShape(22.dp))
            .border(1.dp, journalPalette.goldAccent.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag("throwback_card"),
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(journalPalette.goldWash, Color.Transparent)
                    )
                )
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (entry.heroPhotoRef != null) {
                Box(
                    modifier = Modifier
                        .size(86.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(2.dp, journalPalette.polaroidFrame.copy(alpha = 0.85f), RoundedCornerShape(14.dp))
                ) {
                    MemoryPhotoImage(
                        photoRef = entry.heroPhotoRef!!,
                        contentDescription = entry.title,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(86.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(journalPalette.goldWash),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = mood.emoji, fontSize = 30.sp)
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = journalPalette.goldAccent,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "ON THIS DAY • ${DateFormatters.yearsAgoLabel(entry.createdAt).uppercase()}",
                        fontFamily = InterFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp,
                        color = journalPalette.goldAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = entry.title,
                    fontFamily = fontForText(entry.title, LoraFontFamily),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (entry.previewText.isNotBlank()) {
                    Text(
                        text = entry.previewText,
                        fontFamily = fontForText(entry.previewText, InterFontFamily),
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterTagChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val journalPalette = LocalJournalPalette.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) journalPalette.goldAccent else MaterialTheme.colorScheme.surface)
            .border(
                width = 1.dp,
                color = if (selected) journalPalette.goldAccent else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontFamily = InterFontFamily,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun SearchResultCard(
    entry: MemoryEntry,
    notebookTitle: String,
    onClick: () -> Unit
) {
    val journalPalette = LocalJournalPalette.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (entry.heroPhotoRef != null) {
                MemoryPhotoImage(
                    photoRef = entry.heroPhotoRef!!,
                    contentDescription = entry.title,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(journalPalette.goldWash),
                    contentAlignment = Alignment.Center
                ) {
                    Text(moodById(entry.moodId).emoji, fontSize = 22.sp)
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = notebookTitle.uppercase(),
                        fontFamily = InterFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = journalPalette.goldAccent
                    )
                    Text(
                        text = "• ${DateFormatters.shortDate(entry.createdAt)}",
                        fontFamily = InterFontFamily,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (entry.isFavorite) {
                        Icon(Icons.Rounded.Star, contentDescription = null, tint = journalPalette.goldAccent, modifier = Modifier.size(12.dp))
                    }
                }
                Text(
                    text = entry.title,
                    fontFamily = fontForText(entry.title, LoraFontFamily),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (entry.locationName != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(12.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = entry.locationName,
                            fontFamily = InterFontFamily,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AddNotebookShelfSlot(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val journalPalette = LocalJournalPalette.current
    Box(
        modifier = modifier
            .height(216.dp)
            .clip(RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 14.dp, bottomEnd = 14.dp))
            .background(journalPalette.goldWash.copy(alpha = 0.25f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRoundRect(
                color = journalPalette.goldAccent.copy(alpha = 0.55f),
                style = Stroke(
                    width = 1.6.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
                ),
                cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx())
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(journalPalette.goldWash)
                    .border(1.dp, journalPalette.goldAccent.copy(alpha = 0.5f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Create new notebook",
                    tint = journalPalette.goldAccent,
                    modifier = Modifier.size(26.dp)
                )
            }
            Text(
                text = "New Notebook",
                fontFamily = LoraFontFamily,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = journalPalette.goldAccent
            )
            Text(
                text = "Bind a fresh volume",
                fontFamily = InterFontFamily,
                fontSize = 11.sp,
                fontStyle = FontStyle.Italic,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
