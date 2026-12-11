package com.jk.expensetracker.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jk.expensetracker.data.Category
import com.jk.expensetracker.data.TxType
import com.jk.expensetracker.ui.AppViewModel
import com.jk.expensetracker.ui.components.Dot
import com.jk.expensetracker.ui.components.MeterBar
import com.jk.expensetracker.ui.components.MonthSwitcher
import com.jk.expensetracker.ui.components.ScreenTitle
import com.jk.expensetracker.ui.components.SectionCard
import com.jk.expensetracker.ui.components.catColor
import com.jk.expensetracker.ui.theme.warnColor
import com.jk.expensetracker.util.Money

@Composable
fun BudgetsScreen(vm: AppViewModel) {
    val month by vm.month.collectAsStateWithLifecycle()
    val txs by vm.monthTx.collectAsStateWithLifecycle()
    val cats by vm.categories.collectAsStateWithLifecycle()
    val cur by vm.currency.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Category?>(null) }

    val expenseCats = cats.filter { it.kind == TxType.EXPENSE }
    val spentBy = txs.filter { it.type == TxType.EXPENSE }.groupBy { it.categoryId }.mapValues { (_, l) -> l.sumOf { it.amountMinor } }
    val totalBudget = expenseCats.sumOf { it.budgetMinor }
    val totalSpent = spentBy.values.sum()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        ScreenTitle("Budgets")
        MonthSwitcher(month, vm::shiftMonth)
        SectionCard(title = "Monthly budget") {
            Text(
                if (totalBudget > 0) "${Money.format(totalSpent, cur)} of ${Money.format(totalBudget, cur)}" else "No budgets set",
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold,
            )
            if (totalBudget > 0) {
                Spacer(Modifier.height(8.dp))
                MeterBar(totalSpent, totalBudget, MaterialTheme.colorScheme.primary, over = totalSpent > totalBudget, overColor = warnColor())
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Budgets are the same every month. Tap a category to set or change its budget.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        SectionCard {
            expenseCats.forEach { c ->
                val spent = spentBy[c.id] ?: 0L
                Column(Modifier.fillMaxWidth().clickable { editing = c }.padding(vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Dot(catColor(c)); Spacer(Modifier.width(8.dp))
                        Text(c.name, Modifier.weight(1f))
                        Text(
                            if (c.budgetMinor > 0) "${Money.format(spent, cur)} / ${Money.format(c.budgetMinor, cur)}" else "${Money.format(spent, cur)} · no budget",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (c.budgetMinor in 1L until spent) warnColor() else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (c.budgetMinor > 0) {
                        Spacer(Modifier.height(6.dp))
                        MeterBar(spent, c.budgetMinor, catColor(c), over = spent > c.budgetMinor, overColor = warnColor())
                    }
                }
            }
        }
    }

    editing?.let { c ->
        var text by remember(c.id) { mutableStateOf(if (c.budgetMinor > 0) Money.plain(c.budgetMinor) else "") }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("Budget for ${c.name}") },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                    label = { Text("Each month (${Money.symbol(cur)})") },
                    placeholder = { Text("Leave empty for no budget") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = { vm.setBudget(c, Money.parse(text) ?: 0L); editing = null }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancel") } },
        )
    }
}
