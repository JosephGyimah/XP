package com.jk.expensetracker.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.jk.expensetracker.ui.components.MonthSwitcher
import com.jk.expensetracker.ui.components.ScreenTitle
import com.jk.expensetracker.ui.components.TxRow
import com.jk.expensetracker.util.Dates
import com.jk.expensetracker.util.Money

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivityScreen(vm: AppViewModel, onOpenTx: (Long) -> Unit) {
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
    val byDay = shown.groupBy { it.date }

    Column(Modifier.fillMaxSize()) {
        ScreenTitle("Activity")
        MonthSwitcher(month, vm::shiftMonth)
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            placeholder = { Text("Search notes, categories, names") },
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            singleLine = true,
        )
        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("all" to "All", TxType.EXPENSE to "Money out", TxType.INCOME to "Money in").forEach { (k, label) ->
                FilterChip(selected = filter == k, onClick = { filter = k }, label = { Text(label) })
            }
        }
        if (shown.isEmpty()) {
            Text(
                if (txs.isEmpty()) "No entries in ${Dates.monthLabel(month)}." else "Nothing matches.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
        }
        LazyColumn(contentPadding = PaddingValues(bottom = 88.dp)) {
            byDay.forEach { (date, list) ->
                item(key = "h$date") {
                    val out = list.filter { it.type == TxType.EXPENSE }.sumOf { it.amountMinor }
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 2.dp)) {
                        Text(Dates.dayLabel(date), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                        if (out > 0) Text("-" + Money.format(out, cur), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                items(list, key = { it.id }) { t -> TxRow(t, catById[t.categoryId], cur) { onOpenTx(t.id) } }
            }
        }
    }
}
