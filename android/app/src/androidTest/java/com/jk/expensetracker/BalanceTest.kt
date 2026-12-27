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
class BalanceTest {
    private val ins = InstrumentationRegistry.getInstrumentation()
    private val app get() = ins.targetContext.applicationContext as ExpenseApp
    private val db get() = AppDatabase.get(app)
    private val repo get() = app.repo
    private val d = UiDevice.getInstance(ins)
    private val files get() = ins.targetContext.getExternalFilesDir(null)!!
    private val mode = InstrumentationRegistry.getArguments().getString("mode") ?: "light"
    private var n = 0
    private val today = Dates.today().toString()
    private val month = Dates.thisMonth()

    private fun step(s: String) = File(files, "steps.txt").appendText(s + "\n")
    private fun shot(name: String) { Thread.sleep(600); d.takeScreenshot(File(File(files, "shots").apply { mkdirs() }, "$mode-%02d-$name.png".format(++n))) }
    private fun <T> on(s: BySelector, act: (UiObject2) -> T) {
        repeat(5) {
            val o = d.wait(Until.findObject(s), 5000) ?: run { ins.uiAutomation.clearCache(); d.wait(Until.findObject(s), 5000) } ?: run { shot("STOPPED"); error("not found: $s") }
            try { act(o); Thread.sleep(500); return } catch (e: StaleObjectException) { Thread.sleep(300) }
        }
        error("kept changing: $s")
    }
    private fun tap(s: BySelector) = on(s) { it.click() }
    private fun tap(t: String) = tap(By.text(t))
    private fun sees(s: BySelector, what: String) { if (d.wait(Until.hasObject(s), 5000) != true) { ins.uiAutomation.clearCache(); step("--  read the screen again for $what"); if (d.wait(Until.hasObject(s), 6000) != true) { shot("STOPPED"); error("missing: $what") } }; step("ok  $what") }
    private fun sees(t: String) = sees(By.text(t), "\"$t\" on screen")
    private fun eq(what: String, got: Any?, want: Any?) { if (got != want) { shot("STOPPED"); error("$what: got $got, want $want") }; step("ok  $what") }
    private fun type(t: String) { Thread.sleep(900); ins.sendStringSync(t); Thread.sleep(300) }
    private fun money(v: Long) = Money.format(v, "GHS")
    private fun all() = runBlocking { db.txs().all() }
    private fun fingerprint() = runBlocking {
        db.categories().all().joinToString("|") { "${it.id},${it.name},${it.budgetMinor}" } + "\n" + db.txs().all().sortedBy { it.id }.joinToString("|") { "${it.uid},${it.amountMinor},${it.categoryId},${it.date},${it.status},${it.note}" }
    }
    /** Every saved entry, added up here one by one, without the app's own sum. */
    private fun addUp(): Long { var s = 0L; for (t in all()) if (t.status == "confirmed" && t.date <= today) { if (t.type == "income") s += t.amountMinor else s -= t.amountMinor }; return s }
    private fun balance(want: Long, why: String) { sees(By.text(money(want)), "$why: ${money(want)}") }
    private fun save(minor: Long, type: String = "expense", date: String = today, cat: String? = "food", note: String = "") =
        runBlocking { repo.saveTx(Tx(type = type, amountMinor = minor, categoryId = cat, date = date, month = date.take(7), note = note)) }
    private fun text(amount: String, id: String, at: Long) = runBlocking {
        repo.handleSms("MobileMoney", "Payment made for GHS $amount to KOFI MENSAH. Current Balance: GHS 100.00. Available Balance: GHS 100.00. Reference: lunch. Transaction ID: $id. Fee was GHS 0.00 Tax charged: GHS 0.20.", at).tx!!
    }
    private fun open() { ins.targetContext.startActivity(Intent(ins.targetContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)); d.wait(Until.hasObject(By.text("Home")), 20000); Thread.sleep(1500); tap("Reports"); sees("Account balance") }

    @Test fun flows() {
        File(files, "steps.txt").writeText("")
        val kept = File(files, "before.txt").readText()
        eq("every entry and budget is the same after the update", fingerprint(), kept)
        eq("there is something to add up", all().size > 40 && all().any { it.status == "pending" }, true)
        open()
        balance(addUp(), "not set: same as adding up every entry"); sees("Entries only. Tap to set the real amount."); shot("not-set")
        for (v in listOf("Categories", "Days", "Pace")) { tap(v); balance(addUp(), "same on $v"); shot("not-set-$v") }
        tap(Dates.monthTitle(month)); val prev = Dates.shift(month, -1); tap(Dates.monthTitle(prev)); Thread.sleep(700); balance(addUp(), "same when last month is showing")
        tap(Dates.monthTitle(prev)); tap(Dates.monthTitle(month)); tap("Months")

        // set it
        tap("Account balance"); sees("What you have now"); shot("page"); tap("Save"); sees("Enter an amount"); type("500"); shot("typed"); tap("Save")
        balance(50000, "shows what was typed"); eq("hint is gone", d.hasObject(By.textStartsWith("Entries only")), false); eq("setting it touched no entry or budget", fingerprint(), kept); shot("set")
        for (v in listOf("Categories", "Days", "Pace")) { tap(v); balance(50000, "same on $v"); shot("set-$v") }; tap("Months")

        // new entries move it, through the screen first
        tap(By.desc("Add entry")); type("45.50"); if (!d.hasObject(By.text("Food"))) d.pressBack(); tap("Food"); tap("Save"); balance(45450, "money out comes off"); shot("after-entry")
        save(10000, "income", cat = "allowance"); balance(55450, "money in goes on")
        val old = Dates.today().minusDays(1).toString()
        val oldId = save(700, date = old, note = "forgot"); save(900, date = Dates.today().plusDays(1).toString()); Thread.sleep(500); balance(55450, "not moved by an entry from before it was set, or one for tomorrow")
        // texts
        val was = System.currentTimeMillis()
        val early = text("20.00", "41234567890", was - 3600_000); val late = text("30.00", "41234567891", was); Thread.sleep(500); balance(55450, "texts to check don't count yet")
        runBlocking { repo.confirm(early, "food"); repo.confirm(late, "food") }; balance(52450, "a text from before it was set doesn't move it, a later one does")
        runBlocking { val p = db.txs().allPending(); eq("the text from before the update is still waiting", p.size, 1); repo.confirm(p.single(), "food") }; balance(52450, "nor does that one")
        // edit, delete, undo
        val x = save(1000, note = "snack"); balance(51450, "one more"); runBlocking { repo.saveTx(repo.getTx(x)!!.copy(amountMinor = 1550)) }; balance(50900, "editing it moves the balance")
        val gone = runBlocking { repo.getTx(x)!! }; runBlocking { repo.deleteTx(x) }; balance(52450, "deleting it gives the money back"); runBlocking { repo.restoreTx(gone) }; balance(50900, "undo takes it off again")
        runBlocking { repo.deleteTx(oldId) }; Thread.sleep(500); balance(50900, "deleting an older one changes nothing")

        // correct it, remove it, undo
        tap("Account balance"); sees("What you have now"); sees(By.text("509"), "page opens with the balance now"); type("1234567.89"); shot("typed-over"); tap("Save"); balance(123456789, "typed again"); shot("large")
        save(100); balance(123456689, "counts on from the new amount")
        tap("Account balance"); tap("Remove"); balance(addUp(), "removed: back to every entry"); tap("Undo"); balance(123456689, "undo brings it back")
        save(200); balance(123456489, "and still counts")
        // nothing, then below nothing
        tap("Account balance"); type("0"); tap("Save"); balance(0, "zero is allowed"); save(2500); balance(-2500, "below zero"); shot("below-zero")
        tap("Account balance"); sees("What you have now"); type("321.40"); tap("Save"); balance(32140, "set for the restart")
        File(files, "last.txt").writeText(fingerprint())
    }

    /** The app was closed and opened again. */
    @Test fun afterRestart() {
        n = 40; open(); balance(32140, "still there after closing the app"); save(140); balance(32000, "and still counting"); shot("restarted")
        // someone with no entries at all
        runBlocking { db.txs().all().forEach { repo.deleteTx(it.id) } }; balance(32140, "only what was typed is left"); repo.setBalance(null); balance(0, "empty and not set"); shot("empty")
    }
}
