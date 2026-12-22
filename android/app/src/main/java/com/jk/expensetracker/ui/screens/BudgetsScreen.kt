package com.jk.expensetracker.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import com.jk.expensetracker.ui.components.BackTitle
import com.jk.expensetracker.ui.components.CategoryTile
import com.jk.expensetracker.ui.components.GlassDialog
import com.jk.expensetracker.ui.components.GlassField
import com.jk.expensetracker.ui.components.Hint
import com.jk.expensetracker.ui.components.MeterBar
import com.jk.expensetracker.ui.components.Page
import com.jk.expensetracker.ui.components.QuietButton
import com.jk.expensetracker.ui.components.SectionCard
import com.jk.expensetracker.ui.components.catColor
import com.jk.expensetracker.ui.theme.warnColor
import com.jk.expensetracker.util.Dates
import com.jk.expensetracker.util.Money

/** Every category with its limit. Reached from Home. */
@Composable
fun BudgetsScreen(vm: AppViewModel, onBack: () -> Unit) {
    val month by vm.month.collectAsStateWithLifecycle()
    val txs by vm.monthTx.collectAsStateWithLifecycle()
    val cats by vm.categories.collectAsStateWithLifecycle()
    val cur by vm.currency.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Category?>(null) }
    var all by remember { mutableStateOf(false) }

    val expenseCats = cats.filter { it.kind == TxType.EXPENSE }
    val spentBy = txs.filter { it.type == TxType.EXPENSE }.groupBy { it.categoryId }.mapValues { (_, l) -> l.sumOf { it.amountMinor } }
    val total = expenseCats.sumOf { it.budgetMinor }
    val left = total - spentBy.values.sum()
    val used = expenseCats.filter { it.budgetMinor > 0 || spentBy[it.id] != null }.sortedByDescending { spentBy[it.id] ?: 0L }
    val unused = expenseCats - used.toSet()
    val shown = if (all || used.isEmpty()) used + unused else used

    Page(tabBar = false) {
        BackTitle("Budgets", onBack)

        if (total > 0) SectionCard {
            Text(
                if (left >= 0) "Left of ${Money.whole(total, cur)}" else "Over ${Money.whole(total, cur)} by",
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                Money.format(kotlin.math.abs(left), cur), style = MaterialTheme.typography.displaySmall, maxLines = 1,
                color = if (left >= 0) MaterialTheme.colorScheme.onSurface else warnColor(),
            )
            if (month == Dates.thisMonth() && left > 0) {
                Hint("${Money.format(left / (Dates.daysIn(month) - Dates.today().dayOfMonth + 1), cur)} a day until the month ends")
            }
        }

        SectionCard(pad = 10.dp) {
            shown.forEach { c -> BudgetRow(c, spentBy[c.id] ?: 0L, cur) { editing = c } }
        }
        if (shown.size < expenseCats.size) QuietButton("Show ${unused.size} more", { all = true }, Modifier.align(Alignment.CenterHorizontally))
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
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClickLabel = "Set budget", onClick = onClick).heightIn(min = 58.dp).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CategoryTile(c)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(Modifier.fillMaxWidth()) {
                Text(c.name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, maxLines = 1)
                if (spent > 0 || limit > 0) Text(Money.whole(spent, cur), style = MaterialTheme.typography.titleSmall, color = if (over) warnColor() else MaterialTheme.colorScheme.onSurface)
                Text(
                    when {
                        limit > 0 -> " of " + Money.whole(limit, cur).removePrefix(Money.symbol(cur))
                        spent > 0 -> ""
                        else -> "Set"
                    },
                    style = MaterialTheme.typography.bodyMedium, color = dim,
                )
            }
            if (limit > 0) {
                Spacer(Modifier.height(7.dp))
                MeterBar(spent, limit, catColor(c), over = over, overColor = warnColor())
            }
        }
    }
}
