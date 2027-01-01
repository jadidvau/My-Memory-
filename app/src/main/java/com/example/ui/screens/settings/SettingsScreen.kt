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
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudUpload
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.example.data.model.AppLanguage
import com.example.data.model.AppSettings
import com.example.data.model.AppThemeId
import com.example.data.model.StorageStats
import com.example.data.model.UpdateCheckState
import com.example.data.service.CloudConnectorConfig
import com.example.ui.components.DateFormatters
import com.example.ui.components.formatBytes
import com.example.ui.components.tactilePressScale
import com.example.ui.theme.AllThemePreviews
import com.example.ui.theme.HindSiliguriFontFamily
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalJournalPalette
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.ThemePreviewSpec
import com.example.ui.theme.themeName

@Composable
fun SettingsScreen(
    settings: AppSettings,
    currentVersion: String,
    storageStats: StorageStats,
    updateCheckState: UpdateCheckState,
    onSelectTheme: (AppThemeId) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onExportBackup: (Uri) -> Unit,
    onImportBackup: (Uri) -> Unit,
    onToggleAutoCheckUpdates: (Boolean) -> Unit,
    onCheckForUpdates: () -> Unit,
    cloudConfig: CloudConnectorConfig = CloudConnectorConfig(),
    cloudSyncProgress: Float? = null,
    cloudStatusMessage: String? = null,
    onSaveCloudConfig: (provider: String, url: String, token: String) -> Unit = { _, _, _ -> },
    onClearCloudConfig: () -> Unit = {},
    onTestCloudConnection: () -> Unit = {},
    onCloudBackupNow: () -> Unit = {}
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
                val haptics = LocalHapticFeedback.current
                EditorialSectionCard(s.appearanceSection, modifier = Modifier.widthIn(max = 680.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AllThemePreviews.chunked(2).forEach { rowSpecs ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                rowSpecs.forEach { spec ->
                                    val icon = when (spec.id) {
                                        AppThemeId.ALABASTER -> Icons.Outlined.LightMode
                                        AppThemeId.OBSIDIAN -> Icons.Outlined.DarkMode
                                        AppThemeId.MIDNIGHT_FIELD -> Icons.Outlined.NightsStay
                                        AppThemeId.SAGE_BOTANICAL -> Icons.Outlined.Eco
                                        AppThemeId.SEPIA_PARCHMENT -> Icons.Outlined.AutoStories
                                    }
                                    LuxuryThemeSwatchCard(
                                        spec = spec,
                                        title = s.themeName(spec.id),
                                        icon = icon,
                                        selected = settings.themeId == spec.id,
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSelectTheme(spec.id)
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("theme_card_${spec.id.id}")
                                    )
                                }
                                if (rowSpecs.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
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
                var expanded by remember { mutableStateOf(false) }
                var providerDraft by remember(cloudConfig.providerName) { mutableStateOf(cloudConfig.providerName) }
                var endpointDraft by remember(cloudConfig.endpointUrl) { mutableStateOf(cloudConfig.endpointUrl) }
                var tokenDraft by remember(cloudConfig.authToken) { mutableStateOf(cloudConfig.authToken) }

                EditorialSectionCard(s.cloudSyncSection, modifier = Modifier.widthIn(max = 680.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(
                            imageVector = if (cloudConfig.isConfigured) Icons.Outlined.CloudDone else Icons.Outlined.CloudOff,
                            contentDescription = null,
                            tint = if (cloudConfig.isConfigured) palette.positive else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (cloudConfig.isConfigured) cloudConfig.providerName else s.cloudSyncTitle,
                                fontFamily = s.uiFont(InterFontFamily),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = when {
                                    cloudConfig.lastSyncedAtMs > 0L -> "${s.cloudLastSyncedPrefix} ${DateFormatters.shortDate(cloudConfig.lastSyncedAtMs)} • ${DateFormatters.time(cloudConfig.lastSyncedAtMs)}"
                                    cloudConfig.isConfigured -> cloudConfig.endpointUrl
                                    else -> s.cloudNotConfigured
                                },
                                fontFamily = s.uiFont(InterFontFamily),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { expanded = !expanded }) {
                            Text(
                                text = if (expanded) s.close else s.edit,
                                fontFamily = s.uiFont(InterFontFamily),
                                fontSize = 12.sp,
                                color = palette.accent
                            )
                        }
                    }

                    if (!cloudStatusMessage.isNullOrBlank()) {
                        Text(
                            text = cloudStatusMessage,
                            fontFamily = s.uiFont(InterFontFamily),
                            fontSize = 11.sp,
                            color = palette.accent
                        )
                    }

                    if (cloudSyncProgress != null) {
                        LinearProgressIndicator(
                            progress = { cloudSyncProgress.coerceIn(0f, 1f) },
                            color = palette.accent,
                            trackColor = palette.accentSoft,
                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape)
                        )
                    }

                    if (expanded) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = providerDraft,
                                onValueChange = { providerDraft = it },
                                label = { Text(s.cloudProviderLabel, fontSize = 11.sp) },
                                placeholder = { Text("Google Drive / Supabase / Firebase", fontSize = 12.sp) },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = palette.accent, unfocusedBorderColor = palette.hairline),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = endpointDraft,
                                onValueChange = { endpointDraft = it },
                                label = { Text(s.cloudEndpointLabel, fontSize = 11.sp) },
                                placeholder = { Text("https://...", fontSize = 12.sp) },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = palette.accent, unfocusedBorderColor = palette.hairline),
                                modifier = Modifier.fillMaxWidth().testTag("cloud_endpoint_input")
                            )
                            OutlinedTextField(
                                value = tokenDraft,
                                onValueChange = { tokenDraft = it },
                                label = { Text(s.cloudTokenLabel, fontSize = 11.sp) },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = palette.accent, unfocusedBorderColor = palette.hairline),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        onSaveCloudConfig(providerDraft, endpointDraft, tokenDraft)
                                        expanded = false
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = MaterialTheme.colorScheme.onPrimary),
                                    modifier = Modifier.weight(1f).height(46.dp)
                                ) {
                                    Text(s.cloudSaveBtn, fontFamily = s.uiFont(InterFontFamily), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                                if (cloudConfig.isConfigured) {
                                    OutlinedButton(
                                        onClick = {
                                            onClearCloudConfig()
                                            endpointDraft = ""
                                            tokenDraft = ""
                                            expanded = false
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.height(46.dp)
                                    ) {
                                        Text(s.cloudDisconnectBtn, fontFamily = s.uiFont(InterFontFamily), fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }

                    if (cloudConfig.isConfigured) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = onTestCloudConnection,
                                enabled = cloudSyncProgress == null,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Text(s.cloudTestBtn, fontFamily = s.uiFont(InterFontFamily), fontSize = 12.sp, color = palette.accent, maxLines = 1)
                            }
                            Button(
                                onClick = onCloudBackupNow,
                                enabled = cloudSyncProgress == null,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = MaterialTheme.colorScheme.onPrimary),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("cloud_backup_now_button")
                            ) {
                                Icon(Icons.Outlined.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(s.cloudBackupNowBtn, fontFamily = s.uiFont(InterFontFamily), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }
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
                            "${s.upToDateLabel} (v${updateCheckState.checkedVersion})" to palette.positive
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
private fun LuxuryThemeSwatchCard(
    spec: ThemePreviewSpec,
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalJournalPalette.current
    val s = LocalAppStrings.current
    val interactionSource = remember { MutableInteractionSource() }
    val borderWidth by animateDpAsState(if (selected) 2.dp else 1.dp, tween(240), label = "theme_border")

    Column(
        modifier = modifier
            .tactilePressScale(interactionSource, pressedScale = 0.96f)
            .clip(RoundedCornerShape(13.dp))
            .background(spec.bg)
            .border(
                width = borderWidth,
                color = if (selected) spec.accent else palette.hairline,
                shape = RoundedCornerShape(13.dp)
            )
            .clickable(interactionSource = interactionSource, indication = androidx.compose.material3.ripple(color = spec.accent.copy(alpha = 0.25f)), onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = spec.accent, modifier = Modifier.size(18.dp))
            if (selected) {
                Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = spec.accent, modifier = Modifier.size(16.dp))
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(spec.accent))
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(spec.positive))
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(spec.ink.copy(alpha = 0.5f)))
                }
            }
        }
        // Tiny paper & ink preview bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(7.dp))
                .background(spec.surface)
                .border(0.75.dp, spec.accent.copy(alpha = 0.25f), RoundedCornerShape(7.dp))
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Box(modifier = Modifier.fillMaxWidth(0.65f).height(3.dp).clip(CircleShape).background(spec.ink.copy(alpha = 0.72f)))
            Box(modifier = Modifier.fillMaxWidth(0.9f).height(2.dp).clip(CircleShape).background(spec.ink.copy(alpha = 0.28f)))
        }
        Text(
            text = title,
            fontFamily = s.uiFont(InterFontFamily),
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = spec.ink,
            maxLines = 1
        )
    }
}
