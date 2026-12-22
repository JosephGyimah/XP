package com.jk.expensetracker.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import com.jk.expensetracker.data.Category
import com.jk.expensetracker.data.SubStatus
import com.jk.expensetracker.data.Tx
import com.jk.expensetracker.data.TxType
import com.jk.expensetracker.sms.SubscriptionParser
import com.jk.expensetracker.ui.AppViewModel
import com.jk.expensetracker.ui.components.BarChart
import com.jk.expensetracker.ui.components.BarGroup
import com.jk.expensetracker.ui.components.CategoryTile
import com.jk.expensetracker.ui.components.FigureCard
import com.jk.expensetracker.ui.components.Hint
import com.jk.expensetracker.ui.components.LiquidTube
import com.jk.expensetracker.ui.components.MeterBar
import com.jk.expensetracker.ui.components.MonthSwitcher
import com.jk.expensetracker.ui.components.NoticeCard
import com.jk.expensetracker.ui.components.Page
import com.jk.expensetracker.ui.components.QuietButton
import com.jk.expensetracker.ui.components.ScreenTitle
import com.jk.expensetracker.ui.components.SectionCard
import com.jk.expensetracker.ui.components.TxRow
import com.jk.expensetracker.ui.components.XpIcons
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
    onSettings: () -> Unit,
) {
    val month by vm.month.collectAsStateWithLifecycle()
    val txs by vm.monthTx.collectAsStateWithLifecycle()
    val cats by vm.categories.collectAsStateWithLifecycle()
    val cur by vm.currency.collectAsStateWithLifecycle()
    val pendingCount by vm.pendingCount.collectAsStateWithLifecycle()
    val subs by vm.subscriptions.collectAsStateWithLifecycle()
    val catById = remember(cats) { cats.associateBy { it.id } }

    val expenses = txs.filter { it.type == TxType.EXPENSE }
    val spent = expenses.sumOf { it.amountMinor }
    val income = txs.filter { it.type == TxType.INCOME }.sumOf { it.amountMinor }
    val budget = cats.filter { it.kind == TxType.EXPENSE }.sumOf { it.budgetMinor }

    Page {
        ScreenTitle("Overview", onSettings)
        MonthSwitcher(month, vm::shiftMonth)

        if (pendingCount > 0) {
            NoticeCard(
                XpIcons.Message,
                if (pendingCount == 1) "1 transaction text to check" else "$pendingCount transaction texts to check",
                "Tap to review",
                onReview,
            )
        }
        val live = subs.filter { it.status != SubStatus.CANCELLED }
        if (live.isNotEmpty()) {
            val perMonth = live.sumOf { SubscriptionParser.monthlyMinor(it.priceMinor, it.period) }
            NoticeCard(
                XpIcons.Repeat,
                if (live.size == 1) "1 airtime subscription" else "${live.size} airtime subscriptions",
                if (perMonth > 0) "About ${Money.format(perMonth, cur)} a month" else null,
                onSubscriptions,
            )
        }

        SpentCard(month, spent, budget, cur)

        Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FigureCard("Money in", Money.format(income, cur), Modifier.weight(1f), incomeColor())
            FigureCard("Net", Money.format(income - spent, cur), Modifier.weight(1f), if (income >= spent) incomeColor() else warnColor())
        }

        if (expenses.isNotEmpty()) {
            CategoriesCard(expenses, catById, cur)
            DaysCard(month, expenses, cur)
        }

        SectionCard(title = "Recent") {
            if (txs.isEmpty()) Hint("No entries this month. Tap + to add one.")
            txs.take(5).forEach { t -> TxRow(t, catById[t.categoryId], cur) { onOpenTx(t.id) } }
            if (txs.size > 5) QuietButton("See all ${txs.size} entries", onSeeAll, Modifier.align(Alignment.CenterHorizontally))
        }
    }
}

/** The headline: what's gone this month, and how much of the budget that is. */
@Composable
private fun SpentCard(month: String, spent: Long, budget: Long, cur: String) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    SectionCard {
        Text(
            if (month == Dates.thisMonth()) "Spent this month" else "Spent in ${Dates.monthLabel(month)}",
            style = MaterialTheme.typography.labelLarge, color = muted,
        )
        val total = Money.format(spent, cur)
        Text(total, maxLines = 1, style = if (total.length > 12) MaterialTheme.typography.displaySmall else MaterialTheme.typography.displayMedium)
        if (budget <= 0) {
            Spacer(Modifier.height(4.dp))
            Hint("Set monthly budgets in Budgets to track how much is left.")
            return@SectionCard
        }
        Spacer(Modifier.height(12.dp))
        LiquidTube(spent, budget)
        Spacer(Modifier.height(12.dp))
        val left = budget - spent
        Text(
            if (left >= 0) "${Money.format(left, cur)} left of ${Money.format(budget, cur)}" else "Over budget by ${Money.format(-left, cur)}",
            style = MaterialTheme.typography.titleSmall,
            color = if (left >= 0) MaterialTheme.colorScheme.onSurface else warnColor(),
        )
        if (month == Dates.thisMonth() && left > 0) {
            val daysLeft = Dates.daysIn(month) - Dates.today().dayOfMonth + 1
            Hint("About ${Money.format(left / daysLeft, cur)} a day for the rest of the month")
        }
    }
}

@Composable
private fun CategoriesCard(expenses: List<Tx>, catById: Map<String, Category>, cur: String) {
    val rows = expenses.groupBy { it.categoryId }.mapValues { (_, l) -> l.sumOf { it.amountMinor } }.entries.sortedByDescending { it.value }
    val top = rows.first().value
    SectionCard(title = "By category") {
        rows.forEach { (id, amount) ->
            val c = catById[id]
            val limit = c?.budgetMinor ?: 0L
            val over = limit in 1L until amount
            Row(Modifier.padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                CategoryTile(c)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(Modifier.fillMaxWidth()) {
                        Text(c?.name ?: "Uncategorised", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, maxLines = 1)
                        Text(Money.format(amount, cur), style = MaterialTheme.typography.titleSmall, color = if (over) warnColor() else MaterialTheme.colorScheme.onSurface)
                        if (limit > 0) {
                            Text(" / " + Money.short(limit, cur), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Normal)
                        }
                    }
                    Spacer(Modifier.height(7.dp))
                    MeterBar(amount, if (limit > 0) limit else top, catColor(c), over = over, overColor = warnColor())
                }
            }
        }
    }
}

@Composable
private fun DaysCard(month: String, expenses: List<Tx>, cur: String) {
    var sel by remember(month) { mutableIntStateOf(-1) }
    val perDay = LongArray(Dates.daysIn(month))
    expenses.forEach { perDay[it.date.takeLast(2).toInt() - 1] += it.amountMinor }
    SectionCard(title = "Each day") {
        BarChart(
            groups = perDay.mapIndexed { i, v -> BarGroup(if ((i + 1) % 5 == 0 || i == 0) "${i + 1}" else "", v) },
            colorA = Orange,
            selected = sel,
            onSelect = { sel = if (sel == it) -1 else it },
            height = 120,
        )
        Hint(if (sel >= 0) "Day ${sel + 1}: ${Money.format(perDay[sel], cur)}" else "Tap a bar to see that day", Modifier.padding(top = 8.dp))
    }
}
