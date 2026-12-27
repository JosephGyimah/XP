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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jk.expensetracker.ui.AppViewModel
import com.jk.expensetracker.ui.components.AmountCard
import com.jk.expensetracker.ui.components.BackTitle
import com.jk.expensetracker.ui.components.PrimaryButton
import com.jk.expensetracker.ui.components.QuietButton
import com.jk.expensetracker.util.Money

/** How much money the user has right now. Reports counts on from here. */
@Composable
fun BalanceScreen(vm: AppViewModel, onBack: () -> Unit) {
    val cur by vm.currency.collectAsStateWithLifecycle()
    val left by vm.balance.collectAsStateWithLifecycle()
    val set by vm.balanceSet.collectAsStateWithLifecycle()
    val now = left ?: return

    val isSet = set.minor != null
    var amount by rememberSaveable { mutableStateOf(if (isSet && now >= 0) Money.plain(now).removeSuffix(".00") else "") }
    var error by remember { mutableStateOf<String?>(null) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    fun save() {
        val minor = Money.parse(amount, zero = true)
        if (minor == null) { error = "Enter an amount"; return }
        vm.setBalance(minor)
        onBack()
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        BackTitle("Account balance", onBack) {
            if (isSet) QuietButton("Remove", { vm.removeBalance(); onBack() }, color = MaterialTheme.colorScheme.error)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            AmountCard(amount, Money.symbol(cur), error, focus, label = "What you have now", replace = true) { amount = it; error = null }
            Text(
                "Cash, MoMo and bank together. New entries change it from here.", Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        PrimaryButton("Save", { save() }, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp))
    }
}
