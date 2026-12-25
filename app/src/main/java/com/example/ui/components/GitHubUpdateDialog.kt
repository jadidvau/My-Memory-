package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.DownloadProgressState
import com.example.data.model.GitHubReleaseInfo
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalJournalPalette
import com.example.ui.theme.LoraFontFamily

@Composable
fun GitHubUpdateDialog(
    release: GitHubReleaseInfo,
    currentVersion: String,
    downloadState: DownloadProgressState,
    onDismiss: () -> Unit,
    onStartDownload: () -> Unit,
    onInstallNow: (filePath: String?) -> Unit
) {
    val palette = LocalJournalPalette.current

    Dialog(
        onDismissRequest = { if (downloadState !is DownloadProgressState.Downloading) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .border(1.dp, palette.hairline, RoundedCornerShape(16.dp))
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "UPDATE AVAILABLE • ${release.tagName}",
                        fontFamily = InterFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.sp,
                        color = palette.accent
                    )
                    Text(
                        text = release.releaseTitle,
                        fontFamily = LoraFontFamily,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (release.publishedAt.isNotBlank()) {
                            "Current v$currentVersion • ${release.publishedAt}"
                        } else {
                            "Current v$currentVersion • Direct GitHub Release"
                        },
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.subtleSurface)
                        .border(1.dp, palette.hairline, RoundedCornerShape(10.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp)
                ) {
                    Text(
                        text = release.changelog,
                        fontFamily = InterFontFamily,
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                when (downloadState) {
                    is DownloadProgressState.Downloading -> {
                        val hasKnownTotal = downloadState.totalBytes > 0L
                        val pct = (downloadState.progressFraction * 100f).toInt().coerceIn(0, 100)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Downloading APK…", fontFamily = InterFontFamily, fontSize = 12.sp)
                                if (hasKnownTotal) {
                                    Text("$pct%", fontFamily = InterFontFamily, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.accent)
                                }
                            }
                            if (hasKnownTotal) {
                                LinearProgressIndicator(
                                    progress = { downloadState.progressFraction },
                                    color = palette.accent,
                                    trackColor = palette.accentSoft,
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                                )
                            } else {
                                LinearProgressIndicator(
                                    color = palette.accent,
                                    trackColor = palette.accentSoft,
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                                )
                            }
                            Text(
                                text = if (hasKnownTotal) {
                                    "${formatBytes(downloadState.bytesDownloaded)} / ${formatBytes(downloadState.totalBytes)}"
                                } else {
                                    formatBytes(downloadState.bytesDownloaded)
                                },
                                fontFamily = InterFontFamily,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    is DownloadProgressState.ReadyToInstall -> {
                        Text(downloadState.message, fontFamily = InterFontFamily, fontSize = 12.sp, color = palette.positive)
                    }
                    is DownloadProgressState.Failed -> {
                        Text(downloadState.message, fontFamily = InterFontFamily, fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                    }
                    DownloadProgressState.Idle -> Unit
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TextButton(
                        onClick = onDismiss,
                        enabled = downloadState !is DownloadProgressState.Downloading,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("Later", fontFamily = InterFontFamily, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    when (downloadState) {
                        is DownloadProgressState.ReadyToInstall -> {
                            Button(
                                onClick = { onInstallNow(downloadState.filePath) },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = MaterialTheme.colorScheme.onPrimary),
                                modifier = Modifier.weight(1.4f).height(48.dp)
                            ) {
                                Text("Install", fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        is DownloadProgressState.Failed -> {
                            Button(
                                onClick = { onInstallNow(null) },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = MaterialTheme.colorScheme.onPrimary),
                                modifier = Modifier.weight(1.4f).height(48.dp)
                            ) {
                                Text("Open Release", fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        else -> {
                            Button(
                                onClick = onStartDownload,
                                enabled = downloadState !is DownloadProgressState.Downloading,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = MaterialTheme.colorScheme.onPrimary),
                                modifier = Modifier.weight(1.4f).height(48.dp)
                            ) {
                                Text("Update Now", fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}
