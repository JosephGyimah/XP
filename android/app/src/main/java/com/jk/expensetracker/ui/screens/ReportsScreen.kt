package com.jk.expensetracker.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jk.expensetracker.data.Tx
import com.jk.expensetracker.data.TxType
import com.jk.expensetracker.ui.AppViewModel
import com.jk.expensetracker.ui.components.BarChart
import com.jk.expensetracker.ui.components.BarGroup
import com.jk.expensetracker.ui.components.CategoryTile
import com.jk.expensetracker.ui.components.Figure
import com.jk.expensetracker.ui.components.GlassButton
import com.jk.expensetracker.ui.components.GlassSwitch
import com.jk.expensetracker.ui.components.Hint
import com.jk.expensetracker.ui.components.Legend
import com.jk.expensetracker.ui.components.MonthSwitcher
import com.jk.expensetracker.ui.components.Page
import com.jk.expensetracker.ui.components.ScreenTitle
import com.jk.expensetracker.ui.components.SectionCard
import com.jk.expensetracker.ui.components.XpIcons
import com.jk.expensetracker.ui.theme.Orange
import com.jk.expensetracker.ui.theme.incomeColor
import com.jk.expensetracker.ui.theme.warnColor
import com.jk.expensetracker.util.Csv
import com.jk.expensetracker.util.Dates
import com.jk.expensetracker.util.Money
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private data class MonthSum(val month: String, val spent: Long, val income: Long) {
    val net get() = income - spent
}

private fun sums(txs: List<Tx>, months: List<String>): List<MonthSum> {
    val byMonth = txs.groupBy { it.month }
    return months.map { m ->
        val l = byMonth[m].orEmpty()
        MonthSum(m, l.filter { it.type == TxType.EXPENSE }.sumOf { it.amountMinor }, l.filter { it.type == TxType.INCOME }.sumOf { it.amountMinor })
    }
}

private fun pct(now: Long, before: Long): String? =
    if (before <= 0) null else ((now - before) * 100.0 / before).roundToInt().let { if (it >= 0) "$it% more" else "${-it}% less" }

@Composable
fun ReportsScreen(vm: AppViewModel, onSettings: () -> Unit) {
    val month by vm.month.collectAsStateWithLifecycle()
    val n by vm.reportMonths.collectAsStateWithLifecycle()
    val txs by vm.reportTx.collectAsStateWithLifecycle()
    val cats by vm.categories.collectAsStateWithLifecycle()
    val cur by vm.currency.collectAsStateWithLifecycle()
    val catById = remember(cats) { cats.associateBy { it.id } }
    val scope = rememberCoroutineScope()
    var saved by remember { mutableStateOf<String?>(null) }

    val months = Dates.monthsEnding(month, n)
    val all = sums(txs, listOf(Dates.shift(months.first(), -1)) + months) // includes the month before the window
    val window = all.drop(1)
    var focus by remember(month, n) { mutableIntStateOf(window.size - 1) }
    val f = window[focus.coerceIn(0, window.size - 1)]
    val before = all[focus.coerceIn(0, window.size - 1)] // month just before the focused one

    val reportCsv = {
        val header = Csv.row("month", "money in", "money out", "net")
        (listOf(header) + window.map { Csv.row(it.month, Money.plain(it.income), Money.plain(it.spent), Money.plain(it.net)) }).joinToString("\n")
    }
    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) scope.launch { vm.writeText(uri, reportCsv()); saved = "Report saved." }
    }

    Page {
        ScreenTitle("Reports", onSettings)
        GlassSwitch(
            listOf(1, 3, 6, 12).map { it to if (it == 1) "1 month" else "$it months" },
            n, vm::setReportMonths, Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        )
        MonthSwitcher(month, vm::shiftMonth)

        // Headline
        SectionCard {
            val change = pct(f.spent, before.spent)
            Text("Spent in ${Dates.monthLabel(f.month)}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(Money.format(f.spent, cur), style = MaterialTheme.typography.displaySmall, maxLines = 1)
            Spacer(Modifier.height(4.dp))
            Text(
                if (change != null) "$change than ${Dates.monthShort(before.month)} (${Money.format(before.spent, cur)})"
                else "Nothing spent in ${Dates.monthShort(before.month)} to compare with",
                style = MaterialTheme.typography.titleSmall,
                color = when {
                    change == null -> MaterialTheme.colorScheme.onSurfaceVariant
                    f.spent > before.spent -> warnColor()
                    else -> incomeColor()
                },
            )
        }

        // Chart
        if (n == 1) {
            val weeks = LongArray(5)
            txs.filter { it.month == month && it.type == TxType.EXPENSE }
                .forEach { weeks[((it.date.takeLast(2).toInt() - 1) / 7).coerceAtMost(4)] += it.amountMinor }
            var sel by remember(month) { mutableIntStateOf(-1) }
            SectionCard(title = "Spent each week") {
                BarChart(weeks.mapIndexed { i, v -> BarGroup("Week ${i + 1}", v) }, Orange, selected = sel, onSelect = { sel = if (sel == it) -1 else it })
                Hint(if (sel >= 0) "Week ${sel + 1}: ${Money.format(weeks[sel], cur)}" else "Tap a bar to see that week", Modifier.padding(top = 8.dp))
            }
        } else {
            val avg = window.sumOf { it.spent } / window.size
            SectionCard(title = "Money in and out") {
                BarChart(
                    window.map { BarGroup(Dates.monthShort(it.month).take(3), it.spent, it.income) },
                    colorA = Orange,
                    colorB = incomeColor(),
                    selected = focus,
                    average = avg,
                    onSelect = { focus = it },
                )
                Legend(listOf("Money out" to Orange, "Money in" to incomeColor(), "Average out (dashes)" to MaterialTheme.colorScheme.onSurfaceVariant))
            }
            SectionCard {
                val full = window.filter { it.spent > 0 }
                val hi = full.maxByOrNull { it.spent }
                val lo = full.minByOrNull { it.spent }
                val inSum = window.sumOf { it.income }
                val outSum = window.sumOf { it.spent }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Figure("Average out", Money.format(avg, cur), Modifier.weight(1f))
                    Figure("Highest", hi?.let { Dates.monthShort(it.month) + " " + Money.short(it.spent, cur) } ?: "-", Modifier.weight(1f))
                    Figure("Lowest", lo?.let { Dates.monthShort(it.month) + " " + Money.short(it.spent, cur) } ?: "-", Modifier.weight(1f))
                }
                Spacer(Modifier.height(12.dp))
                val rate = if (inSum > 0) " (${((inSum - outSum) * 100.0 / inSum).roundToInt()}% of money in)" else ""
                Figure(
                    "Saved over $n months",
                    Money.format(inSum - outSum, cur) + rate,
                    color = if (inSum >= outSum) incomeColor() else warnColor(),
                )
            }
        }

        // Category change for the focused month
        val catNow = txs.filter { it.month == f.month && it.type == TxType.EXPENSE }.groupBy { it.categoryId }.mapValues { (_, l) -> l.sumOf { it.amountMinor } }
        val catBefore = txs.filter { it.month == before.month && it.type == TxType.EXPENSE }.groupBy { it.categoryId }.mapValues { (_, l) -> l.sumOf { it.amountMinor } }
        val changes = (catNow.keys + catBefore.keys).map { id -> Triple(id, catNow[id] ?: 0L, catBefore[id] ?: 0L) }
            .sortedByDescending { abs(it.second - it.third) }
        if (changes.isNotEmpty()) {
            SectionCard(title = "By category: ${Dates.monthShort(f.month)} vs ${Dates.monthShort(before.month)}") {
                changes.forEach { (id, now, prev) ->
                    val c = catById[id]
                    val diff = now - prev
                    Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        CategoryTile(c); Spacer(Modifier.width(12.dp))
                        Text(c?.name ?: "Uncategorised", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                        Column(horizontalAlignment = Alignment.End) {
                            Text(Money.format(now, cur), style = MaterialTheme.typography.titleSmall)
                            Text(
                                if (diff == 0L) "same" else (if (diff > 0) "+" else "-") + Money.short(abs(diff), cur),
                                style = MaterialTheme.typography.labelMedium,
                                color = when {
                                    diff > 0 -> warnColor()
                                    diff < 0 -> incomeColor()
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }
            }
        }

        // Table
        SectionCard(title = "Month by month") {
            val rows = if (n == 1) all else window
            Row {
                listOf("Month", "In", "Out", "Net").forEachIndexed { i, h ->
                    Text(h, Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = if (i == 0) TextAlign.Start else TextAlign.End)
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 6.dp))
            rows.reversed().forEach { r ->
                Row(Modifier.padding(vertical = 5.dp)) {
                    Text(Dates.monthShortYear(r.month), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    Text(Money.short(r.income, cur), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.End)
                    Text(Money.short(r.spent, cur), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.End)
                    Text(
                        Money.short(r.net, cur), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.End,
                        color = if (r.net >= 0) incomeColor() else warnColor(),
                    )
                }
            }
        }

        GlassButton(
            "Download as CSV", { saver.launch("expense-report-${months.first()}-to-${months.last()}.csv") },
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp), icon = XpIcons.File,
        )
        saved?.let { Hint(it, Modifier.padding(horizontal = 20.dp)) }
    }
}
