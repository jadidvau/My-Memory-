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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppLanguage
import com.example.data.model.AppSettings
import com.example.data.model.StorageStats
import com.example.data.model.UpdateCheckState
import com.example.ui.components.formatBytes
import com.example.ui.theme.HindSiliguriFontFamily
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalJournalPalette
import com.example.ui.theme.LoraFontFamily

@Composable
fun SettingsScreen(
    settings: AppSettings,
    currentVersion: String,
    storageStats: StorageStats,
    updateCheckState: UpdateCheckState,
    onToggleDarkTheme: (Boolean) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onExportBackup: (Uri) -> Unit,
    onImportBackup: (Uri) -> Unit,
    onToggleAutoCheckUpdates: (Boolean) -> Unit,
    onCheckForUpdates: () -> Unit
) {
    val palette = LocalJournalPalette.current
    val s = LocalAppStrings.current

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) onExportBackup(uri) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onImportBackup(uri) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp)) {
            Text(
                text = s.settingsTitle,
                fontFamily = s.uiFont(LoraFontFamily),
                fontSize = 28.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        HorizontalDivider(thickness = 1.dp, color = palette.hairline)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                EditorialSectionCard(s.languageSection, modifier = Modifier.widthIn(max = 680.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.subtleSurface)
                            .border(1.dp, palette.hairline, RoundedCornerShape(12.dp))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val enSelected = settings.language == AppLanguage.ENGLISH
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (enSelected) MaterialTheme.colorScheme.surface else Color.Transparent)
                                .border(
                                    width = if (enSelected) 1.dp else 0.dp,
                                    color = if (enSelected) palette.accent else Color.Transparent,
                                    shape = RoundedCornerShape(9.dp)
                                )
                                .clickable { onSelectLanguage(AppLanguage.ENGLISH) }
                                .testTag("lang_english_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "English",
                                fontFamily = InterFontFamily,
                                fontSize = 14.sp,
                                fontWeight = if (enSelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (enSelected) palette.accent else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (!enSelected) MaterialTheme.colorScheme.surface else Color.Transparent)
                                .border(
                                    width = if (!enSelected) 1.dp else 0.dp,
                                    color = if (!enSelected) palette.accent else Color.Transparent,
                                    shape = RoundedCornerShape(9.dp)
                                )
                                .clickable { onSelectLanguage(AppLanguage.BANGLA) }
                                .testTag("lang_bangla_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "বাংলা",
                                fontFamily = HindSiliguriFontFamily,
                                fontSize = 15.sp,
                                fontWeight = if (!enSelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (!enSelected) palette.accent else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item {
                EditorialSectionCard(s.appearanceSection, modifier = Modifier.widthIn(max = 680.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ThemeTile(
                            title = s.alabasterLight,
                            bg = Color(0xFFF9F7F2),
                            fg = Color(0xFF1C1917),
                            accent = Color(0xFF8C6A3F),
                            icon = Icons.Outlined.LightMode,
                            selected = !settings.isDarkTheme,
                            onClick = { onToggleDarkTheme(false) },
                            modifier = Modifier.weight(1f).testTag("theme_light_card")
                        )
                        ThemeTile(
                            title = s.obsidianDark,
                            bg = Color(0xFF0F1115),
                            fg = Color(0xFFF2EFE9),
                            accent = Color(0xFFC5A367),
                            icon = Icons.Outlined.DarkMode,
                            selected = settings.isDarkTheme,
                            onClick = { onToggleDarkTheme(true) },
                            modifier = Modifier.weight(1f).testTag("theme_dark_card")
                        )
                    }
                }
            }

            item {
                EditorialSectionCard(s.localStorageSection, modifier = Modifier.widthIn(max = 680.dp)) {
                    Text(
                        text = formatBytes(storageStats.totalBytes),
                        fontFamily = LoraFontFamily,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${storageStats.notebookCount} ${s.notebooksTab} • ${storageStats.journeyCount} ${s.journalTreeTab} • ${storageStats.photoCount} ${s.navPhotos} • ${storageStats.videoCount} ${s.navVideos} • ${storageStats.pinCount} pins",
                        fontFamily = s.uiFont(InterFontFamily),
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                EditorialSectionCard(s.backupSection, modifier = Modifier.widthIn(max = 680.dp)) {
                    Text(
                        text = s.backupBody,
                        fontFamily = s.uiFont(InterFontFamily),
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { exportLauncher.launch("perfect_memory_backup.json") },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = MaterialTheme.colorScheme.onPrimary),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("export_backup_button")
                        ) {
                            Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(s.exportBtn, fontFamily = s.uiFont(InterFontFamily), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        }
                        OutlinedButton(
                            onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("import_backup_button")
                        ) {
                            Icon(Icons.Outlined.Upload, contentDescription = null, modifier = Modifier.size(17.dp), tint = palette.accent)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(s.importBtn, fontFamily = s.uiFont(InterFontFamily), color = palette.accent, fontSize = 13.sp)
                        }
                    }
                }
            }

            item {
                EditorialSectionCard(s.cloudSyncSection, modifier = Modifier.widthIn(max = 680.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Outlined.CloudOff, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s.cloudSyncTitle, fontFamily = s.uiFont(InterFontFamily), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Text(s.cloudSyncBody, fontFamily = s.uiFont(InterFontFamily), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            item {
                EditorialSectionCard(s.updatesSection, modifier = Modifier.widthIn(max = 680.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Version $currentVersion",
                                fontFamily = InterFontFamily,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = s.autoCheckOnLaunch,
                                fontFamily = s.uiFont(InterFontFamily),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.autoCheckUpdates,
                            onCheckedChange = onToggleAutoCheckUpdates,
                            colors = SwitchDefaults.colors(checkedTrackColor = palette.accent),
                            modifier = Modifier.testTag("auto_check_updates_switch")
                        )
                    }

                    val repoSlug = "${settings.gitHubOwner}/${settings.gitHubRepo}"
                    val (statusText, statusColor) = when (updateCheckState) {
                        UpdateCheckState.Checking ->
                            "${s.checkingLabel} $repoSlug…" to MaterialTheme.colorScheme.onSurfaceVariant
                        is UpdateCheckState.UpToDate ->
                            "${s.upToDateLabel} (v${updateCheckState.checkedVersion}) • ${s.cachedSixHours}" to palette.positive
                        is UpdateCheckState.UpdateAvailable ->
                            "${s.updateAvailablePrefix} ${updateCheckState.release.tagName}" to palette.accent
                        is UpdateCheckState.Error ->
                            updateCheckState.message to MaterialTheme.colorScheme.error
                        UpdateCheckState.Idle ->
                            "${s.repositoryPrefix} $repoSlug" to MaterialTheme.colorScheme.onSurfaceVariant
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.subtleSurface)
                            .border(1.dp, palette.hairline, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        if (updateCheckState !is UpdateCheckState.Idle) {
                            Text(
                                text = repoSlug,
                                fontFamily = InterFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = statusText,
                            fontFamily = s.uiFont(InterFontFamily),
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = statusColor
                        )
                    }

                    OutlinedButton(
                        onClick = onCheckForUpdates,
                        enabled = updateCheckState !is UpdateCheckState.Checking,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("check_updates_button")
                    ) {
                        if (updateCheckState is UpdateCheckState.Checking) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = palette.accent)
                        } else {
                            Icon(Icons.Outlined.SystemUpdate, contentDescription = null, modifier = Modifier.size(17.dp), tint = palette.accent)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(s.checkForUpdates, fontFamily = s.uiFont(InterFontFamily), color = palette.accent, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorialSectionCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val palette = LocalJournalPalette.current
    val s = LocalAppStrings.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, palette.hairline, RoundedCornerShape(14.dp)),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = if (s.isBangla) title else title.uppercase(),
                fontFamily = s.uiFont(InterFontFamily),
                fontSize = if (s.isBangla) 12.sp else 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = if (s.isBangla) 0.sp else 1.2.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            content()
        }
    }
}

@Composable
private fun ThemeTile(
    title: String,
    bg: Color,
    fg: Color,
    accent: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalJournalPalette.current
    val s = LocalAppStrings.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(if (selected) 1.5.dp else 1.dp, if (selected) palette.accent else palette.hairline, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
        Text(title, fontFamily = s.uiFont(InterFontFamily), fontSize = 12.sp, fontWeight = FontWeight.Medium, color = fg)
    }
}
