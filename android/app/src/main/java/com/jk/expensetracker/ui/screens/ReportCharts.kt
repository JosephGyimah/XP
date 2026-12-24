package com.jk.expensetracker.ui.screens

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jk.expensetracker.data.Category
import com.jk.expensetracker.data.Tx
import com.jk.expensetracker.data.TxType
import com.jk.expensetracker.ui.components.CategoryTile
import com.jk.expensetracker.ui.components.DayCalendar
import com.jk.expensetracker.ui.components.Figure
import com.jk.expensetracker.ui.components.Hint
import com.jk.expensetracker.ui.components.LineKey
import com.jk.expensetracker.ui.components.PaceChart
import com.jk.expensetracker.ui.components.QuietButton
import com.jk.expensetracker.ui.components.SplitTube
import com.jk.expensetracker.ui.components.TubePart
import com.jk.expensetracker.ui.components.paceGrey
import com.jk.expensetracker.ui.theme.incomeColor
import com.jk.expensetracker.ui.theme.warnColor
import com.jk.expensetracker.util.Dates
import com.jk.expensetracker.util.Insights
import com.jk.expensetracker.util.Money
import java.time.DayOfWeek
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs

/** Parts and rows shown before "Show more". */
private const val FEW = 5

/** No pesewas, unless the amount is so small that they matter. Millions are shortened so the name keeps its room. */
private fun rowAmount(v: Long, cur: String) = when {
    v < 1_000 -> Money.format(v, cur)
    v < 100_000_000 -> Money.whole(v, cur)
    else -> Money.short(v, cur)
}

private fun nameOf(c: Category?) = c?.name ?: "Uncategorised"

@Composable
private fun NothingYet(month: String, cur: String) {
    ChartCard("Spent in ${Dates.monthTitle(month)}", Money.format(0, cur), "", MaterialTheme.colorScheme.onSurfaceVariant) {
        Hint("Add money out and the chart fills in.")
    }
}

/** Where does the money go? One tube split by share, and its key as a list. */
@Composable
internal fun CategoriesChart(txs: List<Tx>, month: String, cats: List<Category>, cur: String) {
    val byId = remember(cats) { cats.associateBy { it.id } }
    val split = remember(txs, month, byId) { Insights.split(txs, month, byId.keys) }
    var pick by remember(month) { mutableIntStateOf(-1) }
    var all by remember(month) { mutableStateOf(false) }
    if (split.parts.isEmpty()) return NothingYet(month, cur)

    val parts = split.parts
    val few = if (parts.size > FEW + 1) parts.take(FEW) else parts
    val rest = parts.drop(few.size)
    val chosen = pick.takeIf { it in parts.indices } ?: -1
    val f = parts[chosen.coerceAtLeast(0)]
    fun choose(i: Int) { pick = if (chosen == i) -1 else i }
    fun say(name: String, v: Long) = "$name: ${Money.format(v, cur)}, ${Insights.percent(v, split.total)}"

    ChartCard(
        (if (chosen >= 0) "Spent on " else "Most went to ") + nameOf(byId[f.id]), Money.format(f.value, cur),
        "${Insights.percent(f.value, split.total)} of ${Dates.monthTitle(month)}", MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        val tube = few.mapIndexed { i, p -> TubePart(byId[p.id], p.value.toFloat() / split.total, say(nameOf(byId[p.id]), p.value)) { choose(i) } }
        val restSum = rest.sumOf { it.value }
        SplitTube(
            if (rest.isEmpty()) tube else tube + TubePart(null, restSum.toFloat() / split.total, say("${rest.size} more", restSum), rest = true) { all = true },
            chosen.coerceAtMost(few.size),
        )
        Spacer(Modifier.height(10.dp))
        (if (all) parts else few).forEachIndexed { i, p ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).selectable(i == chosen, role = Role.Button) { choose(i) }.heightIn(min = 54.dp).padding(vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CategoryTile(byId[p.id])
                Spacer(Modifier.width(12.dp))
                Text(
                    nameOf(byId[p.id]), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = if (i == chosen) warnColor() else MaterialTheme.colorScheme.onSurface,
                )
                Text(rowAmount(p.value, cur), style = MaterialTheme.typography.titleSmall)
                Text(
                    Insights.percent(p.value, split.total), Modifier.width(46.dp), textAlign = TextAlign.End,
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                )
            }
        }
        if (rest.isNotEmpty() && !all) QuietButton("Show ${rest.size} more", { all = true }, Modifier.align(Alignment.CenterHorizontally))
    }
}

/** When do I spend? A calendar where a stronger colour means more money out. */
@Composable
internal fun DaysChart(txs: List<Tx>, month: String, cats: List<Category>, cur: String) {
    val today = Dates.today().toString()
    val days = remember(txs, month, today) { Insights.days(txs, month, today) }
    var pick by remember(month) { mutableIntStateOf(0) }
    if (days.top == 0L) return NothingYet(month, cur)

    val f = if (pick > 0) pick else days.best
    fun date(d: Int) = "$month-%02d".format(Locale.US, d)
    val that = txs.filter { it.type == TxType.EXPENSE && it.date == date(f) }.groupBy { it.categoryId }.mapValues { (_, l) -> l.sumOf { it.amountMinor } }
    val most = that.maxByOrNull { it.value }?.let { m -> nameOf(cats.firstOrNull { it.id == m.key }) }

    ChartCard(
        if (pick > 0) Dates.dayLabel(date(f)) else "Biggest day: ${Dates.dayLabel(date(f))}", Money.format(days.values[f - 1], cur),
        if (most == null) "Nothing spent" else if (that.size > 1) "Mostly $most" else most, MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        DayCalendar(
            days, lead = YearMonth.parse(month).atDay(1).dayOfWeek.value - 1,
            weekdays = remember { DayOfWeek.entries.map { it.getDisplayName(TextStyle.NARROW, Locale.getDefault()) } },
            today = if (month == today.take(7)) today.takeLast(2).toInt() else 0, selected = f,
            describe = { "${Dates.dayMonth(month, it)}: ${Money.format(days.values[it - 1], cur)}" },
            onSelect = { pick = if (pick == it) 0 else it },
        )
        Spacer(Modifier.height(14.dp))
        Row {
            Figure("No-spend days", "${days.none} of ${days.counted}", Modifier.weight(1f))
            Figure("Average day", Money.format(days.average, cur), Modifier.weight(1f))
        }
    }
}

/** Am I on track? The running total against the month before and the budget. */
@Composable
internal fun PaceView(txs: List<Tx>, month: String, cats: List<Category>, cur: String) {
    val today = Dates.today().toString()
    val pace = remember(txs, month, today) { Insights.pace(txs, month, today) }
    var pick by remember(month) { mutableIntStateOf(0) }
    if (pace.now.last() == 0L && !pace.hasBefore) return NothingYet(month, cur)

    val budget = cats.filter { it.kind == TxType.EXPENSE }.sumOf { it.budgetMinor }
    val d = if (pick > 0) pick.coerceAtMost(pace.end) else pace.end
    val spent = pace.now[d]
    val then = "${pace.beforeDay(d)} ${Dates.monthShort(pace.beforeMonth)}"
    val diff = spent - pace.beforeAt(d)
    val same = (abs(diff) + 50) / 100 == 0L
    ChartCard(
        "Spent by ${Dates.dayMonth(month, d)}", Money.format(spent, cur),
        when {
            !pace.hasBefore -> ""
            same -> "Same as by $then"
            else -> "${Money.whole(abs(diff), cur)} ${if (diff > 0) "more" else "less"} than by $then"
        },
        if (diff > 0 && !same) warnColor() else incomeColor(),
    ) {
        PaceChart(pace, budget, d, pick > 0, "${Dates.dayMonth(month, d)}: ${Money.format(spent, cur)}") { pick = it }
        if (pace.hasBefore || budget > 0) {
            Spacer(Modifier.height(14.dp))
            Row {
                if (pace.hasBefore) Figure("By $then", Money.format(pace.beforeAt(d), cur), Modifier.weight(1f)) { LineKey(paceGrey()) }
                if (budget > 0) Figure("Budget", Money.format(budget, cur), Modifier.weight(1f)) { LineKey(MaterialTheme.colorScheme.onSurfaceVariant, dashed = true) }
            }
        }
    }
}
