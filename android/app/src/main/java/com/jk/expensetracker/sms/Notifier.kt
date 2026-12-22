package com.jk.expensetracker.sms

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.jk.expensetracker.R
import com.jk.expensetracker.data.Subscription
import com.jk.expensetracker.data.Tx
import com.jk.expensetracker.data.TxType
import com.jk.expensetracker.ui.MainActivity
import com.jk.expensetracker.util.Money

object Notifier {
    private const val CHANNEL = "transactions"

    fun createChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL, "New transactions", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "A transaction text was read and is ready to check"
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /** "New airtime subscription" notification. Tapping it opens the Subscriptions screen. */
    @SuppressLint("MissingPermission")
    fun notifySubscription(context: Context, s: Subscription, currency: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        val open = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_OPEN, MainActivity.OPEN_SUBSCRIPTIONS)
        }
        val pi = PendingIntent.getActivity(
            context, 1, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val price = if (s.priceMinor > 0) " at " + Money.format(s.priceMinor, currency) + periodWord(s.period) else ""
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_tx)
            .setContentTitle("New airtime subscription: ${s.name}")
            .setContentText("Takes airtime$price. Tap to see it or cancel.")
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(1_000_000 + s.id.toInt(), n)
    }

    fun periodWord(period: String?): String = when (period) {
        "daily" -> " a day"
        "weekly" -> " a week"
        "monthly" -> " a month"
        else -> ""
    }

    @SuppressLint("MissingPermission")
    fun notifyNew(context: Context, tx: Tx, currency: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        val open = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_OPEN, MainActivity.OPEN_REVIEW)
        }
        val pi = PendingIntent.getActivity(
            context, 0, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val amount = Money.format(tx.amountMinor, currency)
        val title = if (tx.type == TxType.INCOME) "Money in: $amount" else "Money out: $amount"
        val text = (tx.counterparty?.let { "$it · " } ?: "") + "Tap to check and save"

        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_tx)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(tx.id.toInt(), n)
    }
}
