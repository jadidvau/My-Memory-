package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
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
import kotlin.math.cos
import kotlin.math.sin

fun Modifier.paperTexture(
    style: String,
    dotColor: Color,
    lineColor: Color,
    spacingDp: Dp = 22.dp
): Modifier = drawBehind {
    val spacing = spacingDp.toPx()
    if (style.equals("RULED", ignoreCase = true)) {
        // Subtle vertical red/gold margin line
        drawLine(
            color = lineColor.copy(alpha = lineColor.alpha * 1.6f),
            start = Offset(28.dp.toPx(), 0f),
            end = Offset(28.dp.toPx(), size.height),
            strokeWidth = 1.dp.toPx()
        )
        var y = spacing
        while (y < size.height) {
            drawLine(
                color = lineColor,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 0.8.dp.toPx()
            )
            y += spacing
        }
    } else {
        val radius = 1.15.dp.toPx()
        var y = spacing * 0.7f
        while (y < size.height) {
            var x = spacing * 0.7f
            while (x < size.width) {
                drawCircle(
                    color = dotColor,
                    radius = radius,
                    center = Offset(x, y)
                )
                x += spacing
            }
            y += spacing
        }
    }
}

@Composable
fun HardcoverNotebookCard(
    notebook: Notebook,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = findCoverPalette(notebook.coverHex)
    val journalPalette = LocalJournalPalette.current
    val iconType = NotebookIconType.fromName(notebook.iconName)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.965f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
        label = "book_press"
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .height(216.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(color = palette.foilColor.copy(alpha = 0.3f)),
                onClick = onClick
            )
    ) {
        // Cream paper page edge stack peeking out on right & bottom
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 6.dp, start = 6.dp, bottom = 0.dp, end = 0.dp)
                .clip(RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 12.dp, bottomEnd = 12.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFFEDE2CE), Color(0xFFD9CAB0))
                    )
                )
                .drawBehind {
                    var y = 6.dp.toPx()
                    while (y < size.height) {
                        drawLine(
                            color = Color(0x22000000),
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 0.6.dp.toPx()
                        )
                        y += 4.dp.toPx()
                    }
                }
        )

        // Ribbon bookmark tail peeking below
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 26.dp)
                .offset(y = 8.dp)
                .width(12.dp)
                .height(22.dp)
                .drawBehind {
                    val path = Path().apply {
                        moveTo(0f, 0f)
                        lineTo(size.width, 0f)
                        lineTo(size.width, size.height)
                        lineTo(size.width / 2f, size.height - 6.dp.toPx())
                        lineTo(0f, size.height)
                        close()
                    }
                    drawPath(path, color = palette.foilColor)
                }
        )

        // Main hardcover surface
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(end = 6.dp, bottom = 5.dp)
                .shadow(
                    elevation = if (journalPalette.isDark) 12.dp else 8.dp,
                    shape = RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 14.dp, bottomEnd = 14.dp),
                    ambientColor = journalPalette.spineShadow,
                    spotColor = journalPalette.spineShadow
                )
                .clip(RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 14.dp, bottomEnd = 14.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            palette.coverColor,
                            palette.spineColor.copy(alpha = 0.92f)
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(500f, 600f)
                    )
                )
                .border(
                    width = 1.dp,
                    color = palette.foilColor.copy(alpha = 0.34f),
                    shape = RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 14.dp, bottomEnd = 14.dp)
                )
        ) {
            // Left spine cloth binding & crease shadow
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(22.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                palette.spineColor,
                                Color(0x55000000),
                                Color(0x18FFFFFF),
                                Color.Transparent
                            )
                        )
                    )
            )
            // Vertical debossed crease line
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(start = 21.dp)
                    .width(1.dp)
                    .background(Color(0x38000000))
            )

            // Subtle elastic band on right edge
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 14.dp)
                    .fillMaxHeight()
                    .width(5.dp)
                    .background(palette.foilColor.copy(alpha = 0.22f))
            )

            // Inner gilded frame border
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 30.dp, end = 24.dp, top = 14.dp, bottom = 14.dp)
                    .border(
                        width = 0.75.dp,
                        color = palette.foilColor.copy(alpha = 0.28f),
                        shape = RoundedCornerShape(6.dp)
                    )
                    .padding(12.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(palette.foilColor.copy(alpha = 0.16f))
                                .border(0.8.dp, palette.foilColor.copy(alpha = 0.5f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = iconType.icon,
                                contentDescription = iconType.label,
                                tint = palette.foilColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        if (notebook.favoriteCount > 0) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Favorite,
                                    contentDescription = "Favorites",
                                    tint = palette.foilColor.copy(alpha = 0.85f),
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "${notebook.favoriteCount}",
                                    color = palette.foilColor.copy(alpha = 0.9f),
                                    fontFamily = InterFontFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = notebook.title,
                            fontFamily = fontForText(notebook.title, LoraFontFamily),
                            fontSize = 17.sp,
                            lineHeight = 21.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFFBF3E3),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (notebook.subtitle.isNotBlank()) {
                            Text(
                                text = notebook.subtitle,
                                fontFamily = fontForText(notebook.subtitle, InterFontFamily),
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                                color = palette.foilColor.copy(alpha = 0.82f),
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
                            text = "${notebook.entryCount} ${if (notebook.entryCount == 1) "page" else "pages"}",
                            fontFamily = InterFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFFE7DCCA).copy(alpha = 0.85f)
                        )
                        Box(
                            modifier = Modifier
                                .height(1.dp)
                                .width(22.dp)
                                .background(palette.foilColor.copy(alpha = 0.5f))
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MemoryPhotoImage(
    photoRef: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val bundled = resolveBundledDrawable(photoRef)
    val inspectionPainter = if (LocalInspectionMode.current && bundled != null) {
        painterResource(bundled)
    } else null

    AsyncImage(
        model = resolveImageModel(photoRef),
        contentDescription = contentDescription,
        placeholder = inspectionPainter,
        error = inspectionPainter,
        contentScale = contentScale,
        modifier = modifier
    )
}

@Composable
fun PolaroidPhotoCard(
    photoRef: String,
    caption: String,
    isPolaroid: Boolean,
    tiltDegrees: Float = 0f,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val journalPalette = LocalJournalPalette.current
    if (isPolaroid) {
        Surface(
            modifier = modifier
                .rotate(tiltDegrees)
                .shadow(
                    elevation = if (journalPalette.isDark) 10.dp else 6.dp,
                    shape = RoundedCornerShape(4.dp)
                )
                .clickable(onClick = onClick),
            color = journalPalette.polaroidFrame,
            shape = RoundedCornerShape(4.dp)
        ) {
            Column(
                modifier = Modifier.padding(start = 10.dp, end = 10.dp, top = 10.dp, bottom = 14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(4f / 3f)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color(0xFF1A1F29))
                ) {
                    MemoryPhotoImage(
                        photoRef = photoRef,
                        contentDescription = caption.ifBlank { "Journal memory photo" },
                        modifier = Modifier.fillMaxSize()
                    )
                    // Subtle tape strip at top corner
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(0x70000000)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ZoomIn,
                            contentDescription = "Zoom photo",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                if (caption.isNotBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = caption,
                        fontFamily = fontForText(caption, LoraFontFamily),
                        fontStyle = FontStyle.Italic,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = journalPalette.polaroidCaption,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
        }
    } else {
        Column(modifier = modifier) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onClick)
            ) {
                MemoryPhotoImage(
                    photoRef = photoRef,
                    contentDescription = caption.ifBlank { "Memory photo" },
                    modifier = Modifier.fillMaxSize()
                )
            }
            if (caption.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = caption,
                    fontFamily = fontForText(caption, InterFontFamily),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontStyle = FontStyle.Italic
                )
            }
        }
    }
}

@Composable
fun SparkleBurstOverlay(
    triggerTimestamp: Long,
    modifier: Modifier = Modifier
) {
    val palette = LocalJournalPalette.current
    val progress = remember { Animatable(0f) }

    LaunchedEffect(triggerTimestamp) {
        if (triggerTimestamp > 0L) {
            progress.snapTo(0f)
            progress.animateTo(1f, animationSpec = tween(900, easing = FastOutSlowInEasing))
        }
    }

    if (progress.value > 0f && progress.value < 1f) {
        val t = progress.value
        val alpha = (1f - t).coerceIn(0f, 1f)
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val count = 16
                for (i in 0 until count) {
                    val angle = (2.0 * Math.PI * i / count)
                    val distance = (40f + 180f * t) * density
                    val pos = Offset(
                        x = center.x + (cos(angle) * distance).toFloat(),
                        y = center.y + (sin(angle) * distance).toFloat()
                    )
                    val radius = ((1f - t) * 7f + 2f) * density
                    drawCircle(
                        color = if (i % 2 == 0) palette.goldBright.copy(alpha = alpha) else palette.goldAccent.copy(alpha = alpha),
                        radius = radius,
                        center = pos
                    )
                }
            }
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = palette.goldBright.copy(alpha = alpha),
                modifier = Modifier
                    .size((32 + 48 * t).dp)
                    .graphicsLayer { rotationZ = t * 45f }
            )
        }
    }
}
