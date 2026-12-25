package com.example.ui.components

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalJournalPalette
import com.example.ui.theme.fontForText

@Composable
fun PeopleTagsInput(
    people: List<String>,
    suggestions: List<String>,
    onAddPerson: (String) -> Unit,
    onRemovePerson: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalJournalPalette.current
    val s = LocalAppStrings.current
    var input by remember { mutableStateOf("") }

    fun commitInput() {
        input.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .forEach { name ->
                if (people.none { it.equals(name, ignoreCase = true) }) {
                    onAddPerson(name)
                }
            }
        input = ""
    }

    val availableSuggestions = remember(people, suggestions) {
        suggestions.filter { sug -> people.none { it.equals(sug, ignoreCase = true) } }.take(8)
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = s.peopleLabel,
            fontFamily = s.uiFont(InterFontFamily),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (people.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                people.forEach { person ->
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.accentSoft)
                            .border(1.dp, palette.accent.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                            .clickable { onRemovePerson(person) }
                            .padding(horizontal = 9.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Outlined.PersonOutline, contentDescription = null, tint = palette.accent, modifier = Modifier.size(13.dp))
                        Text(
                            text = person,
                            fontFamily = fontForText(person, s.uiFont(InterFontFamily)),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = palette.accent
                        )
                        Icon(Icons.Rounded.Close, contentDescription = s.delete, tint = palette.accent, modifier = Modifier.size(12.dp))
                    }
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text(s.addPersonHint, fontFamily = s.uiFont(InterFontFamily), fontSize = 12.sp) },
                leadingIcon = {
                    Icon(Icons.Outlined.PersonOutline, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(17.dp))
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { commitInput() }),
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = palette.accent, unfocusedBorderColor = palette.hairline),
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { commitInput() }) {
                Icon(Icons.Rounded.Add, contentDescription = s.add, tint = palette.accent)
            }
        }

        if (availableSuggestions.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                availableSuggestions.forEach { name ->
                    Text(
                        text = "+ $name",
                        fontFamily = fontForText(name, s.uiFont(InterFontFamily)),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.subtleSurface)
                            .border(1.dp, palette.hairline, RoundedCornerShape(8.dp))
                            .clickable { onAddPerson(name) }
                            .padding(horizontal = 9.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun PeoplePillsRow(
    people: List<String>,
    modifier: Modifier = Modifier
) {
    if (people.isEmpty()) return
    val palette = LocalJournalPalette.current
    val s = LocalAppStrings.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        people.forEach { person ->
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(palette.accentSoft)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Outlined.PersonOutline, contentDescription = null, tint = palette.accent, modifier = Modifier.size(12.dp))
                Text(
                    text = person,
                    fontFamily = fontForText(person, s.uiFont(InterFontFamily)),
                    fontSize = 11.sp,
                    color = palette.accent
                )
            }
        }
    }
}
