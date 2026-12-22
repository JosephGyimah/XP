package com.jk.expensetracker.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jk.expensetracker.data.Tx
import com.jk.expensetracker.data.TxType
import com.jk.expensetracker.ui.AppViewModel
import com.jk.expensetracker.ui.components.BackTitle
import com.jk.expensetracker.ui.components.CategoryChips
import com.jk.expensetracker.ui.components.GlassField
import com.jk.expensetracker.ui.components.GlassSwitch
import com.jk.expensetracker.ui.components.Hint
import com.jk.expensetracker.ui.components.PrimaryButton
import com.jk.expensetracker.ui.components.QuietButton
import com.jk.expensetracker.ui.components.SectionCard
import com.jk.expensetracker.ui.theme.Orange
import com.jk.expensetracker.util.Dates
import com.jk.expensetracker.util.Money
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditEntryScreen(vm: AppViewModel, id: Long, onDone: () -> Unit, onDeleted: (Tx) -> Unit) {
    val cats by vm.categories.collectAsStateWithLifecycle()
    val usual by vm.usual.collectAsStateWithLifecycle()
    val cur by vm.currency.collectAsStateWithLifecycle()

    var original by remember { mutableStateOf<Tx?>(null) }
    var loaded by remember { mutableStateOf(id == 0L) }
    var type by remember { mutableStateOf(TxType.EXPENSE) }
    var amount by remember { mutableStateOf("") }
    var categoryId by remember { mutableStateOf<String?>(null) }
    var date by remember { mutableStateOf(Dates.today()) }
    var note by remember { mutableStateOf("") }
    var showDate by remember { mutableStateOf(false) }
    var showNote by remember { mutableStateOf(false) }
    var showText by remember { mutableStateOf(false) }
    val amountFocus = remember { FocusRequester() }
    val noteFocus = remember { FocusRequester() }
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
                showNote = t.note.isNotBlank()
            }
            loaded = true
        } else {
            runCatching { amountFocus.requestFocus() } // a new entry starts with typing the amount
        }
    }

    fun save() {
        val minor = Money.parse(amount)
        if (minor == null) {
            error = "Enter an amount above zero"
            return
        }
        val base = original ?: Tx(type = type, amountMinor = minor, categoryId = null, date = "", month = "")
        vm.saveTx(
            base.copy(
                type = type, amountMinor = minor, categoryId = categoryId,
                date = date.toString(), month = date.toString().take(7), note = note.trim(),
            ),
        )
        onDone()
    }

    // The form scrolls; Save stays put above the keyboard.
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        BackTitle(if (id == 0L) "New entry" else "Edit entry", onDone) {
            original?.let { t -> QuietButton("Delete", { vm.deleteTx(t); onDeleted(t); onDone() }, color = MaterialTheme.colorScheme.error) }
        }
        if (!loaded) return@Column

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            GlassSwitch(
                listOf(TxType.EXPENSE to "Money out", TxType.INCOME to "Money in"),
                type, { if (it != type) { type = it; categoryId = null } }, Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
            AmountCard(amount, Money.symbol(cur), error, amountFocus) { amount = it; error = null }
            Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) { CategoryChips(cats, type, categoryId, usual) { categoryId = it } }
            Row(Modifier.padding(horizontal = 10.dp)) {
                QuietButton(Dates.dayLabel(date.toString()), { showDate = true })
                if (!showNote) QuietButton("Add note", { showNote = true })
                if (original?.smsBody != null) QuietButton(if (showText) "Hide text" else "Show text", { showText = !showText })
            }
            if (showNote) {
                GlassField(note, { note = it }, "Note", Modifier.padding(horizontal = 16.dp, vertical = 6.dp).focusRequester(noteFocus), singleLine = false)
                LaunchedEffect(Unit) { if (note.isEmpty()) noteFocus.requestFocus() }
            }
            if (showText) Hint(original?.smsBody.orEmpty(), Modifier.padding(horizontal = 24.dp, vertical = 6.dp))
            Spacer(Modifier.height(12.dp))
        }
        PrimaryButton("Save", { save() }, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp))
    }

    if (showDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                QuietButton("OK", {
                    state.selectedDateMillis?.let { date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                    showDate = false
                })
            },
            dismissButton = { QuietButton("Cancel", { showDate = false }, color = MaterialTheme.colorScheme.onSurfaceVariant) },
        ) { DatePicker(state = state) }
    }
}

/** The amount, as big as it deserves. */
@Composable
private fun AmountCard(amount: String, symbol: String, error: String?, focus: FocusRequester, onChange: (String) -> Unit) {
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Start) {
            Text(symbol, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(10.dp))
            BasicTextField(
                value = amount,
                onValueChange = { new -> onChange(new.filter { it.isDigit() || it == '.' || it == ',' }) },
                modifier = Modifier.weight(1f).focusRequester(focus).semantics { contentDescription = "Amount" },
                textStyle = MaterialTheme.typography.displayMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                cursorBrush = SolidColor(Orange),
                decorationBox = { field ->
                    if (amount.isEmpty()) Text("0.00", style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f))
                    field()
                },
            )
        }
        if (error != null) Text(error, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
    }
}
