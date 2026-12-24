package com.jk.expensetracker.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jk.expensetracker.data.Category
import com.jk.expensetracker.data.Tx
import com.jk.expensetracker.data.TxType
import com.jk.expensetracker.ui.AppViewModel
import com.jk.expensetracker.ui.components.BackTitle
import com.jk.expensetracker.ui.components.CategoryChips
import com.jk.expensetracker.ui.components.GlassButton
import com.jk.expensetracker.ui.components.GlassSwitch
import com.jk.expensetracker.ui.components.Hint
import com.jk.expensetracker.ui.components.Page
import com.jk.expensetracker.ui.components.PrimaryButton
import com.jk.expensetracker.ui.components.QuietButton
import com.jk.expensetracker.ui.components.SectionCard
import com.jk.expensetracker.ui.theme.incomeColor
import com.jk.expensetracker.util.Dates
import com.jk.expensetracker.util.Money

/** Entries read from texts wait here until the user saves or skips them. They come one at a time. */
@Composable
fun ReviewScreen(vm: AppViewModel, onBack: () -> Unit) {
    val pending by vm.pending.collectAsStateWithLifecycle()
    val cats by vm.categories.collectAsStateWithLifecycle()
    val usual by vm.usual.collectAsStateWithLifecycle()
    val cur by vm.currency.collectAsStateWithLifecycle()

    // Back to Home by itself once the last one is dealt with.
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(pending.size) { if (pending.isNotEmpty()) started = true else if (started) onBack() }

    val tx = pending.firstOrNull()
    // Kept up here so they are still picked after a visit to the budget step.
    var type by rememberSaveable(tx?.id) { mutableStateOf(tx?.type ?: TxType.EXPENSE) }
    var categoryId by rememberSaveable(tx?.id) { mutableStateOf(tx?.categoryId) }
    var budgetStep by rememberSaveable(tx?.id) { mutableStateOf(false) }

    if (tx != null && budgetStep) {
        BackHandler { budgetStep = false }
        CategoryBudgetScreen(
            vm, categoryId.orEmpty(), onBack = { budgetStep = false }, entry = tx.copy(type = type, categoryId = categoryId),
            onSave = { vm.confirm(tx, categoryId, type, it); budgetStep = false },
        )
        return
    }

    Page(tabBar = false) {
        BackTitle(if (pending.size > 1) "${pending.size} texts to check" else "Check text", onBack) {
            if (pending.size > 1) QuietButton("Save all", { vm.confirmAll() })
        }
        if (tx == null) Hint("Nothing to check. New Mobile Money and bank texts show up here.", Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
        else key(tx.id) {
            ReviewCard(
                tx, cats, usual, cur, type, categoryId,
                onType = { type = it; categoryId = null }, onCategory = { categoryId = it }, onSkip = { vm.dismiss(tx) },
                onSave = {
                    // Money out comes off its category's budget, so a category without one gets it first.
                    val noBudget = cats.firstOrNull { it.id == categoryId }?.budgetMinor == 0L
                    if (type == TxType.EXPENSE && noBudget) budgetStep = true else vm.confirm(tx, categoryId, type)
                },
            )
        }
    }
}

@Composable
private fun ReviewCard(
    tx: Tx, cats: List<Category>, usual: List<String>, cur: String, type: String, categoryId: String?,
    onType: (String) -> Unit, onCategory: (String?) -> Unit, onSkip: () -> Unit, onSave: () -> Unit,
) {
    var details by remember { mutableStateOf(false) }
    val income = type == TxType.INCOME

    SectionCard {
        Text(
            (if (income) "+" else "-") + Money.format(tx.amountMinor, cur),
            style = MaterialTheme.typography.displaySmall,
            color = if (income) incomeColor() else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
        Hint(listOfNotNull(tx.counterparty ?: tx.smsSender, Dates.dayLabel(tx.date)).joinToString(" \u00B7 "))
        Spacer(Modifier.height(18.dp))
        CategoryChips(cats, type, categoryId, usual, onCategory)
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassButton("Skip", onSkip, Modifier.weight(1f))
            PrimaryButton("Save", onSave, Modifier.weight(1f))
        }
    }
    // The text itself, and a way to put it right if XP read it the wrong way round.
    QuietButton(if (details) "Hide text" else "Show text", { details = !details }, Modifier.padding(horizontal = 16.dp))
    if (details) {
        Hint(tx.smsBody.orEmpty(), Modifier.padding(horizontal = 30.dp, vertical = 6.dp))
        GlassSwitch(
            listOf(TxType.EXPENSE to "Money out", TxType.INCOME to "Money in"),
            type, { if (it != type) onType(it) }, Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        )
    }
}
