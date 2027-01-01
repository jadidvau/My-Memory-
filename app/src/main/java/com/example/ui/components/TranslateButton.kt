package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.service.TranslationService
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalJournalPalette
import kotlinx.coroutines.launch

/**
 * Compact one-tap BN <-> EN smart translator chip powered by the free MyMemory API.
 */
@Composable
fun TranslateBnEnButton(
    textProvider: () -> String,
    onTranslated: (translated: String, fromLang: String, toLang: String) -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalJournalPalette.current
    val s = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    var isTranslating by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .height(36.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(palette.accentSoft)
            .border(1.dp, palette.accent.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
            .clickable(enabled = !isTranslating) {
                val src = textProvider().trim()
                if (src.isBlank()) {
                    onError(s.translateEmptyHint)
                    return@clickable
                }
                isTranslating = true
                scope.launch {
                    TranslationService.translateBnEn(src)
                        .onSuccess { res ->
                            onTranslated(res.translatedText, res.fromLang, res.toLang)
                        }
                        .onFailure { err ->
                            onError(err.localizedMessage ?: s.translateOfflineError)
                        }
                    isTranslating = false
                }
            }
            .padding(horizontal = 9.dp)
            .testTag("translate_bn_en_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (isTranslating) {
            CircularProgressIndicator(
                modifier = Modifier.size(13.dp),
                strokeWidth = 1.6.dp,
                color = palette.accent
            )
        } else {
            Icon(
                imageVector = Icons.Outlined.Translate,
                contentDescription = s.translateBnEn,
                tint = palette.accent,
                modifier = Modifier.size(14.dp)
            )
        }
        Text(
            text = if (isTranslating) s.translatingLabel else "BN↔EN",
            fontFamily = InterFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.accent,
            maxLines = 1
        )
    }
}
