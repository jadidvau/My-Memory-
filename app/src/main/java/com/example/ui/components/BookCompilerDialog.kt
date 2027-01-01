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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppThemeId
import com.example.data.service.PdfBookExporter
import com.example.ui.theme.AllThemePreviews
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalJournalPalette
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.themeName

@Composable
fun BookCompilerDialog(
    defaultTitle: String,
    defaultThemeId: AppThemeId,
    chapterCount: Int,
    photoCount: Int,
    videoCount: Int,
    totalExpenseBdt: Double,
    onDismiss: () -> Unit,
    onCompile: (title: String, author: String, themeId: AppThemeId) -> Unit
) {
    val palette = LocalJournalPalette.current
    val s = LocalAppStrings.current

    var bookTitle by remember(defaultTitle) { mutableStateOf(defaultTitle) }
    var authorName by remember { mutableStateOf("") }
    var selectedTheme by remember(defaultThemeId) { mutableStateOf(defaultThemeId) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        icon = {
            Icon(Icons.Outlined.AutoStories, contentDescription = null, tint = palette.accent, modifier = Modifier.size(28.dp))
        },
        title = {
            Text(
                text = s.bookCompilerTitle,
                fontFamily = s.uiFont(LoraFontFamily),
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = s.bookCompilerBody,
                    fontFamily = s.uiFont(InterFontFamily),
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Live summary strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.subtleSurface)
                        .border(1.dp, palette.hairline, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "$chapterCount ${if (s.isBangla) "দিন" else "days"} • $photoCount ${s.photosLabel.lowercase()}",
                        fontFamily = s.uiFont(InterFontFamily),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (totalExpenseBdt > 0.0) {
                        Text(
                            text = "৳${PdfBookExporter.formatBdt(totalExpenseBdt)}",
                            fontFamily = InterFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.accent
                        )
                    } else if (videoCount > 0) {
                        Text(
                            text = "$videoCount ${s.videosLabel.lowercase()}",
                            fontFamily = s.uiFont(InterFontFamily),
                            fontSize = 11.sp,
                            color = palette.accent
                        )
                    }
                }

                OutlinedTextField(
                    value = bookTitle,
                    onValueChange = { bookTitle = it },
                    label = { Text(s.bookTitleLabel, fontSize = 12.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.hairline
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("book_compiler_title_input")
                )

                OutlinedTextField(
                    value = authorName,
                    onValueChange = { authorName = it },
                    label = { Text("${s.authorNameLabel} (${s.optional})", fontSize = 12.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.hairline
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("book_compiler_author_input")
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = s.bookThemeLabel,
                        fontFamily = s.uiFont(InterFontFamily),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AllThemePreviews.forEach { spec ->
                            val active = selectedTheme == spec.id
                            Column(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(spec.bg)
                                    .border(
                                        width = if (active) 2.dp else 1.dp,
                                        color = if (active) spec.accent else palette.hairline,
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable { selectedTheme = spec.id }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(spec.accent),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (active) {
                                        Icon(Icons.Outlined.Check, contentDescription = null, tint = spec.bg, modifier = Modifier.size(13.dp))
                                    }
                                }
                                Text(
                                    text = s.themeName(spec.id).substringBefore(" "),
                                    fontFamily = s.uiFont(InterFontFamily),
                                    fontSize = 10.sp,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                    color = spec.ink
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCompile(bookTitle.trim().ifBlank { defaultTitle }, authorName.trim(), selectedTheme) },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = MaterialTheme.colorScheme.onPrimary),
                modifier = Modifier.height(48.dp).testTag("book_compiler_confirm_button")
            ) {
                Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(s.compileAndShareBtn, fontFamily = s.uiFont(InterFontFamily), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text(s.cancel, fontFamily = s.uiFont(InterFontFamily))
            }
        }
    )
}
