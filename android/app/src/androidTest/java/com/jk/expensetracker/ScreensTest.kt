package com.jk.expensetracker

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import com.jk.expensetracker.data.*
import com.jk.expensetracker.ui.MainActivity
import com.jk.expensetracker.util.Dates
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class ScreensTest {
    private val ins = InstrumentationRegistry.getInstrumentation()
    private val app get() = ins.targetContext.applicationContext as ExpenseApp
    private val d = UiDevice.getInstance(ins)
    private val dir get() = File(ins.targetContext.getExternalFilesDir(null), "shots").apply { mkdirs() }

    private fun shot(name: String) { Thread.sleep(1300); d.takeScreenshot(File(dir, "$name.png")) }
    private fun tap(s: BySelector) { (d.wait(Until.findObject(s), 8000) ?: error("not found: $s")).click(); Thread.sleep(700) }
    private fun swipe(up: Boolean = true) {
        val x = d.displayWidth / 2; val a = d.displayHeight * 3 / 4; val b = d.displayHeight / 4
        if (up) d.swipe(x, a, x, b, 40) else d.swipe(x, b, x, a, 40)
        Thread.sleep(900)
    }

    private fun seed() = runBlocking {
        val repo = app.repo
        repo.ensureDefaults()
        val db = AppDatabase.get(app)
        val budgets = mapOf("food" to 60000L, "transport" to 30000L, "data" to 12000L, "rent" to 45000L, "shopping" to 20000L, "fun" to 10000L)
        db.categories().all().forEach { c -> budgets[c.id]?.let { repo.saveCategory(c.copy(budgetMinor = it)) } }
        repo.saveCategory(Category("gym-x", "Gym", TxType.EXPENSE, 0xFF6B8A1F, 0, 40))
        val today = Dates.today()
        val notes = listOf("food" to "Waakye", "transport" to "Trotro to Legon", "data" to "MTN bundle", "food" to "Groceries", "shopping" to "Shoes", "fun" to "Game pass", "rent" to "Light bill", "gym-x" to "Day pass", "food" to "Lunch with Ama")
        for (m in 0..5) {
            val first = today.withDayOfMonth(1).minusMonths(m.toLong())
            for (i in 0 until 26) {
                val (cat, note) = notes[(i * 5 + m) % notes.size]
                val day = 1 + (i * 7 + m * 3) % (if (m == 0) today.dayOfMonth else 28)
                val date = first.withDayOfMonth(day)
                repo.saveTx(Tx(type = TxType.EXPENSE, amountMinor = 850L + (i * 977L + m * 1313L) % 7400L, categoryId = cat, date = date.toString(), month = date.toString().take(7), note = note))
            }
            repo.saveTx(Tx(type = TxType.INCOME, amountMinor = 150000L + m * 9000, categoryId = "allowance", date = first.toString(), month = first.toString().take(7), note = "From home"))
        }
        db.txs().insert(Tx(type = TxType.EXPENSE, amountMinor = 4550, categoryId = null, date = today.toString(), month = today.toString().take(7), status = TxStatus.PENDING, source = TxSource.SMS, counterparty = "KFC East Legon", smsSender = "MobileMoney", smsKey = "k1", smsBody = "Payment made for GHS 45.50 to KFC East Legon."))
        db.txs().insert(Tx(type = TxType.INCOME, amountMinor = 20000, categoryId = "gifts", date = today.toString(), month = today.toString().take(7), status = TxStatus.PENDING, source = TxSource.SMS, counterparty = "Kofi Mensah", smsSender = "MobileMoney", smsKey = "k2", smsBody = "Payment received for GHS 200.00 from Kofi Mensah."))
        db.subscriptions().insert(Subscription(name = "Daily Trivia", nameKey = "dailytrivia", sender = "1355", priceMinor = 50, period = "daily", cancelSmsTo = "1355", cancelSmsText = "STOP TRIVIA", firstSeen = today.toString(), lastCharged = today.toString(), chargeCount = 9, paidMinor = 450))
    }

    private fun walk(tag: String) {
        ins.targetContext.startActivity(Intent(ins.targetContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        d.wait(Until.hasObject(By.text("Overview")), 15000)
        shot("$tag-01-overview"); swipe(); shot("$tag-02-overview-scrolled"); swipe(); swipe(); shot("$tag-03-overview-end")
        tap(By.text("Activity")); shot("$tag-04-activity"); swipe(); shot("$tag-05-activity-scrolled")
        tap(By.text("Reports")); shot("$tag-06-reports"); swipe(); shot("$tag-07-reports-scrolled")
        tap(By.text("Budgets")); shot("$tag-08-budgets"); swipe(); shot("$tag-09-budgets-scrolled"); swipe(false); swipe(false)
        tap(By.desc("Settings")); shot("$tag-10-settings"); swipe(); shot("$tag-11-settings-scrolled"); swipe(); swipe(); shot("$tag-12-settings-end")
        d.pressBack(); Thread.sleep(800)
        tap(By.text("Transport")); shot("$tag-13-budget-dialog"); tap(By.text("Cancel"))
        tap(By.text("Overview")); swipe(false); swipe(false); swipe(false)
        tap(By.textContains("texts to check")); shot("$tag-14-review"); d.pressBack(); Thread.sleep(800)
        tap(By.textContains("airtime subscription")); shot("$tag-15-subscriptions")
        tap(By.text("Cancel it")); shot("$tag-16-cancel-dialog"); tap(By.text("Close")); d.pressBack(); Thread.sleep(800)
        tap(By.desc("Add entry")); tap(By.text("Food")); shot("$tag-17-new-entry")
        tap(By.desc("Amount")); ins.sendStringSync("45.50"); shot("$tag-18-new-entry-typing")
        d.pressBack(); Thread.sleep(500)
        tap(By.text("Save")); shot("$tag-19-saved")
        d.wait(Until.hasObject(By.text("Overview")), 5000) || error("Save did not return to Overview")
    }

    @Test fun screens() {
        seed()
        val mode = InstrumentationRegistry.getArguments().getString("mode") ?: "light"
        d.executeShellCommand("cmd uimode night " + if (mode == "dark") "yes" else "no"); walk(mode)
        // tab bar while the pill is moving
        d.findObject(By.text("Budgets"))?.click(); Thread.sleep(110); d.takeScreenshot(File(dir, "$mode-20-pill-moving.png"))
    }
}
