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
class ChartsTest {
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
    /** On a small phone the end of the card is below the fold. */
    private fun scroll(down: Boolean) { val x = d.displayWidth / 2; val a = d.displayHeight * 6 / 10; val b = d.displayHeight * 3 / 10; if (down) d.swipe(x, a, x, b, 20) else d.swipe(x, b, x, d.displayHeight * 7 / 10, 20); Thread.sleep(500) }
    private fun open(view: String) { if (mode == "small") scroll(false); tap(view) }
    private fun sees(s: BySelector, what: String) { if (d.wait(Until.hasObject(s), if (mode == "small") 2500 else 6000) != true && mode == "small") scroll(true); if (d.wait(Until.hasObject(s), 6000) != true) { ins.uiAutomation.clearCache(); step("--  read the screen again for $what"); if (d.wait(Until.hasObject(s), 8000) != true) { shot("STOPPED"); error("missing: $what") } }; step("ok  $what") }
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
        eq("entries and budgets are the same after the update", fingerprint(), File(files, "before.txt").readText())
        ins.targetContext.startActivity(Intent(ins.targetContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        d.wait(Until.hasObject(By.text("Home")), 20000); Thread.sleep(1500)
        tap("Reports"); sees("Last 6 months"); figures("months", month); shot("months")
        walk("full")
        // the month before, a whole one
        if (mode == "small") scroll(false)
        d.findObject(By.text(Dates.monthTitle(month))).click(); Thread.sleep(700); val prev = Dates.shift(month, -1); tap(Dates.monthTitle(prev)); Thread.sleep(700)
        for (v in listOf("Categories", "Days", "Pace")) { open(v); figures(v, prev); shot("last-month-$v") }
        eq("looking at charts changed nothing", fingerprint(), File(files, "before.txt").readText())
        if (mode == "small") scroll(false); tap(Dates.monthTitle(prev)); tap(Dates.monthTitle(month))

        // over budget
        runBlocking { val c = db.categories().get("food")!!; app.repo.setBudget("food", 5000); app.repo.setBudget("transport", 2000); app.repo.setBudget("data", 1000); app.repo.setBudget("rent", 1000); c }
        Thread.sleep(600); open("Pace"); figures("Pace", month); shot("over-Pace")
        // very large amounts
        runBlocking { app.repo.saveTx(Tx(type = TxType.EXPENSE, amountMinor = 1234567890L, categoryId = "rent", date = "$month-02", month = month, note = "Big")) }
        Thread.sleep(600); walk("large")
        // two entries in all
        runBlocking { db.txs().all().forEach { app.repo.deleteTx(it.id) }
            app.repo.saveTx(Tx(type = TxType.EXPENSE, amountMinor = 1250, categoryId = "food", date = Dates.today().toString(), month = month))
            app.repo.saveTx(Tx(type = TxType.EXPENSE, amountMinor = 40, categoryId = null, date = Dates.today().toString(), month = month)) }
        Thread.sleep(600); walk("two")
        // nothing at all
        runBlocking { db.txs().all().forEach { app.repo.deleteTx(it.id) } }
        Thread.sleep(600)
        for (v in listOf("Categories", "Days", "Pace")) { open(v); sees("Add money out and the chart fills in."); shot("empty-$v") }
        tap("Months"); sees("Last 6 months"); shot("empty-Months")
        step("done")
    }

    private fun cedi(v: Long) = Money.format(v, "GHS")
    private fun out(m: String) = all().filter { it.status == "confirmed" && it.type == "expense" && it.month == m }
    private fun day(t: Tx) = t.date.substring(8).toInt()

    private fun walk(name: String) { for (v in listOf("Categories", "Days", "Pace")) { open(v); figures(v, month); shot("$name-$v"); if (name == "full") touch(v) } }

    /** Adds the entries up on its own, the slow way, and looks for the same figures on the screen. */
    private fun figures(view: String, m: String) {
        val l = out(m); val total = l.sumOf { it.amountMinor }
        val end = if (m == month) Dates.today().dayOfMonth else Dates.daysIn(m)
        when (view) {
            "months" -> sees(cedi(total))
            "Categories" -> {
                val by = l.groupBy { it.categoryId }.mapValues { (_, x) -> x.sumOf { it.amountMinor } }
                val top = by.maxByOrNull { it.value }!!
                val name = runBlocking { top.key?.let { db.categories().get(it)?.name } } ?: "Uncategorised"
                sees("Most went to $name"); sees(cedi(top.value))
                sees("${Math.round(top.value * 100.0 / total)}% of ${Dates.monthTitle(m)}")
                by.entries.sortedByDescending { it.value }.take(5).forEach { sees(By.text(if (it.value < 1000) cedi(it.value) else if (it.value < 100_000_000) Money.whole(it.value, "GHS") else Money.short(it.value, "GHS")), "row ${it.key} ${it.value}") }
            }
            "Days" -> {
                val best = (1..31).maxByOrNull { d -> l.filter { day(it) == d }.sumOf { it.amountMinor } }!!
                sees(cedi(l.filter { day(it) == best }.sumOf { it.amountMinor }))
                val from = if (all().any { it.month < m && it.status == "confirmed" }) 1 else l.minOf { day(it) }
                sees("${(from..end).count { d -> l.none { day(it) == d } }} of ${end - from + 1}")
                sees(By.text(cedi(Math.round(total / (end - from + 1.0)))), "average day")
                for (d in listOf(1, best, end)) sees(By.descEndsWith(cedi(l.filter { day(it) == d }.sumOf { it.amountMinor })), "calendar day $d")
            }
            "Pace" -> {
                sees(cedi(total))
                val b = Dates.shift(m, -1); val pd = minOf(end, Dates.daysIn(b))
                val was = out(b).filter { day(it) <= pd }.sumOf { it.amountMinor }
                if (out(b).isNotEmpty()) { sees(cedi(was)); val diff = total - was; sees(By.textStartsWith("${Money.whole(kotlin.math.abs(diff), "GHS")} ${if (diff > 0) "more" else "less"} than by $pd"), "pace compared") }
                sees(cedi(runBlocking { db.categories().all().sumOf { it.budgetMinor } }))
            }
        }
    }

    /** Tapping a part of each chart moves the figures. */
    private fun touch(view: String) {
        val l = out(month)
        when (view) {
            "Categories" -> { tap("Transport"); sees("Spent on Transport"); sees(cedi(l.filter { it.categoryId == "transport" }.sumOf { it.amountMinor })); shot("tapped-category")
                on(By.descStartsWith("Food: ")) { it.click() }; sees("Spent on Food"); on(By.descStartsWith("Food: ")) { it.click() }; sees(By.textStartsWith("Most went to"), "tap again goes back") }
            "Days" -> { val t = l.first { day(it) != Dates.today().dayOfMonth }; val s = l.filter { it.date == t.date }.sumOf { it.amountMinor }
                on(By.descStartsWith(Dates.dayMonth(month, day(t)) + ":")) { it.click() }; sees(cedi(s)); sees(By.textContains(Dates.dayLabel(t.date)), "tapped day"); shot("tapped-day") }
            "Pace" -> { val o = d.findObject(By.desc("Running total")).visibleBounds; val at = 10
                d.click(o.left + o.width() * at / Dates.daysIn(month), o.centerY()); Thread.sleep(600)
                sees("Spent by ${Dates.dayMonth(month, at)}"); sees(cedi(l.filter { day(it) <= at }.sumOf { it.amountMinor })); shot("tapped-pace")
                d.swipe(o.left + o.width() * at / Dates.daysIn(month), o.centerY(), o.left + o.width() * 5 / Dates.daysIn(month), o.centerY(), 30); Thread.sleep(600)
                sees("Spent by ${Dates.dayMonth(month, 5)}"); sees(cedi(l.filter { day(it) <= 5 }.sumOf { it.amountMinor }))
                d.swipe(o.left + 20, o.centerY(), o.right - 2, o.centerY(), 30); Thread.sleep(600); sees("Spent by ${Dates.dayMonth(month, Dates.today().dayOfMonth)}") }
        }
    }
}
