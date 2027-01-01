package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Grain
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Thunderstorm
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.service.LiveWeather
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalJournalPalette
import com.example.ui.theme.LoraFontFamily
import kotlin.math.roundToInt

private fun weatherIconFor(code: Int): ImageVector = when (code) {
    0, 1 -> Icons.Outlined.WbSunny
    2, 3 -> Icons.Outlined.Cloud
    45, 48 -> Icons.Outlined.Grain
    51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> Icons.Outlined.WaterDrop
    95, 96, 99 -> Icons.Outlined.Thunderstorm
    else -> Icons.Outlined.WbSunny
}

@Composable
fun LiveWeatherPill(
    weather: LiveWeather?,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalJournalPalette.current
    val s = LocalAppStrings.current
    var showDetails by remember { mutableStateOf(false) }

    AnimatedVisibility(
        visible = weather != null || isRefreshing,
        enter = fadeIn(tween(260)),
        exit = fadeOut(tween(180))
    ) {
        Row(
            modifier = modifier
                .clip(RoundedCornerShape(50))
                .background(palette.accentSoft.copy(alpha = 0.72f))
                .border(1.dp, palette.accent.copy(alpha = 0.28f), RoundedCornerShape(50))
                .clickable {
                    if (weather != null) showDetails = true else onRefresh()
                }
                .padding(horizontal = 10.dp, vertical = 5.dp)
                .testTag("live_weather_pill"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (isRefreshing && weather == null) {
                CircularProgressIndicator(
                    modifier = Modifier.size(12.dp),
                    strokeWidth = 1.6.dp,
                    color = palette.accent
                )
                Text(
                    text = s.weatherUpdating,
                    fontFamily = s.uiFont(InterFontFamily),
                    fontSize = 11.sp,
                    color = palette.accent
                )
            } else if (weather != null) {
                Icon(
                    imageVector = weatherIconFor(weather.weatherCode),
                    contentDescription = weather.conditionEn,
                    tint = palette.accent,
                    modifier = Modifier.size(14.dp)
                )
                AnimatedContent(
                    targetState = weather.formatPill(s.isBangla),
                    transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
                    label = "weather_pill_text"
                ) { text ->
                    Text(
                        text = text,
                        fontFamily = s.uiFont(InterFontFamily),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.accent,
                        maxLines = 1
                    )
                }
            }
        }
    }

    if (showDetails && weather != null) {
        AlertDialog(
            onDismissRequest = { showDetails = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = weatherIconFor(weather.weatherCode),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = s.weatherDetailsTitle,
                        fontFamily = s.uiFont(LoraFontFamily),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = weather.formatPill(s.isBangla),
                        fontFamily = s.uiFont(LoraFontFamily),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    WeatherMetricRow(s.weatherHumidityLabel, "${weather.relativeHumidity}%")
                    WeatherMetricRow(s.weatherWindLabel, "${weather.windSpeedKmh.roundToInt()} km/h")
                    if (weather.sunriseClock().isNotBlank() || weather.sunsetClock().isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.subtleSurface)
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Outlined.WbTwilight, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
                            Text(
                                text = "${s.sunriseLabel} ${weather.sunriseClock().ifBlank { "—" }}  •  ${s.sunsetLabel} ${weather.sunsetClock().ifBlank { "—" }}",
                                fontFamily = s.uiFont(InterFontFamily),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    Text(
                        text = "${s.weatherSourceNote} • ${DateFormatters.time(weather.fetchedAtMs)}",
                        fontFamily = s.uiFont(InterFontFamily),
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onRefresh()
                    showDetails = false
                }) {
                    Icon(Icons.Outlined.Refresh, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(s.refreshLabel, color = palette.accent, fontFamily = s.uiFont(InterFontFamily))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDetails = false }) {
                    Text(s.close, fontFamily = s.uiFont(InterFontFamily))
                }
            }
        )
    }
}

@Composable
private fun WeatherMetricRow(label: String, value: String) {
    val s = LocalAppStrings.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontFamily = s.uiFont(InterFontFamily), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontFamily = InterFontFamily, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
    }
}
