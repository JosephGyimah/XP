package com.jk.expensetracker.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jk.expensetracker.data.Tx
import com.jk.expensetracker.data.TxType
import com.jk.expensetracker.ui.AppViewModel
import com.jk.expensetracker.ui.components.AmountCard
import com.jk.expensetracker.ui.components.BackTitle
import com.jk.expensetracker.ui.components.CategoryChips
import com.jk.expensetracker.ui.components.GlassField
import com.jk.expensetracker.ui.components.GlassSwitch
import com.jk.expensetracker.ui.components.Hint
import com.jk.expensetracker.ui.components.PrimaryButton
import com.jk.expensetracker.ui.components.QuietButton
import com.jk.expensetracker.util.Dates
import com.jk.expensetracker.util.Money
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * New entry and Edit entry. Money out comes off its category's budget, so if the category has none yet, Save goes to
 * [CategoryBudgetScreen] first. The form lives above that step: Back from it finds everything still typed in.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditEntryScreen(vm: AppViewModel, id: Long, onDone: () -> Unit) {
    val cats by vm.categories.collectAsStateWithLifecycle()
    val usual by vm.usual.collectAsStateWithLifecycle()
    val cur by vm.currency.collectAsStateWithLifecycle()

    var original by remember { mutableStateOf<Tx?>(null) }
    var filled by rememberSaveable { mutableStateOf(id == 0L) }
    var type by rememberSaveable { mutableStateOf(TxType.EXPENSE) }
    var amount by rememberSaveable { mutableStateOf("") }
    var categoryId by rememberSaveable { mutableStateOf<String?>(null) }
    var date by rememberSaveable { mutableStateOf(Dates.today().toString()) }
    var note by rememberSaveable { mutableStateOf("") }
    var showNote by rememberSaveable { mutableStateOf(false) }
    var budgetStep by rememberSaveable { mutableStateOf(false) }
    var showDate by remember { mutableStateOf(false) }
    var showText by remember { mutableStateOf(false) }
    val amountFocus = remember { FocusRequester() }
    val noteFocus = remember { FocusRequester() }
    var amountError by remember { mutableStateOf<String?>(null) }
    var categoryError by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(false) }

    LaunchedEffect(id) {
        if (id != 0L) {
            val t = vm.getTx(id)
            original = t
            if (t != null && !filled) {
                type = t.type
                amount = Money.plain(t.amountMinor)
                categoryId = t.categoryId
                date = t.date
                note = t.note
                showNote = t.note.isNotBlank()
            }
            filled = true
        } else if (amount.isEmpty()) {
            runCatching { amountFocus.requestFocus() } // a new entry starts with typing the amount
        }
    }

    val category = cats.firstOrNull { it.id == categoryId }

    fun entry(minor: Long): Tx = (original ?: Tx(type = type, amountMinor = minor, categoryId = null, date = "", month = ""))
        .copy(type = type, amountMinor = minor, categoryId = categoryId, date = date, month = date.take(7), note = note.trim())

    fun finish(minor: Long, newBudget: Long? = null) {
        if (saved) return // a second tap while the page closes
        saved = true
        if (id == 0L || original != null) vm.saveTx(entry(minor), newBudget)
        onDone()
    }

    fun save() {
        val minor = Money.parse(amount)
        val out = type == TxType.EXPENSE
        amountError = if (minor == null) "Enter an amount above zero" else null
        categoryError = out && category == null
        if (minor == null || categoryError) return
        // An old entry that stays where it was doesn't ask for a budget.
        val moved = original?.let { it.type != type || it.categoryId != categoryId } ?: true
        if (out && moved && category?.budgetMinor == 0L) budgetStep = true else finish(minor)
    }

    val minor = Money.parse(amount)
    if (budgetStep && minor != null) {
        BackHandler { budgetStep = false }
        CategoryBudgetScreen(vm, categoryId.orEmpty(), onBack = { budgetStep = false }, entry = entry(minor), onSave = { finish(minor, it) })
        return
    }

    // The form scrolls; Save stays put above the keyboard.
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        BackTitle(if (id == 0L) "New entry" else "Edit entry", onDone) {
            original?.let { t -> QuietButton("Delete", { vm.deleteTx(t); onDone() }, color = MaterialTheme.colorScheme.error) }
        }
        if (!filled) return@Column

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            GlassSwitch(
                listOf(TxType.EXPENSE to "Money out", TxType.INCOME to "Money in"),
                type, { if (it != type) { type = it; categoryId = null; categoryError = false } }, Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
            AmountCard(amount, Money.symbol(cur), amountError, amountFocus) { amount = it; amountError = null }
            Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                CategoryChips(cats, type, categoryId, usual) { categoryId = it; categoryError = false }
                if (categoryError) Text("Pick a category", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            }
            Row(Modifier.padding(horizontal = 10.dp)) {
                QuietButton(Dates.dayLabel(date), { showDate = true })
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
            initialSelectedDateMillis = LocalDate.parse(date).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                QuietButton("OK", {
                    state.selectedDateMillis?.let { date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString() }
                    showDate = false
                })
            },
            dismissButton = { QuietButton("Cancel", { showDate = false }, color = MaterialTheme.colorScheme.onSurfaceVariant) },
        ) { DatePicker(state = state) }
    }
}
