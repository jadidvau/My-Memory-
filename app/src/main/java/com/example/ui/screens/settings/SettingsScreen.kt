package com.example.ui.screens.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import com.example.data.model.AppSettings
import com.example.data.model.StorageStats
import com.example.data.model.UpdateCheckState
import com.example.ui.components.formatBytes
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalJournalPalette
import com.example.ui.theme.LoraFontFamily

@Composable
fun SettingsScreen(
    settings: AppSettings,
    currentVersion: String,
    storageStats: StorageStats,
    updateCheckState: UpdateCheckState,
    onToggleDarkTheme: (Boolean) -> Unit,
    onExportBackup: (Uri) -> Unit,
    onImportBackup: (Uri) -> Unit,
    onSaveGitHubRepo: (owner: String, repo: String) -> Unit,
    onToggleAutoCheckUpdates: (Boolean) -> Unit,
    onCheckForUpdates: () -> Unit,
    onPreviewUpdatePopup: () -> Unit
) {
    val journalPalette = LocalJournalPalette.current
    var ownerInput by remember(settings.gitHubOwner) { mutableStateOf(settings.gitHubOwner) }
    var repoInput by remember(settings.gitHubRepo) { mutableStateOf(settings.gitHubRepo) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) onExportBackup(uri)
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportBackup(uri)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 118.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
            ) {
                Text(
                    text = "JOURNAL PREFERENCES",
                    fontFamily = InterFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.5.sp,
                    color = journalPalette.goldAccent
                )
                Text(
                    text = "Settings & Backup",
                    fontFamily = LoraFontFamily,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
        }

        // Theme Switcher Card
        item {
            SettingsCard(title = "Journal Theme", modifier = Modifier.widthIn(max = 680.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ThemeOptionCard(
                        title = "Midnight Navy",
                        subtitle = "Warm Gold",
                        bgColor = Color(0xFF0D1829),
                        accentColor = Color(0xFFDAB462),
                        icon = Icons.Rounded.DarkMode,
                        selected = settings.isDarkTheme,
                        onClick = { onToggleDarkTheme(true) },
                        modifier = Modifier.weight(1f).testTag("theme_dark_card")
                    )
                    ThemeOptionCard(
                        title = "Warm Ivory",
                        subtitle = "Espresso Paper",
                        bgColor = Color(0xFFF5EFE3),
                        accentColor = Color(0xFF9C6F20),
                        icon = Icons.Rounded.LightMode,
                        selected = !settings.isDarkTheme,
                        onClick = { onToggleDarkTheme(false) },
                        modifier = Modifier.weight(1f).testTag("theme_light_card")
                    )
                }
            }
        }

        // Local Storage Usage & Stats Card
        item {
            SettingsCard(title = "On-Device Storage", modifier = Modifier.widthIn(max = 680.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(journalPalette.goldWash),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Storage, contentDescription = null, tint = journalPalette.goldAccent)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${formatBytes(storageStats.totalBytes)} used locally",
                            fontFamily = InterFontFamily,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${storageStats.notebookCount} notebooks • ${storageStats.entryCount} pages • ${storageStats.photoCount} photos • ${storageStats.audioCount} memos",
                            fontFamily = InterFontFamily,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                val fraction = (storageStats.totalBytes / (100.0 * 1024.0 * 1024.0)).toFloat().coerceIn(0.03f, 1f)
                LinearProgressIndicator(
                    progress = { fraction },
                    color = journalPalette.goldAccent,
                    trackColor = journalPalette.goldWash,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
            }
        }

        // Local Backup Export / Import
        item {
            SettingsCard(title = "Local Backup (JSON)", modifier = Modifier.widthIn(max = 680.dp)) {
                Text(
                    text = "Export all notebooks, stories, tags, map pins, and learned Bangla/English words into a portable backup file.",
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { exportLauncher.launch("perfect_memory_backup.json") },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = journalPalette.goldAccent,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("export_backup_button")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Export", fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("import_backup_button")
                    ) {
                        Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(18.dp), tint = journalPalette.goldAccent)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Import", fontFamily = InterFontFamily, color = journalPalette.goldAccent)
                    }
                }
            }
        }

        // Cloud Sync Placeholder (clean StorageSyncService hook)
        item {
            SettingsCard(title = "Cloud Sync", modifier = Modifier.widthIn(max = 680.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Rounded.CloudOff, contentDescription = null, tint = journalPalette.goldAccent)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Cloud Sync (Coming Soon)",
                            fontFamily = InterFontFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "All persistence runs behind StorageSyncService so cloud sync can plug in seamlessly later.",
                            fontFamily = InterFontFamily,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "SOON",
                        fontFamily = InterFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = journalPalette.goldAccent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(journalPalette.goldWash)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // GitHub Smart Auto-Update Card
        item {
            SettingsCard(title = "GitHub Smart Updates", modifier = Modifier.widthIn(max = 680.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Installed Version v$currentVersion",
                            fontFamily = InterFontFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val statusText = when (updateCheckState) {
                            UpdateCheckState.Checking -> "Checking GitHub Releases…"
                            is UpdateCheckState.UpToDate -> "Up to date (v${updateCheckState.checkedVersion})"
                            is UpdateCheckState.UpdateAvailable -> "New release ${updateCheckState.release.tagName} ready!"
                            is UpdateCheckState.Error -> updateCheckState.message
                            UpdateCheckState.Idle -> "Automatic release check on launch"
                        }
                        Text(
                            text = statusText,
                            fontFamily = InterFontFamily,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.autoCheckUpdates,
                        onCheckedChange = onToggleAutoCheckUpdates,
                        colors = SwitchDefaults.colors(checkedTrackColor = journalPalette.goldAccent)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = ownerInput,
                        onValueChange = { ownerInput = it },
                        label = { Text("GitHub Owner", fontSize = 11.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = journalPalette.goldAccent),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = repoInput,
                        onValueChange = { repoInput = it },
                        label = { Text("Repository", fontSize = 11.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = journalPalette.goldAccent),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            onSaveGitHubRepo(ownerInput, repoInput)
                            onCheckForUpdates()
                        },
                        enabled = updateCheckState !is UpdateCheckState.Checking,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = journalPalette.goldAccent,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("check_updates_button")
                    ) {
                        if (updateCheckState is UpdateCheckState.Checking) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        } else {
                            Icon(Icons.Rounded.SystemUpdate, contentDescription = null, modifier = Modifier.size(17.dp))
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Check Updates", fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    }

                    OutlinedButton(
                        onClick = onPreviewUpdatePopup,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("preview_update_popup_button")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp), tint = journalPalette.goldAccent)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Test Popup", fontFamily = InterFontFamily, color = journalPalette.goldAccent, fontSize = 12.sp)
                    }
                }
            }
        }

        item {
            Text(
                text = "Perfect Memory v$currentVersion • Made for University Life & Tours",
                fontFamily = LoraFontFamily,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val journalPalette = LocalJournalPalette.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, journalPalette.goldAccent.copy(alpha = 0.2f), RoundedCornerShape(22.dp)),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title.uppercase(),
                fontFamily = InterFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                color = journalPalette.goldAccent
            )
            content()
        }
    }
}

@Composable
private fun ThemeOptionCard(
    title: String,
    subtitle: String,
    bgColor: Color,
    accentColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val journalPalette = LocalJournalPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor)
            .border(
                width = if (selected) 2.2.dp else 1.dp,
                color = if (selected) journalPalette.goldAccent else Color.Gray.copy(alpha = 0.3f),
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(22.dp))
        Text(
            text = title,
            fontFamily = LoraFontFamily,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (bgColor == Color(0xFF0D1829)) Color(0xFFF6EFE2) else Color(0xFF2A2018)
        )
        Text(
            text = subtitle,
            fontFamily = InterFontFamily,
            fontSize = 11.sp,
            color = accentColor
        )
    }
}
