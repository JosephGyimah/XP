package com.jk.expensetracker.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jk.expensetracker.data.Category
import com.jk.expensetracker.data.Tx
import com.jk.expensetracker.data.TxType
import com.jk.expensetracker.ui.AppViewModel
import com.jk.expensetracker.ui.components.BarChart
import com.jk.expensetracker.ui.components.Bar
import com.jk.expensetracker.ui.components.CategoryTile
import com.jk.expensetracker.ui.components.Figure
import com.jk.expensetracker.ui.components.GlassButton
import com.jk.expensetracker.ui.components.Hint
import com.jk.expensetracker.ui.components.QuietButton
import com.jk.expensetracker.ui.components.Page
import com.jk.expensetracker.ui.components.SectionCard
import com.jk.expensetracker.ui.components.TitleMenu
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

/** One figure and one chart. The tables wait behind "Show more". */
@Composable
fun ReportsScreen(vm: AppViewModel) {
    val month by vm.month.collectAsStateWithLifecycle()
    val n by vm.reportMonths.collectAsStateWithLifecycle()
    val txs by vm.reportTx.collectAsStateWithLifecycle()
    val cats by vm.categories.collectAsStateWithLifecycle()
    val cur by vm.currency.collectAsStateWithLifecycle()
    val catById = remember(cats) { cats.associateBy { it.id } }
    val scope = rememberCoroutineScope()
    var saved by remember { mutableStateOf<String?>(null) }
    var more by rememberSaveable { mutableStateOf(false) }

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

    val ends = if (month == Dates.thisMonth()) "" else " to ${Dates.monthShort(month)}"
    val title = if (n > 1) (if (ends.isEmpty()) "Last $n months" else "$n months$ends") else Dates.monthTitle(month)

    Page {
        TitleMenu(title, listOf(1, 3, 6, 12).map { it to if (it == 1) "1 month" else "$it months" }, n, vm::setReportMonths)

        SectionCard {
            // One month is split into weeks. Tap a bar and the figures above follow it.
            val weeks = LongArray(if (Dates.daysIn(month) > 28) 5 else 4)
            if (n == 1) txs.filter { it.month == month && it.type == TxType.EXPENSE }
                .forEach { weeks[(it.date.takeLast(2).toInt() - 1) / 7] += it.amountMinor }
            var week by remember(month, n) { mutableIntStateOf(-1) }

            Text(
                if (week >= 0) "Spent, days ${week * 7 + 1} to ${minOf(week * 7 + 7, Dates.daysIn(month))}" else "Spent in ${Dates.monthTitle(f.month)}",
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(Money.format(if (week >= 0) weeks[week] else f.spent, cur), style = MaterialTheme.typography.displaySmall, maxLines = 1)
            val change = pct(f.spent, before.spent)
            Text(
                if (change != null && week < 0) "$change than ${Dates.monthShort(before.month)}" else "",
                style = MaterialTheme.typography.titleSmall,
                color = if (f.spent > before.spent) warnColor() else incomeColor(),
            )
            Spacer(Modifier.height(18.dp))
            if (n == 1) {
                BarChart(weeks.mapIndexed { i, v -> Bar("${i * 7 + 1}\u2013${minOf(i * 7 + 7, Dates.daysIn(month))}", v) }, Orange, week, { week = if (week == it) -1 else it })
            } else {
                BarChart(window.map { Bar(Dates.monthShort(it.month).take(3), it.spent) }, Orange, focus, { focus = it })
            }
            Spacer(Modifier.height(18.dp))
            Row(Modifier.alpha(if (week >= 0) 0f else 1f)) { // these are for the whole month
                Figure("Money in", Money.format(f.income, cur), Modifier.weight(1f))
                Figure(if (f.net >= 0) "Saved" else "Overspent", Money.format(abs(f.net), cur), Modifier.weight(1f), if (f.net >= 0) incomeColor() else warnColor())
            }
        }

        if (more) {
            if (n > 1) Totals(window, cur)
            Changes(txs, f.month, before.month, catById, cur)
            MonthTable(if (n == 1) all else window, cur)
            GlassButton(
                "Download as CSV", { saver.launch("expense-report-${months.first()}-to-${months.last()}.csv") },
                Modifier.padding(horizontal = 16.dp, vertical = 8.dp), icon = XpIcons.File,
            )
            saved?.let { Hint(it, Modifier.padding(horizontal = 20.dp)) }
        }
        QuietButton(if (more) "Show less" else "Show more", { more = !more }, Modifier.align(Alignment.CenterHorizontally))
    }
}

/** The whole period in four figures. */
@Composable
private fun Totals(window: List<MonthSum>, cur: String) {
    val spent = window.filter { it.spent > 0 }
    val inSum = window.sumOf { it.income }
    val net = inSum - window.sumOf { it.spent }
    fun named(m: MonthSum?) = m?.let { "${Dates.monthShort(it.month)}, ${Money.whole(it.spent, cur)}" } ?: "-"
    SectionCard(title = "Over ${window.size} months") {
        Row {
            Figure("Average spent", Money.whole(window.sumOf { it.spent } / window.size, cur), Modifier.weight(1f))
            Figure(
                if (net >= 0) "Saved" else "Overspent",
                Money.whole(abs(net), cur) + if (inSum > 0) " (${(abs(net) * 100.0 / inSum).roundToInt()}%)" else "",
                Modifier.weight(1f), if (net >= 0) incomeColor() else warnColor(),
            )
        }
        Spacer(Modifier.height(14.dp))
        Row {
            Figure("Highest", named(spent.maxByOrNull { it.spent }), Modifier.weight(1f))
            Figure("Lowest", named(spent.minByOrNull { it.spent }), Modifier.weight(1f))
        }
    }
}

/** What went up or down in each category, biggest change first. */
@Composable
private fun Changes(txs: List<Tx>, month: String, before: String, catById: Map<String, Category>, cur: String) {
    fun byCat(m: String) = txs.filter { it.month == m && it.type == TxType.EXPENSE }.groupBy { it.categoryId }.mapValues { (_, l) -> l.sumOf { it.amountMinor } }
    val now = byCat(month)
    val prev = byCat(before)
    val rows = (now.keys + prev.keys).map { it to (now[it] ?: 0L) - (prev[it] ?: 0L) }.sortedByDescending { abs(it.second) }
    if (rows.isEmpty()) return
    SectionCard(title = "${Dates.monthShort(month)} compared with ${Dates.monthShort(before)}") {
        rows.forEach { (id, diff) ->
            Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                CategoryTile(catById[id]); Spacer(Modifier.width(12.dp))
                Text(catById[id]?.name ?: "Uncategorised", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                Text(
                    if (diff == 0L) "same" else (if (diff > 0) "+" else "-") + Money.whole(abs(diff), cur),
                    style = MaterialTheme.typography.titleSmall,
                    color = if (diff > 0) warnColor() else if (diff < 0) incomeColor() else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun MonthTable(rows: List<MonthSum>, cur: String) {
    SectionCard(title = "Month by month") {
        Row(Modifier.padding(bottom = 4.dp)) {
            listOf("", "In", "Out", "Saved").forEach { h ->
                Text(h, Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End)
            }
        }
        rows.reversed().forEach { r ->
            Row(Modifier.padding(vertical = 5.dp)) {
                Text(Dates.monthShortYear(r.month), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                listOf(r.income, r.spent, r.net).forEachIndexed { i, v ->
                    Text(
                        Money.short(v, cur), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.End,
                        color = if (i == 2 && v < 0) warnColor() else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}
