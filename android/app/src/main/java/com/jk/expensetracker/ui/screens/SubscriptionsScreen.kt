package com.jk.expensetracker.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jk.expensetracker.data.SubStatus
import com.jk.expensetracker.data.Subscription
import com.jk.expensetracker.sms.Notifier
import com.jk.expensetracker.sms.SubscriptionParser
import com.jk.expensetracker.ui.AppViewModel
import com.jk.expensetracker.ui.components.SectionCard
import com.jk.expensetracker.ui.theme.warnColor
import com.jk.expensetracker.util.Money
import kotlinx.coroutines.launch

/** Each network's own menu for seeing and cancelling subscriptions. */
private val networkMenus = listOf("MTN" to "*175#", "Telecel" to "*463#", "AirtelTigo" to "*100#")

/** Opens the messages app with the text filled in. The user presses Send. */
private fun openSms(context: Context, to: String, text: String): Boolean = runCatching {
    context.startActivity(
        Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$to")).putExtra("sms_body", text).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}.isSuccess

/** Opens the dialler with the code typed in. The user presses Call. */
private fun openDialer(context: Context, code: String): Boolean = runCatching {
    context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(code))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}.isSuccess

/** Airtime subscriptions found in texts, with a way to cancel each one. Nothing is sent without the user's tap. */
@Composable
fun SubscriptionsScreen(vm: AppViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val subs by vm.subscriptions.collectAsStateWithLifecycle()
    val cur by vm.currency.collectAsStateWithLifecycle()
    var cancelling by remember { mutableStateOf<Subscription?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    fun scan() {
        message = "Reading the last 90 days of texts…"
        scope.launch {
            val r = vm.importTexts(90)
            message = when (r.subscriptions) {
                0 -> "Looked at ${r.scanned} texts. No new subscriptions found."
                1 -> "Found 1 new subscription."
                else -> "Found ${r.subscriptions} new subscriptions."
            }
        }
    }
    val readPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) scan() else message = "Text permission was not given, so past texts can't be read."
    }

    val live = subs.filter { it.status != SubStatus.CANCELLED }
    val perMonth = live.sumOf { SubscriptionParser.monthlyMinor(it.priceMinor, it.period) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp, start = 4.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            Text("Airtime subscriptions", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        }

        SectionCard {
            if (live.isEmpty()) {
                Text("No active subscriptions found.", fontWeight = FontWeight.SemiBold)
                Text(
                    "XP spots trivia, caller tunes and other services that take airtime from the network's texts.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    if (live.size == 1) "1 active subscription" else "${live.size} active subscriptions",
                    fontWeight = FontWeight.SemiBold,
                )
                if (perMonth > 0) {
                    Text(
                        "About ${Money.format(perMonth, cur)} a month",
                        style = MaterialTheme.typography.headlineSmall,
                        color = warnColor(),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = {
                val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED
                if (ok) scan() else readPermission.launch(Manifest.permission.READ_SMS)
            }) { Text("Look in my texts") }
            message?.let { Text(it, Modifier.padding(top = 6.dp), color = MaterialTheme.colorScheme.secondary) }
        }

        subs.forEach { s ->
            SubscriptionCard(
                s, cur,
                onCancel = { cancelling = s },
                onUndo = { vm.markActive(s) },
                onRemove = { vm.removeSubscription(s) },
            )
        }

        SectionCard(title = "Check with your network") {
            Text(
                "Some services take airtime without sending a text. Your network's menu lists everything on your line.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                networkMenus.forEach { (name, code) ->
                    OutlinedButton(onClick = { openDialer(context, code) }, modifier = Modifier.weight(1f)) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(name, style = MaterialTheme.typography.labelMedium)
                            Text(code, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }

    cancelling?.let { s ->
        CancelDialog(
            s,
            onOpenSms = { to, text -> if (openSms(context, to, text)) vm.markCancelling(s) },
            onOpenDialer = { code -> if (openDialer(context, code)) vm.markCancelling(s) },
            onDone = { vm.markCancelled(s); cancelling = null },
            onClose = { cancelling = null },
        )
    }
}

@Composable
private fun SubscriptionCard(s: Subscription, cur: String, onCancel: () -> Unit, onUndo: () -> Unit, onRemove: () -> Unit) {
    val cancelled = s.status == SubStatus.CANCELLED
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(s.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text(
                    when (s.status) {
                        SubStatus.CANCELLED -> "Cancelled"
                        SubStatus.CANCELLING -> "Cancelling"
                        else -> "Active"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = if (cancelled) MaterialTheme.colorScheme.onSurfaceVariant else warnColor(),
                )
            }
            val price = if (s.priceMinor > 0) Money.format(s.priceMinor, cur) + Notifier.periodWord(s.period) else "Price not in the texts"
            Text(price, style = MaterialTheme.typography.bodyMedium)
            val facts = listOfNotNull(
                "From ${s.sender}",
                s.lastCharged?.let { "last charged $it" },
                s.paidMinor.takeIf { it > 0 }?.let { "${Money.format(it, cur)} paid so far" },
            ).joinToString(" · ")
            Text(facts, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (s.status == SubStatus.CANCELLING) {
                Text(
                    "Waiting for the network's text to confirm. If a new charge shows up, it's still running.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (cancelled) {
                    TextButton(onClick = onUndo) { Text("Still active") }
                } else {
                    Button(onClick = onCancel) { Text("Cancel it") }
                }
                TextButton(onClick = onRemove) { Text("Remove") }
            }
        }
    }
}

@Composable
private fun CancelDialog(
    s: Subscription,
    onOpenSms: (to: String, text: String) -> Unit,
    onOpenDialer: (code: String) -> Unit,
    onDone: () -> Unit,
    onClose: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Cancel ${s.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "XP opens your messages or dialler with everything filled in. Nothing is sent until you press Send or Call. Cancelling is free.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                val smsTo = s.cancelSmsTo
                val smsText = s.cancelSmsText
                if (smsTo != null && smsText != null) {
                    Text("The service's texts say: send $smsText to $smsTo", fontWeight = FontWeight.SemiBold)
                    OutlinedButton(onClick = { onOpenSms(smsTo, smsText) }) { Text("Open messages") }
                }
                val ussd = s.cancelUssd
                if (ussd != null) {
                    Text("The service's texts say: dial $ussd", fontWeight = FontWeight.SemiBold)
                    OutlinedButton(onClick = { onOpenDialer(ussd) }) { Text("Open dialler") }
                }
                Text("Or use your network's menu:", style = MaterialTheme.typography.bodyMedium)
                Column {
                    networkMenus.forEach { (name, code) ->
                        TextButton(onClick = { onOpenDialer(code) }) { Text("$name: dial $code") }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDone) { Text("I've cancelled it") } },
        dismissButton = { TextButton(onClick = onClose) { Text("Close") } },
    )
}
