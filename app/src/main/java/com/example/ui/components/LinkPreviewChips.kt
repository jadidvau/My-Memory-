package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.service.LinkPreview
import com.example.data.service.LinkPreviewService
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalJournalPalette

/**
 * Automatically detects HTTPS URLs inside note text, fetches their webpage <title>
 * in the background, and displays clean clickable editorial preview chips.
 */
@Composable
fun LinkPreviewChips(
    text: String,
    modifier: Modifier = Modifier
) {
    val urls = remember(text) { LinkPreviewService.extractUrls(text) }
    if (urls.isEmpty()) return

    val context = LocalContext.current
    val palette = LocalJournalPalette.current
    val previews = remember { mutableStateMapOf<String, LinkPreview>() }
    val loading = remember { mutableStateMapOf<String, Boolean>() }

    LaunchedEffect(urls) {
        urls.forEach { url ->
            if (!previews.containsKey(url) && loading[url] != true) {
                loading[url] = true
                val res = LinkPreviewService.fetchTitle(url)
                res.onSuccess { previews[url] = it }
                    .onFailure {
                        val host = try { Uri.parse(url).host.orEmpty().removePrefix("www.") } catch (_: Exception) { url }
                        previews[url] = LinkPreview(url, host.ifBlank { url }, host)
                    }
                loading[url] = false
            }
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        urls.forEach { url ->
            val preview = previews[url]
            val isLoading = loading[url] == true && preview == null
            Row(
                modifier = Modifier
                    .widthIn(max = 260.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.subtleSurface)
                    .border(1.dp, palette.hairline, RoundedCornerShape(10.dp))
                    .clickable {
                        try {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                        } catch (_: Exception) {
                        }
                    }
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(13.dp),
                        strokeWidth = 1.6.dp,
                        color = palette.accent
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Link,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Text(
                        text = preview?.title ?: Uri.parse(url).host.orEmpty().removePrefix("www.").ifBlank { "Link" },
                        fontFamily = InterFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val hostText = preview?.host.orEmpty()
                    if (hostText.isNotBlank() && hostText != preview?.title) {
                        Text(
                            text = hostText,
                            fontFamily = InterFontFamily,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Outlined.OpenInNew,
                    contentDescription = "Open link",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}
