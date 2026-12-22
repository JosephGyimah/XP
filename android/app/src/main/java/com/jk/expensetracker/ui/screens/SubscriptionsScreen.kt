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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jk.expensetracker.data.SubStatus
import com.jk.expensetracker.data.Subscription
import com.jk.expensetracker.sms.Notifier
import com.jk.expensetracker.sms.SubscriptionParser
import com.jk.expensetracker.ui.AppViewModel
import com.jk.expensetracker.ui.components.BackTitle
import com.jk.expensetracker.ui.components.GlassButton
import com.jk.expensetracker.ui.components.GlassDialog
import com.jk.expensetracker.ui.components.Hint
import com.jk.expensetracker.ui.components.Page
import com.jk.expensetracker.ui.components.PrimaryButton
import com.jk.expensetracker.ui.components.QuietButton
import com.jk.expensetracker.ui.components.Reply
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

    Page(tabBar = false) {
        BackTitle("Airtime subscriptions", onBack)

        SectionCard {
            if (live.isEmpty()) {
                Text("No active subscriptions found", style = MaterialTheme.typography.titleMedium)
                Hint("XP spots trivia, caller tunes and other services that take airtime from the network's texts.")
            } else {
                Text(
                    if (live.size == 1) "1 active subscription" else "${live.size} active subscriptions",
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (perMonth > 0) {
                    Text(Money.format(perMonth, cur), style = MaterialTheme.typography.displaySmall, color = warnColor(), maxLines = 1)
                    Hint("a month, roughly")
                }
            }
            Spacer(Modifier.height(12.dp))
            GlassButton("Look in my texts", {
                val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED
                if (ok) scan() else readPermission.launch(Manifest.permission.READ_SMS)
            }, Modifier.fillMaxWidth())
            message?.let { Reply(it) }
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
            Hint("Some services take airtime without sending a text. Your network's menu lists everything on your line.")
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                networkMenus.forEach { (name, code) ->
                    GlassButton(onClick = { openDialer(context, code) }, modifier = Modifier.weight(1f), side = 6.dp) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(name, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            Text(code, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(s.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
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
        Text(price, style = MaterialTheme.typography.bodyLarge)
        Hint(
            listOfNotNull(
                "From ${s.sender}",
                s.lastCharged?.let { "last charged $it" },
                s.paidMinor.takeIf { it > 0 }?.let { "${Money.format(it, cur)} paid so far" },
            ).joinToString(" · "),
        )
        if (s.status == SubStatus.CANCELLING) {
            Hint("Waiting for the network's text to confirm. If a new charge shows up, it's still running.", Modifier.padding(top = 4.dp))
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (cancelled) GlassButton("Still active", onUndo) else PrimaryButton("Cancel it", onCancel)
            QuietButton("Remove", onRemove, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
    GlassDialog(title = "Cancel ${s.name}", confirm = "I've cancelled it", onConfirm = onDone, onDismiss = onClose, dismiss = "Close") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("XP opens your messages or dialler with everything filled in. Nothing is sent until you press Send or Call. Cancelling is free.")
            val smsTo = s.cancelSmsTo
            val smsText = s.cancelSmsText
            if (smsTo != null && smsText != null) {
                Text("The service's texts say: send $smsText to $smsTo", style = MaterialTheme.typography.titleSmall)
                PrimaryButton("Open messages", { onOpenSms(smsTo, smsText) }, Modifier.fillMaxWidth())
            }
            val ussd = s.cancelUssd
            if (ussd != null) {
                Text("The service's texts say: dial $ussd", style = MaterialTheme.typography.titleSmall)
                PrimaryButton("Open dialler", { onOpenDialer(ussd) }, Modifier.fillMaxWidth())
            }
            Text("Or use your network's menu:")
            Column {
                networkMenus.forEach { (name, code) -> QuietButton("$name: dial $code", { onOpenDialer(code) }) }
            }
        }
    }
}
