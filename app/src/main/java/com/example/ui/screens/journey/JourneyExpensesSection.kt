package com.example.ui.screens.journey

import android.app.DatePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.ExpenseCategory
import com.example.data.model.Journey
import com.example.data.model.JourneyNode
import com.example.data.model.TripExpense
import com.example.data.service.PdfBookExporter
import com.example.ui.components.DateFormatters
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalJournalPalette
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.fontForText
import java.util.Calendar
import java.util.UUID

@Composable
fun expenseCategoryLabel(cat: ExpenseCategory): String {
    val s = LocalAppStrings.current
    return when (cat) {
        ExpenseCategory.TRANSPORT -> s.catTransport
        ExpenseCategory.FOOD -> s.catFood
        ExpenseCategory.STAY -> s.catStay
        ExpenseCategory.TICKET -> s.catTicket
        ExpenseCategory.OTHER -> s.catOther
    }
}

@Composable
fun JourneyExpensesSection(
    journey: Journey,
    onAddClick: () -> Unit,
    onEditExpense: (TripExpense) -> Unit,
    onDeleteExpense: (TripExpense) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalJournalPalette.current
    val s = LocalAppStrings.current
    val expenses = journey.expenses
    val totalBdt = remember(expenses) { expenses.sumOf { it.amountBdt } }
    val uniquePayers = remember(expenses) {
        expenses.map { it.payerName.trim() }.filter { it.isNotEmpty() }.distinct()
    }
    val nodePeople = remember(journey.nodes) {
        journey.nodes.flatMap { it.people }.distinct()
    }
    val suggestedPeopleCount = remember(uniquePayers, nodePeople) {
        maxOf(1, (uniquePayers + nodePeople).distinct().size)
    }
    var splitCount by remember(journey.id) { mutableIntStateOf(suggestedPeopleCount) }
    val nodeById = remember(journey.nodes) { journey.nodes.associateBy { it.id } }

    if (expenses.isEmpty()) {
        Box(
            modifier = modifier.fillMaxSize().padding(36.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    Icons.Outlined.ReceiptLong,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.size(40.dp)
                )
                Text(s.noExpensesTitle, fontFamily = s.uiFont(LoraFontFamily), fontSize = 20.sp, fontWeight = FontWeight.Medium)
                Text(s.noExpensesBody, fontFamily = s.uiFont(InterFontFamily), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(6.dp))
                Button(
                    onClick = onAddClick,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = MaterialTheme.colorScheme.onPrimary),
                    modifier = Modifier.height(48.dp).testTag("add_first_expense_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(s.addExpense, fontFamily = s.uiFont(InterFontFamily), fontWeight = FontWeight.SemiBold)
                }
            }
        }
        return
    }

    val categoryTotals = remember(expenses) {
        ExpenseCategory.entries.mapNotNull { cat ->
            val sum = expenses.filter { it.category == cat }.sumOf { it.amountBdt }
            if (sum > 0.0) cat to sum else null
        }.sortedByDescending { it.second }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Total & Equal Split Summary Card
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.paperSurface,
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .border(1.dp, palette.hairline, RoundedCornerShape(14.dp))
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (s.isBangla) s.totalTripCost else s.totalTripCost.uppercase(),
                            fontFamily = s.uiFont(InterFontFamily),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = if (s.isBangla) 0.sp else 1.2.sp,
                            color = palette.accent
                        )
                        Text(
                            text = "৳ ${PdfBookExporter.formatBdt(totalBdt)}",
                            fontFamily = LoraFontFamily,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    HorizontalDivider(thickness = 1.dp, color = palette.hairline)

                    // Equal Friend Split stepper
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(s.splitPerPerson, fontFamily = s.uiFont(InterFontFamily), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = "৳ ${PdfBookExporter.formatBdt(totalBdt / splitCount.coerceAtLeast(1))}",
                                fontFamily = LoraFontFamily,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.accent
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.subtleSurface)
                                .border(1.dp, palette.hairline, RoundedCornerShape(10.dp))
                        ) {
                            IconButton(onClick = { if (splitCount > 1) splitCount-- }) {
                                Icon(Icons.Rounded.Remove, contentDescription = "Decrease people", modifier = Modifier.size(18.dp))
                            }
                            Text(
                                text = "$splitCount ${s.peopleCountLabel}",
                                fontFamily = s.uiFont(InterFontFamily),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                            IconButton(onClick = { if (splitCount < 50) splitCount++ }) {
                                Icon(Icons.Rounded.Add, contentDescription = "Increase people", modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    if (categoryTotals.isNotEmpty()) {
                        HorizontalDivider(thickness = 1.dp, color = palette.hairline)
                        Text(
                            text = if (s.isBangla) s.categoryBreakdown else s.categoryBreakdown.uppercase(),
                            fontFamily = s.uiFont(InterFontFamily),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = if (s.isBangla) 0.sp else 1.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        categoryTotals.forEach { (cat, amount) ->
                            val frac = if (totalBdt > 0.0) (amount / totalBdt).toFloat().coerceIn(0f, 1f) else 0f
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(expenseCategoryLabel(cat), fontFamily = s.uiFont(InterFontFamily), fontSize = 12.sp)
                                    Text(
                                        text = "৳ ${PdfBookExporter.formatBdt(amount)} • ${(frac * 100).toInt()}%",
                                        fontFamily = InterFontFamily,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { frac },
                                    color = palette.accent,
                                    trackColor = palette.accentSoft,
                                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
                                )
                            }
                        }
                    }

                    if (uniquePayers.isNotEmpty()) {
                        HorizontalDivider(thickness = 1.dp, color = palette.hairline)
                        Text(
                            text = s.paidByLabel,
                            fontFamily = s.uiFont(InterFontFamily),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            uniquePayers.forEach { payer ->
                                val paidSum = expenses.filter { it.payerName.equals(payer, ignoreCase = true) }.sumOf { it.amountBdt }
                                Column(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(palette.subtleSurface)
                                        .border(1.dp, palette.hairline, RoundedCornerShape(8.dp))
                                        .padding(horizontal = 10.dp, vertical = 7.dp)
                                ) {
                                    Text(payer, fontFamily = fontForText(payer, s.uiFont(InterFontFamily)), fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                    Text("৳ ${PdfBookExporter.formatBdt(paidSum)}", fontFamily = InterFontFamily, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.accent)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Individual Expense Rows
        items(expenses, key = { it.id }) { exp ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .border(1.dp, palette.hairline, RoundedCornerShape(12.dp))
            ) {
                Row(
                    modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = expenseCategoryLabel(exp.category),
                                fontFamily = s.uiFont(InterFontFamily),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.accent,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(palette.accentSoft)
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                            Text(
                                text = DateFormatters.shortDate(exp.spentAt),
                                fontFamily = InterFontFamily,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (exp.note.isNotBlank()) {
                            Text(
                                text = exp.note,
                                fontFamily = fontForText(exp.note, s.uiFont(InterFontFamily)),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        val subMeta = buildString {
                            nodeById[exp.nodeId]?.title?.let { append(it) }
                            if (exp.payerName.isNotBlank()) {
                                if (isNotEmpty()) append(" • ")
                                append("${s.paidByLabel}: ${exp.payerName}")
                            }
                        }
                        if (subMeta.isNotBlank()) {
                            Text(
                                text = subMeta,
                                fontFamily = fontForText(subMeta, s.uiFont(InterFontFamily)),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Text(
                        text = "৳ ${PdfBookExporter.formatBdt(exp.amountBdt)}",
                        fontFamily = LoraFontFamily,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                    IconButton(onClick = { onEditExpense(exp) }) {
                        Icon(Icons.Outlined.Edit, contentDescription = s.editExpense, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { onDeleteExpense(exp) }) {
                        Icon(Icons.Outlined.Delete, contentDescription = s.deleteExpenseTitle, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun TripExpenseEditorDialog(
    journeyId: String,
    nodes: List<JourneyNode>,
    payerSuggestions: List<String>,
    existing: TripExpense?,
    onDismiss: () -> Unit,
    onSave: (TripExpense) -> Unit
) {
    val context = LocalContext.current
    val palette = LocalJournalPalette.current
    val s = LocalAppStrings.current

    var category by remember { mutableStateOf(existing?.category ?: ExpenseCategory.TRANSPORT) }
    var amountText by remember { mutableStateOf(existing?.amountBdt?.let { PdfBookExporter.formatBdt(it).replace(",", "") } ?: "") }
    var selectedNodeId by remember { mutableStateOf(existing?.nodeId) }
    var payerName by remember { mutableStateOf(existing?.payerName ?: "") }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    var spentAt by remember { mutableLongStateOf(existing?.spentAt ?: System.currentTimeMillis()) }

    fun pickDate() {
        val cal = Calendar.getInstance().apply { timeInMillis = spentAt }
        DatePickerDialog(context, { _, y, m, d ->
            cal.set(y, m, d)
            spentAt = cal.timeInMillis
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
    }

    val parsedAmount = amountText.toDoubleOrNull()
    val canSave = parsedAmount != null && parsedAmount > 0.0

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 24.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .border(1.dp, palette.hairline, RoundedCornerShape(16.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (existing == null) s.addExpense else s.editExpense,
                        fontFamily = s.uiFont(LoraFontFamily),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = s.close)
                    }
                }

                // Category chips
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ExpenseCategory.entries.forEach { cat ->
                        val active = category == cat
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) palette.accentSoft else palette.subtleSurface)
                                .border(1.dp, if (active) palette.accent else palette.hairline, RoundedCornerShape(8.dp))
                                .clickable { category = cat }
                                .padding(horizontal = 12.dp, vertical = 9.dp)
                        ) {
                            Text(
                                text = expenseCategoryLabel(cat),
                                fontFamily = s.uiFont(InterFontFamily),
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (active) palette.accent else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { raw -> amountText = raw.filter { it.isDigit() || it == '.' } },
                    label = { Text(s.amountBdtLabel, fontFamily = s.uiFont(InterFontFamily)) },
                    prefix = { Text("৳ ", color = palette.accent, fontWeight = FontWeight.SemiBold) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = palette.accent, unfocusedBorderColor = palette.hairline),
                    modifier = Modifier.fillMaxWidth().testTag("expense_amount_input")
                )

                OutlinedTextField(
                    value = payerName,
                    onValueChange = { payerName = it },
                    label = { Text(s.payerNameLabel, fontFamily = s.uiFont(InterFontFamily)) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = palette.accent, unfocusedBorderColor = palette.hairline),
                    modifier = Modifier.fillMaxWidth()
                )

                if (payerSuggestions.isNotEmpty()) {
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        payerSuggestions.take(8).forEach { name ->
                            Text(
                                text = name,
                                fontFamily = fontForText(name, s.uiFont(InterFontFamily)),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(palette.subtleSurface)
                                    .border(1.dp, palette.hairline, RoundedCornerShape(8.dp))
                                    .clickable { payerName = name }
                                    .padding(horizontal = 9.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(s.expenseNoteLabel, fontFamily = s.uiFont(InterFontFamily)) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = palette.accent, unfocusedBorderColor = palette.hairline),
                    modifier = Modifier.fillMaxWidth()
                )

                if (nodes.isNotEmpty()) {
                    Text(s.linkedStopLabel, fontFamily = s.uiFont(InterFontFamily), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selectedNodeId == null) palette.accentSoft else palette.subtleSurface)
                                .border(1.dp, if (selectedNodeId == null) palette.accent else palette.hairline, RoundedCornerShape(8.dp))
                                .clickable { selectedNodeId = null }
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Text(s.noLinkedStop, fontFamily = s.uiFont(InterFontFamily), fontSize = 11.sp)
                        }
                        nodes.forEach { n ->
                            val active = selectedNodeId == n.id
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) palette.accentSoft else palette.subtleSurface)
                                    .border(1.dp, if (active) palette.accent else palette.hairline, RoundedCornerShape(8.dp))
                                    .clickable { selectedNodeId = n.id }
                                    .padding(horizontal = 10.dp, vertical = 7.dp)
                            ) {
                                Text(n.title, fontFamily = fontForText(n.title, s.uiFont(InterFontFamily)), fontSize = 11.sp, maxLines = 1)
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, palette.hairline, RoundedCornerShape(8.dp))
                        .clickable { pickDate() }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Outlined.CalendarToday, contentDescription = null, tint = palette.accent, modifier = Modifier.size(15.dp))
                    Text(DateFormatters.fullDate(spentAt), fontFamily = InterFontFamily, fontSize = 12.sp)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = onDismiss, modifier = Modifier.weight(1f).height(48.dp)) {
                        Text(s.cancel, fontFamily = s.uiFont(InterFontFamily))
                    }
                    Button(
                        onClick = {
                            if (parsedAmount != null && parsedAmount > 0.0) {
                                onSave(
                                    TripExpense(
                                        id = existing?.id ?: "exp_${UUID.randomUUID().toString().take(8)}",
                                        journeyId = journeyId,
                                        nodeId = selectedNodeId,
                                        category = category,
                                        amountBdt = parsedAmount,
                                        payerName = payerName.trim(),
                                        note = note.trim(),
                                        spentAt = spentAt
                                    )
                                )
                            }
                        },
                        enabled = canSave,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = MaterialTheme.colorScheme.onPrimary),
                        modifier = Modifier.weight(1.4f).height(48.dp).testTag("save_expense_button")
                    ) {
                        Text(s.save, fontFamily = s.uiFont(InterFontFamily), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
