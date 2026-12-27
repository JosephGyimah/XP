package com.jk.expensetracker.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jk.expensetracker.data.Category
import com.jk.expensetracker.data.TxType
import com.jk.expensetracker.ui.AppViewModel
import com.jk.expensetracker.ui.components.BudgetDial
import com.jk.expensetracker.ui.components.CardGrid
import com.jk.expensetracker.ui.components.CardsButton
import com.jk.expensetracker.ui.components.CategoryDial
import com.jk.expensetracker.ui.components.CategorySection
import com.jk.expensetracker.ui.components.CategoryTile
import com.jk.expensetracker.ui.components.DialButton
import com.jk.expensetracker.ui.components.DialLabel
import com.jk.expensetracker.ui.components.Hint
import com.jk.expensetracker.ui.components.HoldBox
import com.jk.expensetracker.ui.components.HoldOption
import com.jk.expensetracker.ui.components.HoldRow
import com.jk.expensetracker.ui.components.MeterBar
import com.jk.expensetracker.ui.components.MonthTitle
import com.jk.expensetracker.ui.components.Page
import com.jk.expensetracker.ui.components.QuietButton
import com.jk.expensetracker.ui.components.SectionCard
import com.jk.expensetracker.ui.components.XpIcons
import com.jk.expensetracker.ui.components.catColor
import com.jk.expensetracker.ui.glass.frosted
import com.jk.expensetracker.ui.theme.warnColor
import com.jk.expensetracker.util.Dates
import com.jk.expensetracker.util.Money
import kotlin.math.abs

/** What's left in every category's budget. Tap one to change it. */
@Composable
fun BudgetsScreen(vm: AppViewModel, onOpen: (Category) -> Unit) {
    val month by vm.month.collectAsStateWithLifecycle()
    val txs by vm.monthTx.collectAsStateWithLifecycle()
    val cats by vm.categories.collectAsStateWithLifecycle()
    val cur by vm.currency.collectAsStateWithLifecycle()
    val views by vm.views.collectAsStateWithLifecycle()
    val dial = "budgets-dial" in views
    val cards = "budgets-cards" in views
    var all by rememberSaveable { mutableStateOf(false) }

    val expenseCats = cats.filter { it.kind == TxType.EXPENSE }
    val spentBy = txs.filter { it.type == TxType.EXPENSE }.groupBy { it.categoryId }.mapValues { (_, l) -> l.sumOf { it.amountMinor } }
    val total = expenseCats.sumOf { it.budgetMinor }
    val left = total - spentBy.values.sum()
    val used = expenseCats.filter { it.budgetMinor > 0 || spentBy[it.id] != null }.sortedByDescending { spentBy[it.id] ?: 0L }
    val unused = expenseCats - used.toSet()
    val shown = if (all || used.isEmpty()) used + unused else used

    Page {
        MonthTitle(month, vm::setMonth)

        if (total > 0) SectionCard(corner = { DialButton(dial) { vm.setView("budgets-dial", it) } }) {
            if (dial) {
                DialLabel("Budget", Money.whole(total, cur))
                Spacer(Modifier.height(18.dp))
                BudgetDial(total - left, total, cur, Modifier.align(Alignment.CenterHorizontally))
            } else Text(
                if (left >= 0) "Left of ${Money.whole(total, cur)}" else "Over ${Money.whole(total, cur)} by",
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!dial) Text(
                Money.format(abs(left), cur), style = MaterialTheme.typography.displaySmall, maxLines = 1,
                color = if (left >= 0) MaterialTheme.colorScheme.onSurface else warnColor(),
            )
            if (month == Dates.thisMonth() && left > 0) {
                Hint("${Money.format(left / (Dates.daysIn(month) - Dates.today().dayOfMonth + 1), cur)} a day until the month ends", if (dial) Modifier.padding(top = 14.dp).align(Alignment.CenterHorizontally) else Modifier)
            }
        }

        CategorySection(cards, heading = {
            Text("Categories", Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            CardsButton(cards) { vm.setView("budgets-cards", it) }
        }) {
            if (cards) CardGrid(shown) { c, size ->
                key(c.id) { BudgetCard(c, spentBy[c.id] ?: 0L, cur, size, onOpen = { onOpen(c) }, onRemove = { vm.removeBudget(c) }) }
            } else shown.forEach { c -> key(c.id) { BudgetRow(c, spentBy[c.id] ?: 0L, cur, onOpen = { onOpen(c) }, onRemove = { vm.removeBudget(c) }) } }
        }
        if (shown.size < expenseCats.size) QuietButton("Show ${unused.size} more", { all = true }, Modifier.align(Alignment.CenterHorizontally))
    }
}

private fun holdOptions(c: Category, onOpen: () -> Unit, onRemove: () -> Unit) = if (c.budgetMinor == 0L) emptyList() else listOf(
    HoldOption("Edit budget", XpIcons.Edit, onClick = onOpen),
    HoldOption("Remove budget", XpIcons.Delete, warn = true, onClick = onRemove),
)

@Composable
private fun BudgetCard(c: Category, spent: Long, cur: String, modifier: Modifier, onOpen: () -> Unit, onRemove: () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    HoldBox("Set budget", onOpen, holdOptions(c, onOpen, onRemove), shape, modifier.frosted(22.dp)) { press -> CategoryDial(c, spent, cur, press) }
}

@Composable
private fun BudgetRow(c: Category, spent: Long, cur: String, onOpen: () -> Unit, onRemove: () -> Unit) {
    val limit = c.budgetMinor
    val left = limit - spent
    val over = limit > 0 && left < 0
    HoldRow("Set budget", onOpen, holdOptions(c, onOpen, onRemove)) {
        CategoryTile(c)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(Modifier.fillMaxWidth()) {
                Text(c.name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (limit > 0) Text(
                    Money.whole(abs(left), cur) + if (over) " over" else " left",
                    style = MaterialTheme.typography.titleSmall, color = if (over) warnColor() else MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    when {
                        limit > 0 -> (if (over) " " else " of ") + Money.whole(limit, cur).removePrefix(Money.symbol(cur))
                        spent > 0 -> Money.whole(spent, cur) + " spent"
                        else -> "Set"
                    },
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (limit > 0) {
                Spacer(Modifier.height(7.dp))
                MeterBar(spent, limit, catColor(c), over = over, overColor = warnColor())
            }
        }
    }
}
