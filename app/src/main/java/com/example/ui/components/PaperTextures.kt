package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.Notebook
import com.example.data.model.NotebookIconType
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalJournalPalette
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.findCoverPalette
import com.example.ui.theme.fontForText

fun Modifier.paperTexture(
    style: String,
    dotColor: Color,
    lineColor: Color,
    spacingDp: Dp = 24.dp
): Modifier = drawBehind {
    val spacing = spacingDp.toPx()
    when (style.uppercase()) {
        "RULED" -> {
            var y = spacing
            while (y < size.height) {
                drawLine(
                    color = lineColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 0.75.dp.toPx()
                )
                y += spacing
            }
        }
        "DOTTED" -> {
            val radius = 1.dp.toPx()
            var y = spacing * 0.7f
            while (y < size.height) {
                var x = spacing * 0.7f
                while (x < size.width) {
                    drawCircle(color = dotColor, radius = radius, center = Offset(x, y))
                    x += spacing
                }
                y += spacing
            }
        }
        else -> Unit // PLAIN crisp fine paper
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HardcoverNotebookCard(
    notebook: Notebook,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = findCoverPalette(notebook.coverHex)
    val iconType = NotebookIconType.fromName(notebook.iconName)
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.975f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "book_scale"
    )

    val shape = RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 12.dp, bottomEnd = 12.dp)

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .height(210.dp)
            .clip(shape)
            .background(palette.coverColor)
            .border(1.dp, palette.foilColor.copy(alpha = 0.22f), shape)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(color = palette.foilColor.copy(alpha = 0.22f)),
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
                onLongClick = onLongClick?.let { callback ->
                    {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        callback()
                    }
                }
            )
    ) {
        // Minimal cloth spine binding strip
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(18.dp)
                .background(palette.spineColor)
        )
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .padding(start = 18.dp)
                .width(1.dp)
                .background(Color.Black.copy(alpha = 0.28f))
        )

        // Subtle embossed inner hairline border
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 28.dp, end = 16.dp, top = 18.dp, bottom = 18.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Icon(
                    imageVector = iconType.icon,
                    contentDescription = iconType.label,
                    tint = palette.foilColor,
                    modifier = Modifier.size(22.dp)
                )

                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = notebook.title,
                        fontFamily = fontForText(notebook.title, LoraFontFamily),
                        fontSize = 17.sp,
                        lineHeight = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFF6F2EA),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (notebook.subtitle.isNotBlank()) {
                        Text(
                            text = notebook.subtitle,
                            fontFamily = fontForText(notebook.subtitle, InterFontFamily),
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = palette.foilColor.copy(alpha = 0.85f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (notebook.entryCount == 0) "Empty"
                        else "${notebook.entryCount} ${if (notebook.entryCount == 1) "entry" else "entries"}",
                        fontFamily = InterFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFFE7DFD0).copy(alpha = 0.78f)
                    )
                    Box(
                        modifier = Modifier
                            .height(1.dp)
                            .width(18.dp)
                            .background(palette.foilColor.copy(alpha = 0.45f))
                    )
                }
            }
        }
    }
}

@Composable
fun LocalPhotoImage(
    filePath: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    AsyncImage(
        model = resolveImageModel(filePath),
        contentDescription = contentDescription,
        contentScale = contentScale,
        modifier = modifier
    )
}

@Composable
fun FramedPhotoCard(
    filePath: String,
    caption: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalJournalPalette.current
    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 3f)
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, palette.hairline, RoundedCornerShape(12.dp))
                .clickable(onClick = onClick)
        ) {
            LocalPhotoImage(
                filePath = filePath,
                contentDescription = caption.ifBlank { "Photo" },
                modifier = Modifier.fillMaxSize()
            )
        }
        if (caption.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = caption,
                fontFamily = fontForText(caption, LoraFontFamily),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
