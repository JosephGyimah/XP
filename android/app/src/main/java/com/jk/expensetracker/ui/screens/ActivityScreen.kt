package com.jk.expensetracker.ui.screens

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jk.expensetracker.data.TxType
import com.jk.expensetracker.ui.AppViewModel
import com.jk.expensetracker.ui.components.GlassField
import com.jk.expensetracker.ui.components.GlassSwitch
import com.jk.expensetracker.ui.components.Hint
import com.jk.expensetracker.ui.components.MonthSwitcher
import com.jk.expensetracker.ui.components.ScreenTitle
import com.jk.expensetracker.ui.components.SectionCard
import com.jk.expensetracker.ui.components.TabBarSpace
import com.jk.expensetracker.ui.components.TxRow
import com.jk.expensetracker.ui.components.XpIcons
import com.jk.expensetracker.util.Dates
import com.jk.expensetracker.util.Money

@Composable
fun ActivityScreen(vm: AppViewModel, onOpenTx: (Long) -> Unit, onSettings: () -> Unit) {
    val month by vm.month.collectAsStateWithLifecycle()
    val txs by vm.monthTx.collectAsStateWithLifecycle()
    val cats by vm.categories.collectAsStateWithLifecycle()
    val cur by vm.currency.collectAsStateWithLifecycle()
    val catById = remember(cats) { cats.associateBy { it.id } }

    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("all") } // all | expense | income

    val shown = txs.filter { t ->
        (filter == "all" || t.type == filter) &&
            (query.isBlank() || listOfNotNull(t.note, catById[t.categoryId]?.name, t.counterparty, Money.plain(t.amountMinor))
                .any { it.contains(query.trim(), ignoreCase = true) })
    }
    val byDay = shown.groupBy { it.date }.toList()

    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    LazyColumn(Modifier.fillMaxSize().imePadding(), contentPadding = PaddingValues(top = top, bottom = bottom + TabBarSpace)) {
        item(key = "title") { ScreenTitle("Activity", onSettings) }
        item(key = "month") { MonthSwitcher(month, vm::shiftMonth) }
        item(key = "search") {
            GlassField(query, { query = it }, "Search notes, categories, names", Modifier.padding(horizontal = 16.dp, vertical = 6.dp), icon = XpIcons.Search)
        }
        item(key = "filter") {
            GlassSwitch(
                listOf("all" to "All", TxType.EXPENSE to "Money out", TxType.INCOME to "Money in"),
                filter, { filter = it }, Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
        }
        if (shown.isEmpty()) {
            item(key = "empty") {
                SectionCard { Hint(if (txs.isEmpty()) "No entries in ${Dates.monthLabel(month)}." else "Nothing matches.") }
            }
        }
        items(byDay, key = { it.first }) { (date, list) ->
            SectionCard {
                val out = list.filter { it.type == TxType.EXPENSE }.sumOf { it.amountMinor }
                Row(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                    Text(Dates.dayLabel(date), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    if (out > 0) Text("-" + Money.format(out, cur), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                list.forEach { t -> TxRow(t, catById[t.categoryId], cur, showDate = false) { onOpenTx(t.id) } }
            }
        }
    }
}
