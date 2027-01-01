package com.example.ui.screens.journey

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AltRoute
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.model.Journey
import com.example.data.service.LocationHelper
import com.example.ui.components.DateFormatters
import com.example.ui.components.LocationPickerDialog
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalJournalPalette
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.NotebookCoverPalettes
import com.example.ui.theme.findCoverPalette
import com.example.ui.theme.fontForText
import kotlinx.coroutines.launch

@Composable
fun JournalTreeCard(
    journey: Journey,
    onOpen: () -> Unit,
    onViewOnMap: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalJournalPalette.current
    val s = LocalAppStrings.current
    val cover = findCoverPalette(journey.coverHex)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, palette.hairline, RoundedCornerShape(14.dp))
            .clickable(onClick = onOpen)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .size(width = 4.dp, height = 38.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(cover.coverColor)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = journey.title,
                        fontFamily = fontForText(journey.title, s.uiFont(LoraFontFamily)),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (journey.subtitle.isNotBlank()) {
                        Text(
                            text = journey.subtitle,
                            fontFamily = fontForText(journey.subtitle, s.uiFont(InterFontFamily)),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Outlined.Edit, contentDescription = s.edit, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Outlined.Delete, contentDescription = s.delete, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                }
            }

            // Route preview line: Start -> Stops -> Destination
            val startTxt = journey.startLabel.ifBlank { journey.nodes.firstOrNull()?.placeName.orEmpty() }
            val destTxt = journey.destinationLabel.ifBlank { journey.nodes.lastOrNull()?.placeName.orEmpty() }
            if (startTxt.isNotBlank() || destTxt.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.subtleSurface)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(palette.accent))
                    Text(
                        text = startTxt.ifBlank { "—" },
                        fontFamily = fontForText(startTxt, s.uiFont(InterFontFamily)),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Text("→", color = palette.accent, fontSize = 12.sp)
                    Text(
                        text = destTxt.ifBlank { "—" },
                        fontFamily = fontForText(destTxt, s.uiFont(InterFontFamily)),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
            }

            HorizontalDivider(thickness = 1.dp, color = palette.hairline)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val stopWord = if (journey.nodes.size == 1) s.stopsSingular else s.stopsPlural
                Text(
                    text = "${journey.nodes.size} $stopWord • ${DateFormatters.shortDate(journey.startedAt)}",
                    fontFamily = s.uiFont(InterFontFamily),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = onViewOnMap,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Outlined.Map, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(s.viewRouteOnMap, fontFamily = s.uiFont(InterFontFamily), fontSize = 12.sp, color = palette.accent, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
fun JournalTreeEmptyCard(
    onCreateJourney: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalJournalPalette.current
    val s = LocalAppStrings.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 42.dp, start = 20.dp, end = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, palette.hairline, RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.AltRoute, contentDescription = null, tint = palette.accent, modifier = Modifier.size(30.dp))
        }
        Text(
            text = s.journalTreeEmptyTitle,
            fontFamily = s.uiFont(LoraFontFamily),
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = s.journalTreeEmptyBody,
            fontFamily = s.uiFont(InterFontFamily),
            fontSize = 13.sp,
            lineHeight = 20.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(2.dp))
        Button(
            onClick = onCreateJourney,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = MaterialTheme.colorScheme.onPrimary),
            modifier = Modifier.height(48.dp).testTag("create_journey_button")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(s.newJourney, fontFamily = s.uiFont(InterFontFamily), fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun CreateEditJourneyDialog(
    initialJourney: Journey? = null,
    onDismiss: () -> Unit,
    onSave: (title: String, subtitle: String, startLabel: String, destLabel: String, coverHex: String) -> Unit,
    onCreateFromLfe201: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val palette = LocalJournalPalette.current
    val s = LocalAppStrings.current
    var title by remember { mutableStateOf(initialJourney?.title ?: "") }
    var subtitle by remember { mutableStateOf(initialJourney?.subtitle ?: "") }
    var startLabel by remember { mutableStateOf(initialJourney?.startLabel ?: "") }
    var destLabel by remember { mutableStateOf(initialJourney?.destinationLabel ?: "") }
    var coverHex by remember { mutableStateOf(initialJourney?.coverHex ?: NotebookCoverPalettes[1].coverHex) }
    var activeGpsTarget by remember { mutableStateOf<String?>(null) } // "start" or "dest"
    var activeMapTarget by remember { mutableStateOf<String?>(null) } // "start" or "dest"
    var fetchingField by remember { mutableStateOf<String?>(null) }
    var gpsStatus by remember { mutableStateOf<String?>(null) }

    fun fetchForField(target: String) {
        fetchingField = target
        gpsStatus = null
        scope.launch {
            LocationHelper.getLastKnownLocation(context)
                .onSuccess { loc ->
                    if (target == "start") startLabel = loc.placeName
                    else destLabel = loc.placeName
                }
                .onFailure { err ->
                    gpsStatus = err.localizedMessage ?: s.waitingForGps
                }
            fetchingField = null
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val ok = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        val target = activeGpsTarget
        if (ok && target != null) {
            fetchForField(target)
        } else {
            gpsStatus = s.locationDeniedMsg
        }
        activeGpsTarget = null
    }

    fun requestGps(target: String) {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (fine || coarse) fetchForField(target)
        else {
            activeGpsTarget = target
            permLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialJourney == null) s.newJourney else s.editJourney,
                fontFamily = s.uiFont(LoraFontFamily)
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (initialJourney == null && onCreateFromLfe201 != null) {
                    OutlinedButton(
                        onClick = onCreateFromLfe201,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("create_from_lfe201_button")
                    ) {
                        Icon(Icons.Outlined.Explore, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(s.createFromLfe201, fontFamily = s.uiFont(InterFontFamily), fontSize = 12.sp, color = palette.accent, fontWeight = FontWeight.SemiBold)
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(s.journeyTitleLabel, fontFamily = s.uiFont(InterFontFamily)) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = palette.accent, unfocusedBorderColor = palette.hairline),
                    modifier = Modifier.fillMaxWidth().testTag("journey_title_input")
                )
                OutlinedTextField(
                    value = subtitle,
                    onValueChange = { subtitle = it },
                    label = { Text(s.journeySubtitleLabel, fontFamily = s.uiFont(InterFontFamily)) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = palette.accent, unfocusedBorderColor = palette.hairline),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = startLabel,
                    onValueChange = { startLabel = it },
                    label = { Text(s.startLocationLabel, fontFamily = s.uiFont(InterFontFamily)) },
                    singleLine = true,
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { requestGps("start") }, modifier = Modifier.testTag("journey_start_gps_button")) {
                                if (fetchingField == "start") {
                                    CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp, color = palette.accent)
                                } else {
                                    Icon(Icons.Outlined.MyLocation, contentDescription = s.useCurrentGps, tint = palette.accent, modifier = Modifier.size(18.dp))
                                }
                            }
                            IconButton(onClick = { activeMapTarget = "start" }, modifier = Modifier.testTag("journey_start_map_button")) {
                                Icon(Icons.Outlined.Map, contentDescription = s.searchPlaceHint, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            }
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = palette.accent, unfocusedBorderColor = palette.hairline),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = destLabel,
                    onValueChange = { destLabel = it },
                    label = { Text(s.destinationLabel, fontFamily = s.uiFont(InterFontFamily)) },
                    singleLine = true,
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { requestGps("dest") }, modifier = Modifier.testTag("journey_dest_gps_button")) {
                                if (fetchingField == "dest") {
                                    CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp, color = palette.accent)
                                } else {
                                    Icon(Icons.Outlined.MyLocation, contentDescription = s.useCurrentGps, tint = palette.accent, modifier = Modifier.size(18.dp))
                                }
                            }
                            IconButton(onClick = { activeMapTarget = "dest" }, modifier = Modifier.testTag("journey_dest_map_button")) {
                                Icon(Icons.Outlined.Map, contentDescription = s.searchPlaceHint, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            }
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = palette.accent, unfocusedBorderColor = palette.hairline),
                    modifier = Modifier.fillMaxWidth()
                )
                gpsStatus?.let { msg ->
                    Text(msg, fontSize = 11.sp, color = MaterialTheme.colorScheme.error)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NotebookCoverPalettes.forEach { swatch ->
                        val selected = swatch.coverHex.equals(coverHex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(swatch.coverColor)
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) palette.accent else palette.hairline,
                                    shape = CircleShape
                                )
                                .clickable { coverHex = swatch.coverHex }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (title.isNotBlank()) {
                        onSave(title, subtitle, startLabel, destLabel, coverHex)
                    }
                },
                enabled = title.isNotBlank()
            ) {
                Text(s.save, fontFamily = s.uiFont(InterFontFamily), color = palette.accent, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(s.cancel, fontFamily = s.uiFont(InterFontFamily))
            }
        }
    )

    activeMapTarget?.let { target ->
        LocationPickerDialog(
            initialName = if (target == "start") startLabel else destLabel,
            initialLat = LocationHelper.DHAKA_DEFAULT_LAT,
            initialLon = LocationHelper.DHAKA_DEFAULT_LON,
            onDismiss = { activeMapTarget = null },
            onConfirm = { placeName, _, _ ->
                if (target == "start") startLabel = placeName
                else destLabel = placeName
                activeMapTarget = null
            }
        )
    }
}
