package com.jk.expensetracker.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jk.expensetracker.data.Category
import com.jk.expensetracker.data.Tx
import com.jk.expensetracker.data.TxType
import com.jk.expensetracker.ui.AppViewModel
import com.jk.expensetracker.ui.components.CategoryChips
import com.jk.expensetracker.ui.theme.incomeColor
import com.jk.expensetracker.util.Dates
import com.jk.expensetracker.util.Money

/** Entries read from texts wait here until the user saves or skips them. */
@Composable
fun ReviewScreen(vm: AppViewModel, onBack: () -> Unit) {
    val pending by vm.pending.collectAsStateWithLifecycle()
    val cats by vm.categories.collectAsStateWithLifecycle()
    val cur by vm.currency.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp, start = 4.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            Text("Check texts", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            if (pending.size > 1) TextButton(onClick = { vm.confirmAll() }) { Text("Save all") }
        }
        if (pending.isEmpty()) {
            Text(
                "Nothing to check. New Mobile Money and bank texts show up here.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
            return@Column
        }
        Text(
            "Check each one, pick a category and save. Skipped texts won't be added again.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(pending, key = { it.id }) { tx -> ReviewCard(tx, cats, cur, vm) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReviewCard(tx: Tx, cats: List<Category>, cur: String, vm: AppViewModel) {
    var type by remember(tx.id) { mutableStateOf(tx.type) }
    var categoryId by remember(tx.id) { mutableStateOf(tx.categoryId) }
    var showText by remember(tx.id) { mutableStateOf(false) }
    val income = type == TxType.INCOME

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        (if (income) "+" else "-") + Money.format(tx.amountMinor, cur),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (income) incomeColor() else MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        listOfNotNull(tx.counterparty, Dates.dayLabel(tx.date), tx.smsSender).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !income, onClick = { if (income) { type = TxType.EXPENSE; categoryId = null } }, label = { Text("Money out") })
                FilterChip(selected = income, onClick = { if (!income) { type = TxType.INCOME; categoryId = null } }, label = { Text("Money in") })
            }
            Spacer(Modifier.height(4.dp))
            CategoryChips(cats, type, categoryId) { categoryId = it }
            TextButton(onClick = { showText = !showText }) { Text(if (showText) "Hide text" else "Show text") }
            if (showText) {
                Text(tx.smsBody.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { vm.confirm(tx, categoryId, type) }, modifier = Modifier.weight(1f)) { Text("Save") }
                OutlinedButton(onClick = { vm.dismiss(tx) }, modifier = Modifier.weight(1f)) { Text("Skip") }
            }
        }
    }
}
