package com.jk.expensetracker.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jk.expensetracker.data.Category
import com.jk.expensetracker.data.SubStatus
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
import com.jk.expensetracker.ui.components.GlassIconButton
import com.jk.expensetracker.ui.components.LinkRow
import com.jk.expensetracker.ui.components.LiquidTube
import com.jk.expensetracker.ui.components.MeterBar
import com.jk.expensetracker.ui.components.MonthTitle
import com.jk.expensetracker.ui.components.Page
import com.jk.expensetracker.ui.components.SectionCard
import com.jk.expensetracker.ui.components.XpIcons
import com.jk.expensetracker.ui.components.catColor
import com.jk.expensetracker.ui.glass.frosted
import com.jk.expensetracker.ui.theme.warnColor
import com.jk.expensetracker.util.Money

/** One answer: how much is gone and how much is left. Everything else is one tap away. */
@Composable
fun HomeScreen(vm: AppViewModel, onReview: () -> Unit, onSubscriptions: () -> Unit, onBudgets: () -> Unit, onSettings: () -> Unit) {
    val month by vm.month.collectAsStateWithLifecycle()
    val txs by vm.monthTx.collectAsStateWithLifecycle()
    val cats by vm.categories.collectAsStateWithLifecycle()
    val cur by vm.currency.collectAsStateWithLifecycle()
    val toCheck by vm.pendingCount.collectAsStateWithLifecycle()
    val subs by vm.subscriptions.collectAsStateWithLifecycle()
    val views by vm.views.collectAsStateWithLifecycle()
    val catById = remember(cats) { cats.associateBy { it.id } }

    val expenses = txs.filter { it.type == TxType.EXPENSE }
    val budget = cats.filter { it.kind == TxType.EXPENSE }.sumOf { it.budgetMinor }
    val top = expenses.groupBy { it.categoryId }.map { (id, l) -> catById[id] to l.sumOf { it.amountMinor } }.sortedByDescending { it.second }.take(3)
    val active = subs.count { it.status == SubStatus.ACTIVE }

    Page {
        MonthTitle(month, vm::setMonth) { GlassIconButton(XpIcons.Settings, "Settings", onSettings) }

        SpentCard(expenses.sumOf { it.amountMinor }, budget, cur, "home-dial" in views) { vm.setView("home-dial", it) }

        // At most one thing to deal with at a time.
        when {
            toCheck > 0 -> Notice { LinkRow(if (toCheck == 1) "1 text to check" else "$toCheck texts to check", icon = XpIcons.Message, onClick = onReview) }
            active > 0 -> Notice { LinkRow(if (active == 1) "1 airtime subscription" else "$active airtime subscriptions", icon = XpIcons.Repeat, onClick = onSubscriptions) }
        }

        if (top.isEmpty()) SectionCard(pad = 12.dp) { LinkRow("Budgets", if (budget > 0) null else "Set one", onClick = onBudgets) }
        else {
            val cards = "home-cards" in views
            CategorySection(cards, heading = {
                Row(Modifier.clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button, onClick = onBudgets).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Budgets", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.width(4.dp))
                    Icon(XpIcons.Right, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.weight(1f))
                CardsButton(cards) { vm.setView("home-cards", it) }
            }) {
                if (cards) CardGrid(top, columns = 3) { (c, spent), size ->
                    CategoryDial(c, spent, cur, size.frosted(22.dp).clip(RoundedCornerShape(22.dp)).clickable(onClickLabel = "Budgets", onClick = onBudgets))
                } else top.forEach { (c, spent) -> TopRow(c, spent, top.first().second, cur, onBudgets) }
            }
        }
    }
}

@Composable
private fun Notice(row: @Composable () -> Unit) = SectionCard(pad = 4.dp) { row() }

@Composable
private fun SpentCard(spent: Long, budget: Long, cur: String, dial: Boolean, onDial: (Boolean) -> Unit) {
    if (budget > 0 && dial) return SectionCard(corner = { DialButton(true, onDial) }) {
        DialLabel("Spent", Money.format(spent, cur))
        Spacer(Modifier.height(18.dp))
        BudgetDial(spent, budget, cur, Modifier.align(Alignment.CenterHorizontally))
    }
    SectionCard(corner = if (budget > 0) { { DialButton(false, onDial) } } else null) {
        Text("Spent", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val total = Money.format(spent, cur)
        Text(total, maxLines = 1, style = if (total.length > 12) MaterialTheme.typography.displaySmall else MaterialTheme.typography.displayMedium)
        if (budget > 0) {
            val left = budget - spent
            Spacer(Modifier.height(14.dp))
            LiquidTube(spent, budget)
            Spacer(Modifier.height(12.dp))
            Text(
                if (left >= 0) "${Money.format(left, cur)} left" else "${Money.format(-left, cur)} over budget",
                style = MaterialTheme.typography.titleMedium,
                color = if (left >= 0) MaterialTheme.colorScheme.onSurface else warnColor(),
            )
        }
    }
}

@Composable
private fun TopRow(c: Category?, spent: Long, most: Long, cur: String, onClick: () -> Unit) {
    val limit = c?.budgetMinor ?: 0L
    val over = limit in 1L until spent
    Row(Modifier.clip(RoundedCornerShape(16.dp)).clickable(onClickLabel = "Budgets", onClick = onClick).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        CategoryTile(c)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(Modifier.fillMaxWidth()) {
                Text(c?.name ?: "Uncategorised", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, maxLines = 1)
                Text(Money.whole(spent, cur), style = MaterialTheme.typography.titleSmall, color = if (over) warnColor() else MaterialTheme.colorScheme.onSurface)
            }
            MeterBar(spent, if (limit > 0) limit else most, catColor(c), over = over, overColor = warnColor())
        }
    }
}
