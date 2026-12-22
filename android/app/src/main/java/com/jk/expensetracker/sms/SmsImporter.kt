package com.jk.expensetracker.sms

import android.content.Context
import android.provider.Telephony
import com.jk.expensetracker.data.Repository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Reads transaction texts already in the inbox. Needs READ_SMS. */
object SmsImporter {

    data class Result(val scanned: Int, val added: Int, val subscriptions: Int = 0)

    suspend fun importInbox(context: Context, repo: Repository, days: Int): Result = withContext(Dispatchers.IO) {
        val since = System.currentTimeMillis() - days * 86_400_000L
        val projection = arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE)
        var scanned = 0
        var added = 0
        var subscriptions = 0
        context.contentResolver.query(
            Telephony.Sms.Inbox.CONTENT_URI,
            projection,
            "${Telephony.Sms.DATE} >= ?",
            arrayOf(since.toString()),
            "${Telephony.Sms.DATE} ASC",
        )?.use { c ->
            val iAddress = c.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
            val iBody = c.getColumnIndexOrThrow(Telephony.Sms.BODY)
            val iDate = c.getColumnIndexOrThrow(Telephony.Sms.DATE)
            while (c.moveToNext()) {
                scanned++
                val sender = c.getString(iAddress) ?: continue
                val body = c.getString(iBody) ?: continue
                val r = repo.handleSms(sender, body, c.getLong(iDate))
                if (r.tx != null) added++
                if (r.newSubscription != null) subscriptions++
            }
        }
        Result(scanned, added, subscriptions)
    }
}
