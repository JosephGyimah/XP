package com.jk.expensetracker.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jk.expensetracker.data.Tx
import com.jk.expensetracker.data.TxType
import com.jk.expensetracker.ui.AppViewModel
import com.jk.expensetracker.ui.components.CategoryChips
import com.jk.expensetracker.util.Dates
import com.jk.expensetracker.util.Money
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditEntryScreen(vm: AppViewModel, id: Long, onDone: () -> Unit, onDeleted: (Tx) -> Unit) {
    val cats by vm.categories.collectAsStateWithLifecycle()
    val cur by vm.currency.collectAsStateWithLifecycle()

    var original by remember { mutableStateOf<Tx?>(null) }
    var loaded by remember { mutableStateOf(id == 0L) }
    var type by remember { mutableStateOf(TxType.EXPENSE) }
    var amount by remember { mutableStateOf("") }
    var categoryId by remember { mutableStateOf<String?>(null) }
    var date by remember { mutableStateOf(Dates.today()) }
    var note by remember { mutableStateOf("") }
    var showDate by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(id) {
        if (id != 0L) {
            vm.getTx(id)?.let { t ->
                original = t
                type = t.type
                amount = Money.plain(t.amountMinor)
                categoryId = t.categoryId
                date = LocalDate.parse(t.date)
                note = t.note
            }
            loaded = true
        }
    }

    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())) {
        Row(Modifier.padding(top = 8.dp, start = 4.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            IconButton(onClick = onDone) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            Text(if (id == 0L) "New entry" else "Edit entry", style = MaterialTheme.typography.titleLarge)
        }
        if (!loaded) return@Column

        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = type == TxType.EXPENSE, onClick = { type = TxType.EXPENSE; categoryId = null }, label = { Text("Money out") })
                FilterChip(selected = type == TxType.INCOME, onClick = { type = TxType.INCOME; categoryId = null }, label = { Text("Money in") })
            }
            OutlinedTextField(
                value = amount,
                onValueChange = { amount = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }; error = null },
                label = { Text("Amount (${Money.symbol(cur)})") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                isError = error != null,
                supportingText = if (error != null) { { Text(error.orEmpty()) } } else null,
                modifier = Modifier.fillMaxWidth(),
            )
            Text("Category", style = MaterialTheme.typography.labelLarge)
            CategoryChips(cats, type, categoryId) { categoryId = it }
            OutlinedButton(onClick = { showDate = true }) {
                Icon(Icons.Filled.DateRange, null)
                Text("  " + Dates.dayLabel(date.toString()) + " " + date.year)
            }
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note (optional)") },
                modifier = Modifier.fillMaxWidth(),
            )
            original?.smsBody?.let { body ->
                Text("From the text", style = MaterialTheme.typography.labelLarge)
                Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = {
                    val minor = Money.parse(amount)
                    if (minor == null) {
                        error = "Enter an amount above zero"
                    } else {
                        val base = original ?: Tx(type = type, amountMinor = minor, categoryId = null, date = "", month = "")
                        vm.saveTx(
                            base.copy(
                                type = type, amountMinor = minor, categoryId = categoryId,
                                date = date.toString(), month = date.toString().take(7), note = note.trim(),
                            ),
                        )
                        onDone()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Save") }
            original?.let { t ->
                TextButton(
                    onClick = { vm.deleteTx(t); onDeleted(t); onDone() },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Delete entry", color = MaterialTheme.colorScheme.error) }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                    showDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDate = false }) { Text("Cancel") } },
        ) { DatePicker(state = state) }
    }
}
