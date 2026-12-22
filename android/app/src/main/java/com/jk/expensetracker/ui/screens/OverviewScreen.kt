package com.jk.expensetracker.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jk.expensetracker.data.SubStatus
import com.jk.expensetracker.data.TxType
import com.jk.expensetracker.sms.SubscriptionParser
import com.jk.expensetracker.ui.AppViewModel
import com.jk.expensetracker.ui.components.BarChart
import com.jk.expensetracker.ui.components.BarGroup
import com.jk.expensetracker.ui.components.Dot
import com.jk.expensetracker.ui.components.Figure
import com.jk.expensetracker.ui.components.MeterBar
import com.jk.expensetracker.ui.components.MonthSwitcher
import com.jk.expensetracker.ui.components.ScreenTitle
import com.jk.expensetracker.ui.components.SectionCard
import com.jk.expensetracker.ui.components.TxRow
import com.jk.expensetracker.ui.components.catColor
import com.jk.expensetracker.ui.theme.Orange
import com.jk.expensetracker.ui.theme.incomeColor
import com.jk.expensetracker.ui.theme.warnColor
import com.jk.expensetracker.util.Dates
import com.jk.expensetracker.util.Money

@Composable
fun OverviewScreen(
    vm: AppViewModel,
    onReview: () -> Unit,
    onOpenTx: (Long) -> Unit,
    onSeeAll: () -> Unit,
    onSubscriptions: () -> Unit,
) {
    val month by vm.month.collectAsStateWithLifecycle()
    val txs by vm.monthTx.collectAsStateWithLifecycle()
    val cats by vm.categories.collectAsStateWithLifecycle()
    val cur by vm.currency.collectAsStateWithLifecycle()
    val pendingCount by vm.pendingCount.collectAsStateWithLifecycle()
    val subs by vm.subscriptions.collectAsStateWithLifecycle()
    val catById = remember(cats) { cats.associateBy { it.id } }

    val spent = txs.filter { it.type == TxType.EXPENSE }.sumOf { it.amountMinor }
    val income = txs.filter { it.type == TxType.INCOME }.sumOf { it.amountMinor }
    val budget = cats.filter { it.kind == TxType.EXPENSE }.sumOf { it.budgetMinor }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 88.dp)) {
        ScreenTitle("Overview")
        MonthSwitcher(month, vm::shiftMonth)

        if (pendingCount > 0) {
            Card(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
            ) {
                Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (pendingCount == 1) "1 transaction text to check" else "$pendingCount transaction texts to check",
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    Button(onClick = onReview) { Text("Review") }
                }
            }
        }

        val liveSubs = subs.filter { it.status != SubStatus.CANCELLED }
        if (liveSubs.isNotEmpty()) {
            val perMonth = liveSubs.sumOf { SubscriptionParser.monthlyMinor(it.priceMinor, it.period) }
            Card(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
            ) {
                Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (liveSubs.size == 1) "1 airtime subscription" else "${liveSubs.size} airtime subscriptions",
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (perMonth > 0) {
                            Text(
                                "About ${Money.format(perMonth, cur)} a month",
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                    Button(onClick = onSubscriptions) { Text("See") }
                }
            }
        }

        // Spent vs budget
        SectionCard(title = "Spent this month") {
            Text(Money.format(spent, cur), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.SemiBold)
            if (budget > 0) {
                Spacer(Modifier.height(10.dp))
                MeterBar(spent, budget, MaterialTheme.colorScheme.primary, over = spent > budget, overColor = warnColor())
                Spacer(Modifier.height(6.dp))
                val left = budget - spent
                Text(
                    if (left >= 0) "${Money.format(left, cur)} left of ${Money.format(budget, cur)}"
                    else "Over budget by ${Money.format(-left, cur)}",
                    color = if (left >= 0) MaterialTheme.colorScheme.onSurfaceVariant else warnColor(),
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (month == Dates.thisMonth() && left > 0) {
                    val daysLeft = Dates.daysIn(month) - Dates.today().dayOfMonth + 1
                    Text(
                        "About ${Money.format(left / daysLeft, cur)} a day for the rest of the month",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            } else {
                Text("Set monthly budgets in Budgets to track how much is left.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
        }

        SectionCard {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Figure("Money in", Money.format(income, cur), Modifier.weight(1f), incomeColor())
                Figure("Money out", Money.format(spent, cur), Modifier.weight(1f))
                Figure("Net", Money.format(income - spent, cur), Modifier.weight(1f), if (income >= spent) incomeColor() else warnColor())
            }
        }

        // By category
        val byCat = txs.filter { it.type == TxType.EXPENSE }.groupBy { it.categoryId }
            .mapValues { (_, l) -> l.sumOf { it.amountMinor } }
            .entries.sortedByDescending { it.value }
        if (byCat.isNotEmpty()) {
            SectionCard(title = "By category") {
                val top = byCat.first().value
                byCat.forEach { (catId, amount) ->
                    val c = catById[catId]
                    val limit = c?.budgetMinor ?: 0L
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                        Dot(catColor(c)); Spacer(Modifier.width(8.dp))
                        Text(c?.name ?: "Uncategorised", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Text(
                            Money.format(amount, cur) + if (limit > 0) " / " + Money.short(limit, cur) else "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (limit in 1L until amount) warnColor() else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    MeterBar(amount, if (limit > 0) limit else top, catColor(c), over = limit in 1L until amount, overColor = warnColor())
                }
            }
        }

        // Daily spending
        if (spent > 0) {
            var sel by remember(month) { mutableIntStateOf(-1) }
            val days = Dates.daysIn(month)
            val perDay = LongArray(days)
            txs.filter { it.type == TxType.EXPENSE }.forEach { perDay[it.date.takeLast(2).toInt() - 1] += it.amountMinor }
            SectionCard(title = "Each day") {
                BarChart(
                    groups = perDay.mapIndexed { i, v -> BarGroup(if ((i + 1) % 5 == 0 || i == 0) "${i + 1}" else "", v) },
                    colorA = Orange,
                    selected = sel,
                    onSelect = { sel = if (sel == it) -1 else it },
                    height = 120,
                )
                if (sel >= 0) {
                    Text(
                        "Day ${sel + 1}: ${Money.format(perDay[sel], cur)}",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }

        // Recent
        SectionCard(title = "Recent") {
            if (txs.isEmpty()) {
                Text("No entries this month. Tap + to add one.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        txs.take(5).forEach { t -> TxRow(t, catById[t.categoryId], cur) { onOpenTx(t.id) } }
        if (txs.size > 5) {
            TextButton(onClick = onSeeAll, modifier = Modifier.padding(horizontal = 8.dp)) { Text("See all ${txs.size} entries") }
        }
    }
}
