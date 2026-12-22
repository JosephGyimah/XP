package com.jk.expensetracker.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.jk.expensetracker.ExpenseApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Picks up new texts as they arrive and adds transaction texts as entries to review. */
class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val app = context.applicationContext as ExpenseApp
        if (!app.repo.prefs.smsAuto.value) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        // A long text arrives in parts; join the parts from the same sender.
        val bySender = messages.filterNotNull().groupBy { it.originatingAddress.orEmpty() }

        val pending = goAsync()
        scope.launch {
            try {
                for ((sender, parts) in bySender) {
                    val body = parts.joinToString("") { it.messageBody.orEmpty() }
                    // New subscriptions get their own notification from the repository.
                    val tx = app.repo.handleSms(sender, body, parts.first().timestampMillis).tx
                    if (tx != null) Notifier.notifyNew(context.applicationContext, tx, app.repo.prefs.currency.value)
                }
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
