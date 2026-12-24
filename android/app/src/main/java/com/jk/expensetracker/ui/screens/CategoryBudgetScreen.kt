package com.jk.expensetracker.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jk.expensetracker.data.Tx
import com.jk.expensetracker.ui.AppViewModel
import com.jk.expensetracker.ui.components.AmountCard
import com.jk.expensetracker.ui.components.BackTitle
import com.jk.expensetracker.ui.components.PrimaryButton
import com.jk.expensetracker.ui.components.QuietButton
import com.jk.expensetracker.ui.theme.warnColor
import com.jk.expensetracker.util.Money
import kotlin.math.abs

/**
 * One category's monthly budget. Opened from Budgets, or on the way to saving [entry] when its category has no budget yet.
 * With an [entry], nothing is saved here: [onSave] gets the budget and saves both together.
 */
@Composable
fun CategoryBudgetScreen(vm: AppViewModel, categoryId: String, onBack: () -> Unit, entry: Tx? = null, onSave: ((Long) -> Unit)? = null) {
    val cats by vm.categories.collectAsStateWithLifecycle()
    val cur by vm.currency.collectAsStateWithLifecycle()
    val shownMonth by vm.month.collectAsStateWithLifecycle()
    val c = cats.firstOrNull { it.id == categoryId } ?: return

    val month = entry?.month ?: shownMonth
    val spent by produceState(0L, categoryId, month) { value = vm.spentIn(categoryId, month, entry?.id ?: 0L) }
    var amount by rememberSaveable { mutableStateOf(if (c.budgetMinor > 0) Money.plain(c.budgetMinor).removeSuffix(".00") else "") }
    var error by remember { mutableStateOf<String?>(null) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    fun save() {
        val minor = Money.parse(amount)
        if (minor == null) { error = "Enter an amount above zero"; return }
        if (onSave != null) onSave(minor) else { vm.setBudget(c, minor); onBack() }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        BackTitle("${c.name} budget", onBack) {
            if (entry == null && c.budgetMinor > 0) QuietButton("Remove", { vm.removeBudget(c); onBack() }, color = MaterialTheme.colorScheme.error)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            AmountCard(amount, Money.symbol(cur), error, focus, label = "Each month", replace = true) { amount = it; error = null }

            val typed = Money.parse(amount)
            val left = (typed ?: 0L) - spent - (entry?.amountMinor ?: 0L)
            val figure = Money.format(abs(left), cur)
            val line = when {
                entry != null && typed == null -> "Set a budget first. This ${Money.format(entry.amountMinor, cur)} comes off it."
                entry != null -> if (left >= 0) "$figure left after this entry" else "$figure over after this entry"
                typed != null && spent > 0 -> if (left >= 0) "$figure left" else "$figure over"
                else -> null
            }
            if (line != null) Text(
                line, Modifier.padding(horizontal = 24.dp, vertical = 8.dp), style = MaterialTheme.typography.titleSmall,
                color = if (typed != null && left < 0) warnColor() else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        PrimaryButton("Save", { save() }, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp))
    }
}
