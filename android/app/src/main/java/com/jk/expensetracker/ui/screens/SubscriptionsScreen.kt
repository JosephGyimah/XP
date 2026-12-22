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
import androidx.compose.foundation.layout.width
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
import com.jk.expensetracker.ui.components.LinkRow
import com.jk.expensetracker.ui.components.Page
import com.jk.expensetracker.ui.components.PrimaryButton
import com.jk.expensetracker.ui.components.QuietButton
import com.jk.expensetracker.ui.components.SectionCard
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
    val done = subs - live.toSet()
    val perMonth = live.sumOf { SubscriptionParser.monthlyMinor(it.priceMinor, it.period) }
    var more by remember { mutableStateOf(false) }

    Page(tabBar = false) {
        BackTitle("Subscriptions", onBack)

        if (live.isEmpty()) Hint("No airtime subscriptions found.", Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
        else if (perMonth > 0) {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                Text("About ${Money.format(perMonth, cur)} a month", style = MaterialTheme.typography.titleLarge)
            }
        }

        live.forEach { s -> SubscriptionCard(s, cur) { cancelling = s } }

        val centre = Modifier.align(Alignment.CenterHorizontally)
        QuietButton("Look in my texts", {
            val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED
            if (ok) scan() else readPermission.launch(Manifest.permission.READ_SMS)
        }, centre)
        message?.let { Hint(it, centre) }

        if (more) {
            if (live.isNotEmpty() || done.isNotEmpty()) SectionCard(title = "Tidy up", pad = 14.dp) {
                done.forEach { s -> TidyRow("${s.name}, cancelled", "Still active", { vm.markActive(s) }, { vm.removeSubscription(s) }) }
                live.forEach { s -> TidyRow(s.name, null, {}, { vm.removeSubscription(s) }) }
            }
            SectionCard(title = "Ask your network") {
                Hint("Its menu lists everything on your line, even services that never text you.")
                Spacer(Modifier.height(10.dp))
                networkMenus.forEach { (name, code) -> LinkRow(name, code) { openDialer(context, code) } }
            }
        }
        QuietButton(if (more) "Show less" else "Show more", { more = !more }, centre, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
private fun SubscriptionCard(s: Subscription, cur: String, onCancel: () -> Unit) {
    SectionCard(pad = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(s.name, style = MaterialTheme.typography.titleMedium)
                Hint(if (s.priceMinor > 0) Money.format(s.priceMinor, cur) + Notifier.periodWord(s.period) else "Price not in the texts")
            }
            Spacer(Modifier.width(10.dp))
            if (s.status == SubStatus.CANCELLING) QuietButton("Cancelling", onCancel, color = MaterialTheme.colorScheme.onSurfaceVariant)
            else GlassButton("Cancel", onCancel)
        }
    }
}

@Composable
private fun TidyRow(name: String, undo: String?, onUndo: () -> Unit, onRemove: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        if (undo != null) QuietButton(undo, onUndo)
        QuietButton("Remove", onRemove, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** One button for the way the service's own texts give. The network menus wait behind "Other ways". */
@Composable
private fun CancelDialog(
    s: Subscription,
    onOpenSms: (to: String, text: String) -> Unit,
    onOpenDialer: (code: String) -> Unit,
    onDone: () -> Unit,
    onClose: () -> Unit,
) {
    val smsTo = s.cancelSmsTo
    val smsText = s.cancelSmsText
    val ussd = s.cancelUssd
    val bySms = smsTo != null && smsText != null
    var others by remember { mutableStateOf(!bySms && ussd == null) }

    GlassDialog(title = "Cancel ${s.name}", confirm = "I've cancelled it", onConfirm = onDone, onDismiss = onClose, dismiss = "Close") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when {
                smsTo != null && smsText != null -> {
                    Text("Text $smsText to $smsTo. It goes only when you press Send.")
                    PrimaryButton("Open messages", { onOpenSms(smsTo, smsText) }, Modifier.fillMaxWidth())
                }
                ussd != null -> {
                    Text("Dial $ussd. It goes only when you press Call.")
                    PrimaryButton("Open dialler", { onOpenDialer(ussd) }, Modifier.fillMaxWidth())
                }
                else -> Text("Use your network's menu. It goes only when you press Call.")
            }
            if (others) Column {
                if (bySms && ussd != null) QuietButton("Dial $ussd", { onOpenDialer(ussd) })
                networkMenus.forEach { (name, code) -> QuietButton("$name: dial $code", { onOpenDialer(code) }) }
            } else QuietButton("Other ways", { others = true })
        }
    }
}
