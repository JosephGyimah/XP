package com.jk.expensetracker

import android.app.Application
import com.jk.expensetracker.data.AppDatabase
import com.jk.expensetracker.data.Prefs
import com.jk.expensetracker.data.Repository
import com.jk.expensetracker.sms.Notifier
import com.jk.expensetracker.sync.CloudSync

/** Holds the single [Repository] so the UI and the SMS receiver share one database and settings store. */
class ExpenseApp : Application() {
    lateinit var repo: Repository
        private set

    override fun onCreate() {
        super.onCreate()
        val db = AppDatabase.get(this)
        val prefs = Prefs(this)
        repo = Repository(db, prefs, CloudSync(this, db, prefs))
        Notifier.createChannel(this)
        repo.onNewSubscription = { Notifier.notifySubscription(this, it, prefs.currency.value) }
    }
}
