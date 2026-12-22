package com.jk.expensetracker.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jk.expensetracker.data.Category
import com.jk.expensetracker.data.Tx
import com.jk.expensetracker.data.TxType
import com.jk.expensetracker.ui.AppViewModel
import com.jk.expensetracker.ui.components.BackTitle
import com.jk.expensetracker.ui.components.CategoryChips
import com.jk.expensetracker.ui.components.GlassButton
import com.jk.expensetracker.ui.components.GlassSwitch
import com.jk.expensetracker.ui.components.Hint
import com.jk.expensetracker.ui.components.PrimaryButton
import com.jk.expensetracker.ui.components.QuietButton
import com.jk.expensetracker.ui.components.SectionCard
import com.jk.expensetracker.ui.theme.incomeColor
import com.jk.expensetracker.util.Dates
import com.jk.expensetracker.util.Money

/** Entries read from texts wait here until the user saves or skips them. */
@Composable
fun ReviewScreen(vm: AppViewModel, onBack: () -> Unit) {
    val pending by vm.pending.collectAsStateWithLifecycle()
    val cats by vm.categories.collectAsStateWithLifecycle()
    val cur by vm.currency.collectAsStateWithLifecycle()

    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = top, bottom = bottom + 24.dp)) {
        item(key = "title") {
            BackTitle("Check texts", onBack) { if (pending.size > 1) QuietButton("Save all", { vm.confirmAll() }) }
        }
        item(key = "hint") {
            if (pending.isEmpty()) SectionCard { Hint("Nothing to check. New Mobile Money and bank texts show up here.") }
            else Hint("Check each one, pick a category and save. Skipped texts won't be added again.", Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
        }
        items(pending, key = { it.id }) { tx -> ReviewCard(tx, cats, cur, vm) }
    }
}

@Composable
private fun ReviewCard(tx: Tx, cats: List<Category>, cur: String, vm: AppViewModel) {
    var type by remember(tx.id) { mutableStateOf(tx.type) }
    var categoryId by remember(tx.id) { mutableStateOf(tx.categoryId) }
    var showText by remember(tx.id) { mutableStateOf(false) }
    val income = type == TxType.INCOME

    SectionCard {
        Text(
            (if (income) "+" else "-") + Money.format(tx.amountMinor, cur),
            style = MaterialTheme.typography.displaySmall,
            color = if (income) incomeColor() else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
        Hint(listOfNotNull(tx.counterparty, Dates.dayLabel(tx.date), tx.smsSender).joinToString(" · "))
        Spacer(Modifier.height(12.dp))
        GlassSwitch(
            listOf(TxType.EXPENSE to "Money out", TxType.INCOME to "Money in"),
            type, { if (it != type) { type = it; categoryId = null } },
        )
        Spacer(Modifier.height(10.dp))
        CategoryChips(cats, type, categoryId) { categoryId = it }
        QuietButton(if (showText) "Hide text" else "Show text", { showText = !showText })
        if (showText) Hint(tx.smsBody.orEmpty(), Modifier.padding(bottom = 10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassButton("Skip", { vm.dismiss(tx) }, Modifier.weight(1f))
            PrimaryButton("Save", { vm.confirm(tx, categoryId, type) }, Modifier.weight(1f))
        }
    }
}
