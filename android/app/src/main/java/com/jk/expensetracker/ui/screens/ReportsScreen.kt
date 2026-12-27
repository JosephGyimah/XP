package com.jk.expensetracker.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jk.expensetracker.data.Category
import com.jk.expensetracker.data.Tx
import com.jk.expensetracker.data.TxType
import com.jk.expensetracker.ui.AppViewModel
import com.jk.expensetracker.ui.components.Bar
import com.jk.expensetracker.ui.components.BarChart
import com.jk.expensetracker.ui.components.CategoryTile
import com.jk.expensetracker.ui.components.Figure
import com.jk.expensetracker.ui.components.GlassButton
import com.jk.expensetracker.ui.components.GlassSwitch
import com.jk.expensetracker.ui.components.Hint
import com.jk.expensetracker.ui.components.MonthTitle
import com.jk.expensetracker.ui.components.Page
import com.jk.expensetracker.ui.components.QuietButton
import com.jk.expensetracker.ui.components.SectionCard
import com.jk.expensetracker.ui.components.TitleMenu
import com.jk.expensetracker.ui.components.XpIcons
import com.jk.expensetracker.ui.theme.Orange
import com.jk.expensetracker.ui.theme.incomeColor
import com.jk.expensetracker.ui.theme.warnColor
import com.jk.expensetracker.util.Csv
import com.jk.expensetracker.util.Dates
import com.jk.expensetracker.util.Money
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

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

/** What is left overall, then four charts, one at a time. The switch picks the chart, the title picks the month or how many months. */
@Composable
fun ReportsScreen(vm: AppViewModel, onBalance: () -> Unit) {
    val view by vm.reportView.collectAsStateWithLifecycle()
    val month by vm.month.collectAsStateWithLifecycle()
    val n by vm.reportMonths.collectAsStateWithLifecycle()
    val txs by vm.reportTx.collectAsStateWithLifecycle()
    val cats by vm.categories.collectAsStateWithLifecycle()
    val cur by vm.currency.collectAsStateWithLifecycle()

    Page {
        if (view == "months") {
            val title = if (month == Dates.thisMonth()) "Last $n months" else "$n months to ${Dates.monthShort(month)}"
            TitleMenu(title, listOf(3, 6, 12).map { it to "$it months" }, n, vm::setReportMonths)
        } else MonthTitle(month, vm::setMonth)

        BalanceCard(vm, cur, onBalance)
        GlassSwitch(
            listOf("months" to "Months", "cats" to "Categories", "days" to "Days", "pace" to "Pace"), view, vm::setReportView,
            Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        )
        when (view) {
            "cats" -> CategoriesChart(txs, month, cats, cur)
            "days" -> DaysChart(txs, month, cats, cur)
            "pace" -> PaceView(txs, month, cats, cur)
            else -> MonthsChart(vm, txs, month, n, cats, cur)
        }
    }
}

/** How much money is left overall. It doesn't follow the month or the chart. Tap to type the real amount. */
@Composable
private fun BalanceCard(vm: AppViewModel, cur: String, onClick: () -> Unit) {
    val left by vm.balance.collectAsStateWithLifecycle()
    val set by vm.balanceSet.collectAsStateWithLifecycle()
    val v = left
    SectionCard(pad = 0.dp) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable(onClickLabel = "Change", role = Role.Button, onClick = onClick).padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Account balance", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    if (v == null) "\u2014" else Money.format(v, cur), style = MaterialTheme.typography.headlineSmall, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, color = if (v != null && v < 0) warnColor() else Color.Unspecified,
                )
                if (v != null && set.minor == null) Hint("From your entries only. Tap to set what you have.")
            }
            Icon(XpIcons.Right, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** The card every chart fills: a line of text, one big figure, one line under it, then the chart. */
@Composable
internal fun ChartCard(label: String, big: String, line: String, lineColor: Color, content: @Composable ColumnScope.() -> Unit) {
    SectionCard {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(big, style = if (big.length > 13) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.displaySmall, maxLines = 1)
        Text(line, style = MaterialTheme.typography.titleSmall, color = lineColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(18.dp))
        content()
    }
}

/** Am I spending more or less than before? The tables wait behind "Show more". */
@Composable
private fun ColumnScope.MonthsChart(vm: AppViewModel, txs: List<Tx>, month: String, n: Int, cats: List<Category>, cur: String) {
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

    ChartCard(
        "Spent in ${Dates.monthTitle(f.month)}", Money.format(f.spent, cur),
        pct(f.spent, before.spent)?.let { "$it than ${if (f.month == Dates.thisMonth()) "all of " else ""}${Dates.monthShort(before.month)}" }.orEmpty(),
        if (f.spent > before.spent) warnColor() else incomeColor(),
    ) {
        BarChart(window.map { Bar(Dates.monthShort(it.month).take(3), it.spent) }, Orange, focus, { focus = it })
        Spacer(Modifier.height(18.dp))
        Row {
            Figure("Money in", Money.format(f.income, cur), Modifier.weight(1f))
            Figure(if (f.net >= 0) "Saved" else "Overspent", Money.format(abs(f.net), cur), Modifier.weight(1f), if (f.net >= 0) incomeColor() else warnColor())
        }
    }

    if (more) {
        Totals(window, cur)
        Changes(txs, f.month, before.month, catById, cur)
        MonthTable(window, cur)
        GlassButton(
            "Download as CSV", { saver.launch("expense-report-${months.first()}-to-${months.last()}.csv") },
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp), icon = XpIcons.File,
        )
        saved?.let { Hint(it, Modifier.padding(horizontal = 20.dp)) }
    }
    QuietButton(if (more) "Show less" else "Show more", { more = !more }, Modifier.align(Alignment.CenterHorizontally))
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
