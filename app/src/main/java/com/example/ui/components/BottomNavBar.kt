package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalJournalPalette

enum class TopTab(
    val route: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    SHELF("shelf", Icons.Rounded.AutoStories, Icons.Outlined.AutoStories, "nav_shelf"),
    PHOTOS("photos", Icons.Rounded.PhotoLibrary, Icons.Outlined.PhotoLibrary, "nav_photos"),
    VIDEOS("videos", Icons.Rounded.VideoLibrary, Icons.Outlined.VideoLibrary, "nav_videos"),
    MAP("map", Icons.Rounded.Map, Icons.Outlined.Map, "nav_map"),
    SETTINGS("settings", Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings")
}

@Composable
fun EditorialBottomNavBar(
    currentRoute: String,
    onSelectTab: (TopTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalJournalPalette.current
    val s = LocalAppStrings.current
    val haptics = LocalHapticFeedback.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        HorizontalDivider(thickness = 1.dp, color = palette.hairline)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TopTab.entries.forEach { tab ->
                val label = when (tab) {
                    TopTab.SHELF -> s.navShelf
                    TopTab.PHOTOS -> s.navPhotos
                    TopTab.VIDEOS -> s.navVideos
                    TopTab.MAP -> s.navMap
                    TopTab.SETTINGS -> s.navSettings
                }
                val isSelected = currentRoute == tab.route
                val tint = if (isSelected) palette.accent else MaterialTheme.colorScheme.onSurfaceVariant
                val interactionSource = remember { MutableInteractionSource() }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .tactilePressScale(interactionSource, pressedScale = 0.90f)
                        .testTag(tab.tag)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = androidx.compose.material3.ripple(bounded = false, radius = 28.dp),
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectTab(tab)
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = label,
                            tint = tint,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = label,
                            color = tint,
                            fontFamily = s.uiFont(InterFontFamily),
                            fontSize = if (s.isBangla) 11.sp else 10.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
