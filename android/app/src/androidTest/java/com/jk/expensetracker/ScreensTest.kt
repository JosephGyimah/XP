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

    private fun shot(name: String) { Thread.sleep(900); d.takeScreenshot(File(dir, "$name.png")) }
    private fun tap(s: BySelector) {
        repeat(4) { // the node can be replaced between finding it and tapping it
            val o = d.wait(Until.findObject(s), 8000) ?: error("not found: $s")
            try { o.click(); Thread.sleep(700); return } catch (e: androidx.test.uiautomator.StaleObjectException) { Thread.sleep(300) }
        }
        error("kept changing: $s")
    }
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
        d.wait(Until.hasObject(By.text("Home")), 15000)
        shot("$tag-01-home");         tap(By.text("December")); Thread.sleep(700); shot("$tag-03-month-menu"); tap(By.text("November")); shot("$tag-04-november"); tap(By.text("November")); tap(By.text("December"))
        tap(By.text("Budgets")); shot("$tag-05-budgets"); tap(By.textStartsWith("Show ")); swipe(); shot("$tag-06-budgets-all"); swipe(false)
        tap(By.text("Transport")); shot("$tag-07-budget-dialog"); tap(By.text("Cancel")); d.pressBack(); Thread.sleep(800)
        tap(By.text("Activity")); shot("$tag-08-activity"); tap(By.desc("Search")); shot("$tag-09-search"); tap(By.desc("Close search"))
        tap(By.text("Reports")); shot("$tag-10-reports"); tap(By.text("Show more")); swipe(); shot("$tag-11-reports-more"); swipe(); swipe(); shot("$tag-12-reports-end")
        swipe(false); swipe(false); swipe(false); swipe(false)
        tap(By.text("Last 6 months")); tap(By.text("1 month")); shot("$tag-13-reports-1"); tap(By.text("December")); tap(By.text("6 months"))
        tap(By.text("Home")); tap(By.desc("Settings")); shot("$tag-14-settings")
        for ((i, row) in listOf("Transaction texts", "Categories", "Sync", "Import and export").withIndex()) { tap(By.text(row)); shot("$tag-15-settings-${i + 1}"); d.pressBack(); Thread.sleep(700) }
        tap(By.text("Currency")); shot("$tag-16-currency"); d.pressBack(); Thread.sleep(500)
        tap(By.text("Airtime subscriptions")); shot("$tag-17-subscriptions"); tap(By.text("Show more")); shot("$tag-18-subscriptions-more")
        tap(By.text("Cancel")); shot("$tag-19-cancel-dialog"); tap(By.text("Close")); d.pressBack(); Thread.sleep(700); d.pressBack(); Thread.sleep(700)
        tap(By.text("2 texts to check")); shot("$tag-20-check-1"); tap(By.text("Show text")); shot("$tag-21-check-text"); tap(By.text("Save")); shot("$tag-22-check-2"); tap(By.text("Save")); d.wait(Until.hasObject(By.text("1 airtime subscription")), 6000) || error("did not go back to Home"); shot("$tag-24-home-subscription")
        tap(By.desc("Add entry")); shot("$tag-25-new-entry"); ins.sendStringSync("45.50"); tap(By.text("Food")); shot("$tag-26-new-entry-typing")
        tap(By.text("More")); shot("$tag-27-more-categories")
        tap(By.text("Save")); d.wait(Until.hasObject(By.text("Home")), 5000) || error("Save did not go back")
        tap(By.text("Activity")); swipe(false); tap(By.text("Food")); shot("$tag-28-edit"); d.pressBack(); d.pressBack(); Thread.sleep(500)
    }

    @Test fun lastText() {
        seed()
        ins.targetContext.startActivity(Intent(ins.targetContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        tap(By.text("2 texts to check")); tap(By.text("Save")); d.wait(Until.hasObject(By.text("Check text")), 5000) || error("no second text")
        shot("last-1"); tap(By.text("Save"))
        d.wait(Until.hasObject(By.text("1 airtime subscription")), 6000) || error("did not go back to Home"); shot("last-2-home")
        // opening it again with nothing to check must stay put; the tabs must still work
        tap(By.text("Reports")); shot("last-3-reports"); tap(By.text("Home")); tap(By.desc("Add entry")); ins.sendStringSync("45.50"); tap(By.text("Food")); tap(By.text("Save"))
        d.wait(Until.hasObject(By.text("1 airtime subscription")), 6000) || error("save did not go back"); tap(By.text("Activity")); tap(By.text("Food")); d.wait(Until.hasObject(By.text("Edit entry")), 5000) || error("no edit"); shot("last-4-edit")
    }

    @Test fun screens() {
        seed()
        val mode = InstrumentationRegistry.getArguments().getString("mode") ?: "light"
        d.executeShellCommand("cmd uimode night " + if (mode == "dark") "yes" else "no"); walk(mode)
        // tab bar while the pill is moving
        d.findObject(By.text("Reports"))?.click(); Thread.sleep(110); d.takeScreenshot(File(dir, "$mode-30-pill-moving.png"))
    }
}
