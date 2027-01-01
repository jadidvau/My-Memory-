package com.example.ui.components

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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.moodById
import com.example.data.service.DetectedLanguage
import com.example.data.service.ExtractedExpense
import com.example.data.service.PdfBookExporter
import com.example.data.service.SmartJournalAnalysis
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalJournalPalette
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.fontForText

@Composable
fun SmartInsightsStrip(
    analysis: SmartJournalAnalysis,
    currentMoodId: String? = null,
    existingTags: List<String> = emptyList(),
    existingPeople: List<String> = emptyList(),
    onApplyMood: ((String) -> Unit)? = null,
    onAddTag: ((String) -> Unit)? = null,
    onAddPerson: ((String) -> Unit)? = null,
    onApplyPlace: ((String) -> Unit)? = null,
    onAddExpense: ((ExtractedExpense) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalJournalPalette.current
    val s = LocalAppStrings.current

    AnimatedVisibility(
        visible = analysis.hasInsights,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = palette.accentSoft,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, palette.accent.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (s.isBangla) s.smartInsightsTitle else s.smartInsightsTitle.uppercase(),
                            fontFamily = s.uiFont(InterFontFamily),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = if (s.isBangla) 0.sp else 0.8.sp,
                            color = palette.accent
                        )
                    }
                    val langLabel = when (analysis.language) {
                        DetectedLanguage.BANGLA -> s.langBanglaLabel
                        DetectedLanguage.BANGLISH -> s.langBanglishLabel
                        DetectedLanguage.ENGLISH -> s.langEnglishLabel
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(0.75.dp, palette.hairline, RoundedCornerShape(6.dp))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "$langLabel • ${analysis.wordCount} ${s.wordsSuffix}",
                            fontFamily = s.uiFont(InterFontFamily),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // One-tap chips: expenses, mood, tags, people, places
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onAddExpense != null) {
                        analysis.extractedExpenses.forEach { exp ->
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(palette.accent)
                                    .clickable { onAddExpense(exp) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Outlined.ReceiptLong, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(13.dp))
                                Text(
                                    text = "+ ৳${PdfBookExporter.formatBdt(exp.amountBdt)} ${exp.note}",
                                    fontFamily = fontForText(exp.note, InterFontFamily),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    if (onApplyMood != null && analysis.suggestedMoodId != currentMoodId) {
                        val mood = moodById(analysis.suggestedMoodId)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .border(1.dp, palette.accent.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                .clickable { onApplyMood(analysis.suggestedMoodId) }
                                .padding(horizontal = 9.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "${s.suggestedMoodLabel}: ${if (s.isBangla) mood.labelBn else mood.label}",
                                fontFamily = s.uiFont(InterFontFamily),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = palette.accent
                            )
                        }
                    }

                    if (onAddTag != null) {
                        val existingLower = existingTags.map { it.lowercase() }.toSet()
                        analysis.autoTags.filter { it.lowercase() !in existingLower }.forEach { tag ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .border(1.dp, palette.hairline, RoundedCornerShape(8.dp))
                                    .clickable { onAddTag(tag) }
                                    .padding(horizontal = 9.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "+ $tag",
                                    fontFamily = InterFontFamily,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    if (onAddPerson != null) {
                        val existingPeopleLower = existingPeople.map { it.lowercase() }.toSet()
                        analysis.detectedPeople.filter { it.lowercase() !in existingPeopleLower }.forEach { person ->
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .border(1.dp, palette.hairline, RoundedCornerShape(8.dp))
                                    .clickable { onAddPerson(person) }
                                    .padding(horizontal = 9.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(Icons.Outlined.PersonOutline, contentDescription = null, tint = palette.accent, modifier = Modifier.size(12.dp))
                                Text(
                                    text = person,
                                    fontFamily = fontForText(person, InterFontFamily),
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    if (onApplyPlace != null) {
                        analysis.detectedPlaces.forEach { place ->
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .border(1.dp, palette.hairline, RoundedCornerShape(8.dp))
                                    .clickable { onApplyPlace(place) }
                                    .padding(horizontal = 9.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = palette.accent, modifier = Modifier.size(12.dp))
                                Text(
                                    text = place,
                                    fontFamily = fontForText(place, InterFontFamily),
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                // Editorial pull-quote preview
                if (!analysis.pullQuote.isNullOrBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 2.dp, height = 28.dp)
                                .background(palette.accent)
                        )
                        Text(
                            text = "“${analysis.pullQuote}”",
                            fontFamily = fontForText(analysis.pullQuote, LoraFontFamily),
                            fontStyle = FontStyle.Italic,
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
