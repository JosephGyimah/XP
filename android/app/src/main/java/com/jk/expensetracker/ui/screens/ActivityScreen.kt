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
import androidx.compose.runtime.key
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
import com.jk.expensetracker.ui.components.GlassIconButton
import com.jk.expensetracker.ui.components.GlassSwitch
import com.jk.expensetracker.ui.components.Hint
import com.jk.expensetracker.ui.components.MonthTitle
import com.jk.expensetracker.ui.components.SectionCard
import com.jk.expensetracker.ui.components.TabBarSpace
import com.jk.expensetracker.ui.components.TxRow
import com.jk.expensetracker.ui.components.XpIcons
import com.jk.expensetracker.util.Dates
import com.jk.expensetracker.util.Money

/** The month's entries, and nothing else until you tap search. Hold an entry to edit or delete it. */
@Composable
fun ActivityScreen(vm: AppViewModel, onOpenTx: (Long) -> Unit) {
    val month by vm.month.collectAsStateWithLifecycle()
    val txs by vm.monthTx.collectAsStateWithLifecycle()
    val cats by vm.categories.collectAsStateWithLifecycle()
    val cur by vm.currency.collectAsStateWithLifecycle()
    val catById = remember(cats) { cats.associateBy { it.id } }

    var searching by rememberSaveable { mutableStateOf(false) }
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
        item(key = "title") {
            MonthTitle(month, vm::setMonth) {
                if (searching) GlassIconButton(XpIcons.Close, "Close search", { searching = false; query = ""; filter = "all" })
                else GlassIconButton(XpIcons.Search, "Search", { searching = true })
            }
        }
        if (searching) item(key = "search") {
            GlassField(query, { query = it }, "Search", Modifier.padding(horizontal = 16.dp, vertical = 6.dp), icon = XpIcons.Search)
            GlassSwitch(
                listOf("all" to "All", TxType.EXPENSE to "Money out", TxType.INCOME to "Money in"),
                filter, { filter = it }, Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
        }
        if (shown.isEmpty()) item(key = "empty") {
            Hint(if (txs.isEmpty()) "Nothing here yet. Tap + to add an entry." else "Nothing matches.", Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
        }
        items(byDay, key = { it.first }) { (date, list) ->
            SectionCard(pad = 14.dp) {
                val out = list.filter { it.type == TxType.EXPENSE }.sumOf { it.amountMinor }
                Row(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                    val dim = MaterialTheme.colorScheme.onSurfaceVariant
                    Text(Dates.dayLabel(date), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = dim)
                    if (out > 0 && list.size > 1) Text(Money.format(out, cur), style = MaterialTheme.typography.labelLarge, color = dim)
                }
                list.forEach { t -> key(t.id) { TxRow(t, catById[t.categoryId], cur, onEdit = { onOpenTx(t.id) }, onDelete = { vm.deleteTx(t) }) } }
            }
        }
    }
}
