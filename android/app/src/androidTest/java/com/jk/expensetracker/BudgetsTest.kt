package com.jk.expensetracker

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import com.jk.expensetracker.data.*
import com.jk.expensetracker.ui.MainActivity
import com.jk.expensetracker.util.Dates
import com.jk.expensetracker.util.Money
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class BudgetsTest {
    private val ins = InstrumentationRegistry.getInstrumentation()
    private val app get() = ins.targetContext.applicationContext as ExpenseApp
    private val db get() = AppDatabase.get(app)
    private val d = UiDevice.getInstance(ins)
    private val files get() = ins.targetContext.getExternalFilesDir(null)!!
    private val mode = InstrumentationRegistry.getArguments().getString("mode") ?: "light"
    private var n = 0

    private fun step(s: String) = File(files, "steps.txt").appendText(s + "\n")
    private fun shot(name: String) { Thread.sleep(500); d.takeScreenshot(File(File(files, "shots").apply { mkdirs() }, "$mode-%02d-$name.png".format(++n))) }
    private fun <T> on(s: BySelector, act: (UiObject2) -> T) {
        repeat(5) {
            val o = d.wait(Until.findObject(s), 5000) ?: run { ins.uiAutomation.clearCache(); step("--  read the screen again for $s"); d.wait(Until.findObject(s), 5000) } ?: run { shot("STOPPED"); error("not found: $s") }
            try { act(o); Thread.sleep(500); return } catch (e: StaleObjectException) { Thread.sleep(300) }
        }
        error("kept changing: $s")
    }
    private fun tap(s: BySelector) = on(s) { it.click() }
    private fun tap(t: String) = tap(By.text(t))
    private fun hold(t: String) { d.wait(Until.hasObject(By.text(t)), 6000); Thread.sleep(2000); on(By.text(t)) { it.longClick() } } // let the page settle: this test phone draws slowly
    private fun sees(s: BySelector, what: String) { if (d.wait(Until.hasObject(s), 6000) != true) { shot("STOPPED"); error("missing: $what") }; step("ok  $what") }
    private fun sees(t: String) = sees(By.text(t), "\"$t\" on screen")
    private fun eq(what: String, got: Any?, want: Any?) { if (got != want) { shot("STOPPED"); error("$what: got $got, want $want") }; step("ok  $what") }
    private fun type(t: String) { Thread.sleep(900); ins.sendStringSync(t); Thread.sleep(300) }

    /** Opens the full category list, closing the keyboard first where it hides "More". */
    private fun showAll(name: String) {
        if (d.hasObject(By.text(name))) return
        if (!d.hasObject(By.text("More"))) { d.pressBack(); Thread.sleep(900); if (d.hasObject(By.text(name))) return }
        tap("More")
    }

    private val month get() = Dates.thisMonth()
    private fun all() = runBlocking { db.txs().all() }
    private fun byNote(note: String) = all().filter { it.note == note }
    private fun budget(id: String) = runBlocking { db.categories().all().first { it.id == id }.budgetMinor }
    private fun spent(id: String) = all().filter { it.status == "confirmed" && it.type == "expense" && it.categoryId == id && it.month == month }.sumOf { it.amountMinor }
    private fun left(id: String) = Money.format(budget(id) - spent(id), "GHS")
    private fun fingerprint() = runBlocking {
        db.categories().all().joinToString("|") { "${it.id},${it.name},${it.budgetMinor}" } + "\n" + db.txs().all().sortedBy { it.id }.joinToString("|") { "${it.uid},${it.amountMinor},${it.categoryId},${it.date},${it.status},${it.note}" }
    }

    /** Runs inside the released app. */
    @Test fun before() {
        runBlocking {
            val repo = app.repo
            repo.ensureDefaults()
            mapOf("food" to 60000L, "transport" to 30000L, "data" to 12000L, "rent" to 45000L).forEach { (id, b) ->
                repo.saveCategory(db.categories().all().first { it.id == id }.copy(budgetMinor = b))
            }
            repo.saveCategory(Category("gym-x", "Gym", TxType.EXPENSE, 0xFF6B8A1F, 0, 40))
            val today = Dates.today()
            val notes = listOf("food" to "Waakye", "transport" to "Trotro to Legon", "data" to "MTN bundle", "food" to "Groceries", "rent" to "Light bill")
            for (m in 0..2) {
                val first = today.withDayOfMonth(1).minusMonths(m.toLong())
                for (i in 0 until 14) {
                    val (cat, note) = notes[(i * 3 + m) % notes.size]
                    val date = first.withDayOfMonth(1 + (i * 7 + m * 3) % (if (m == 0) today.dayOfMonth else 28))
                    repo.saveTx(Tx(type = TxType.EXPENSE, amountMinor = 850L + (i * 977L + m * 1313L) % 5400L, categoryId = cat, date = date.toString(), month = date.toString().take(7), note = note))
                }
            }
            val t = today.toString(); val ym = t.take(7)
            repo.saveTx(Tx(type = TxType.INCOME, amountMinor = 150000L, categoryId = "allowance", date = t, month = ym, note = "From home"))
            repo.saveTx(Tx(type = TxType.EXPENSE, amountMinor = 2000, categoryId = "school", date = t, month = ym, note = "Old pens"))
            repo.saveTx(Tx(type = TxType.EXPENSE, amountMinor = 5000, categoryId = "food", date = t, month = ym, note = "Pizza"))
            db.txs().insert(Tx(type = TxType.EXPENSE, amountMinor = 3000, categoryId = "health", date = t, month = ym, status = TxStatus.PENDING, source = TxSource.SMS, counterparty = "Ernest Chemist", smsSender = "MobileMoney", smsKey = "k1", smsBody = "Payment made for GHS 30.00 to Ernest Chemist."))
        }
        File(files, "before.txt").writeText(fingerprint())
    }

    @Test fun flows() {
        File(files, "steps.txt").writeText("")
        androidx.test.uiautomator.Configurator.getInstance().waitForIdleTimeout = 1500 // messages are gone after 4 seconds
        eq("entries and budgets are the same after the update", fingerprint(), File(files, "before.txt").readText())
        ins.targetContext.startActivity(Intent(ins.targetContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        d.wait(Until.hasObject(By.text("Home")), 20000); shot("home")
        tap("Budgets"); sees(By.textContains("a day until"), "Budgets tab opens"); shot("budgets")

        // press and hold: edit
        tap("Activity"); shot("activity"); hold("Pizza"); sees("Edit"); sees("Delete"); shot("hold")
        val food = spent("food"); val count = all().size
        tap("Edit"); sees("Edit entry"); shot("edit"); on(By.desc("Amount")) { it.text = "60" }; tap("Save")
        sees("${Money.format(budget("food") - food - 1000, "GHS")} left for Food"); shot("edited")
        eq("editing changes that entry only", listOf(byNote("Pizza").single().amountMinor, all().size), listOf(6000L, count))
        eq("budget follows the edit", spent("food"), food + 1000)
        // press and hold: delete, undo, delete
        val uid = byNote("Pizza").single().uid
        Thread.sleep(4500)
        hold("Pizza"); tap("Delete"); sees("Entry deleted"); shot("deleted")
        eq("entry is gone", byNote("Pizza").size, 0); eq("budget gets it back", spent("food"), food - 5000)
        tap("Undo"); sees("Pizza"); eq("Undo brings the same entry back", byNote("Pizza").single().uid, uid)
        hold("Pizza"); tap("Delete"); Thread.sleep(700); eq("deleted for good", byNote("Pizza").size, 0)
        // a plain tap still opens it
        tap("Old pens"); sees("Edit entry")
        // an old entry in a category with no budget can still be corrected without setting one
        on(By.desc("Amount")) { it.text = "21" }; tap("Save"); sees("Old pens"); eq("old entry saved, no budget asked", listOf(byNote("Old pens").single().amountMinor, budget("school")), listOf(2100L, 0L))

        // money out, category has a budget
        tap(By.desc("Add entry")); type("45.50"); tap("Save"); sees("Pick a category"); shot("pick-category")
        eq("nothing saved without a category", all().size, count - 1)
        val before = budget("food") - spent("food")
        tap("Food"); tap("Save"); shot("just-saved"); sees("${Money.format(before - 4550, "GHS")} left for Food"); shot("saved-with-budget")
        eq("one entry added", all().size, count)
        tap("Budgets"); sees(By.text("${Money.whole(before - 4550, "GHS")} left"), "Food row shows what is left"); shot("budgets-after")

        // money out, category has no budget
        tap(By.desc("Add entry")); type("45.50"); showAll("Gym"); tap("Gym")
        tap("Add note"); type("Day pass"); shot("new-entry"); tap("Save"); sees("Gym budget"); shot("budget-first")
        eq("nothing saved yet", listOf(byNote("Day pass").size, budget("gym-x").toInt()), listOf(0, 0))
        tap(By.pkg("com.jk.expensetracker").desc("Back")); sees("New entry"); sees(By.text("45.50"), "amount still there after going back"); sees(By.text("Day pass"), "note still there"); shot("back-to-entry")
        eq("still nothing saved", listOf(byNote("Day pass").size, budget("gym-x").toInt()), listOf(0, 0))
        tap("Save"); sees("Gym budget"); tap("Save"); sees("Enter an amount above zero")
        d.pressBack(); if (d.wait(Until.hasObject(By.text("New entry")), 1500) != true) d.pressBack() // the first press may only close the keyboard
        sees("New entry"); sees(By.text("45.50"), "amount still there after the phone's back button"); tap("Save"); sees("Gym budget")
        if (mode == "light") { // turning the phone starts the screen over
            d.setOrientationLeft(); Thread.sleep(2500); d.setOrientationNatural(); Thread.sleep(2500); sees("Gym budget"); tap(By.desc("Each month"))
        }
        type("200"); sees("${Money.format(20000 - 4550, "GHS")} left after this entry"); shot("budget-typed"); tap("Save")
        sees("${Money.format(20000 - 4550, "GHS")} left for Gym"); shot("saved-new-budget")
        eq("entry and budget saved together", listOf(byNote("Day pass").single().amountMinor, budget("gym-x")), listOf(4550L, 20000L))

        // the budget rows
        on(By.text("Gym")) { it.longClick() }; sees("Edit budget"); shot("hold-budget"); tap("Remove budget"); sees("Gym budget removed"); eq("budget removed, entry kept", listOf(budget("gym-x"), byNote("Day pass").size.toLong()), listOf(0L, 1L))
        tap("Undo"); Thread.sleep(600); eq("Undo brings the budget back", budget("gym-x"), 20000L)
        tap("Gym"); sees("Gym budget"); shot("budget-page"); type("40"); sees("${Money.format(550, "GHS")} over"); tap("Save"); sees(By.text("${Money.whole(550, "GHS")} over"), "going over shows"); eq("budget changed", budget("gym-x"), 4000L); shot("over")

        // moving an entry to a category with no budget asks too
        tap("Activity"); hold("Day pass"); tap("Edit"); sees(By.desc("Amount"), "edit page is up"); showAll("Shopping"); tap("Shopping"); tap("Save"); sees("Shopping budget"); type("100"); tap("Save")
        sees("${Money.format(10000 - 4550, "GHS")} left for Shopping"); eq("moved from one budget to the other", listOf(spent("gym-x"), spent("shopping")), listOf(0L, 4550L))

        // a text in a category with no budget
        tap("Home"); tap("1 text to check"); tap("Save"); sees("Health budget"); shot("text-budget"); tap(By.pkg("com.jk.expensetracker").desc("Back")); sees("Check text"); eq("text still waiting", all().count { it.status == "pending" }, 1)
        tap("Save"); type("80"); tap("Save"); sees("${Money.format(8000 - 3000, "GHS")} left for Health"); eq("text counted", listOf(spent("health"), budget("health")), listOf(3000L, 8000L))
        // money in never asks
        tap(By.desc("Add entry")); type("10"); tap("Money in"); showAll("Gifts"); tap("Gifts"); tap("Save"); sees(By.desc("Add entry"), "money in saves straight away"); shot("home-end")
        tap("Reports"); shot("reports")
        step("done")
    }
}
