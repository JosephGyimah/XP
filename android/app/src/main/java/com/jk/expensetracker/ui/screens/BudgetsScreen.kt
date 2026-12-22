package com.jk.expensetracker.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jk.expensetracker.data.Category
import com.jk.expensetracker.data.TxType
import com.jk.expensetracker.ui.AppViewModel
import com.jk.expensetracker.ui.components.CategoryTile
import com.jk.expensetracker.ui.components.Figure
import com.jk.expensetracker.ui.components.GlassDialog
import com.jk.expensetracker.ui.components.GlassField
import com.jk.expensetracker.ui.components.Hint
import com.jk.expensetracker.ui.components.MeterBar
import com.jk.expensetracker.ui.components.MonthSwitcher
import com.jk.expensetracker.ui.components.Page
import com.jk.expensetracker.ui.components.Ring
import com.jk.expensetracker.ui.components.ScreenTitle
import com.jk.expensetracker.ui.components.SectionCard
import com.jk.expensetracker.ui.components.XpIcons
import com.jk.expensetracker.ui.components.catColor
import com.jk.expensetracker.ui.theme.Orange
import com.jk.expensetracker.ui.theme.incomeColor
import com.jk.expensetracker.ui.theme.warnColor
import com.jk.expensetracker.util.Money

@Composable
fun BudgetsScreen(vm: AppViewModel, onSettings: () -> Unit) {
    val month by vm.month.collectAsStateWithLifecycle()
    val txs by vm.monthTx.collectAsStateWithLifecycle()
    val cats by vm.categories.collectAsStateWithLifecycle()
    val cur by vm.currency.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Category?>(null) }

    val expenseCats = cats.filter { it.kind == TxType.EXPENSE }
    val spentBy = txs.filter { it.type == TxType.EXPENSE }.groupBy { it.categoryId }.mapValues { (_, l) -> l.sumOf { it.amountMinor } }
    val totalBudget = expenseCats.sumOf { it.budgetMinor }
    val totalSpent = spentBy.values.sum()

    Page {
        ScreenTitle("Budgets", onSettings)
        MonthSwitcher(month, vm::shiftMonth)

        SectionCard(title = "Monthly budget") {
            if (totalBudget > 0) {
                val left = totalBudget - totalSpent
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Ring(totalSpent, totalBudget, if (left < 0) warnColor() else Orange, "${totalSpent * 100 / totalBudget}%", "used")
                    Spacer(Modifier.width(20.dp))
                    Column(Modifier.weight(1f)) {
                        Figure("Spent", Money.format(totalSpent, cur))
                        Spacer(Modifier.height(8.dp))
                        Figure("Budget", Money.format(totalBudget, cur))
                        Spacer(Modifier.height(8.dp))
                        if (left >= 0) Figure("Left", Money.format(left, cur), color = incomeColor())
                        else Figure("Over by", Money.format(-left, cur), color = warnColor())
                    }
                }
                Spacer(Modifier.height(12.dp))
            } else {
                Text("No budgets set", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(4.dp))
            }
            Hint("Budgets are the same every month. Tap a category to set or change its budget.")
        }

        SectionCard(title = "Categories") {
            expenseCats.forEach { c -> BudgetRow(c, spentBy[c.id] ?: 0L, cur) { editing = c } }
        }
    }

    editing?.let { c ->
        var text by remember(c.id) { mutableStateOf(if (c.budgetMinor > 0) Money.plain(c.budgetMinor) else "") }
        GlassDialog(
            title = "Budget for ${c.name}",
            confirm = "Save",
            onConfirm = { vm.setBudget(c, Money.parse(text) ?: 0L); editing = null },
            onDismiss = { editing = null },
        ) {
            Column {
                GlassField(
                    text, { text = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } }, "Each month (${Money.symbol(cur)})",
                    keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                Hint("Leave it empty for no budget.", Modifier.padding(top = 8.dp))
            }
        }
    }
}

@Composable
private fun BudgetRow(c: Category, spent: Long, cur: String, onClick: () -> Unit) {
    val limit = c.budgetMinor
    val over = limit in 1L until spent
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CategoryTile(c)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(c.name, style = MaterialTheme.typography.titleSmall)
            Text(
                when {
                    limit <= 0 -> if (spent > 0) "${Money.format(spent, cur)} spent, no budget" else "No budget"
                    over -> "${Money.format(spent, cur)} of ${Money.format(limit, cur)}, over"
                    else -> "${Money.format(spent, cur)} of ${Money.format(limit, cur)}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (over) warnColor() else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (limit > 0) {
                Spacer(Modifier.height(7.dp))
                MeterBar(spent, limit, catColor(c), over = over, overColor = warnColor())
            }
        }
        Spacer(Modifier.width(8.dp))
        Icon(if (limit > 0) XpIcons.Right else XpIcons.Add, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
