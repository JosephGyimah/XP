package com.jk.expensetracker

import android.app.Application
import com.jk.expensetracker.data.AppDatabase
import com.jk.expensetracker.data.Prefs
import com.jk.expensetracker.data.Repository
import com.jk.expensetracker.sms.Notifier

/** Holds the single [Repository] so the UI and the SMS receiver share one database and settings store. */
class ExpenseApp : Application() {
    lateinit var repo: Repository
        private set

    override fun onCreate() {
        super.onCreate()
        repo = Repository(AppDatabase.get(this), Prefs(this))
        Notifier.createChannel(this)
    }
}
