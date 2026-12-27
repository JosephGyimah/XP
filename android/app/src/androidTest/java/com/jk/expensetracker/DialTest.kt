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
class DialTest {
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
    private val cat get() = runBlocking { db.categories().all() }
    private fun spent(m: String): Long { var s = 0L; for (t in all()) if (t.status == "confirmed" && t.type == "expense" && t.month == m) s += t.amountMinor; return s }
    private fun budget(): Long { var s = 0L; for (c in cat) if (c.kind == "expense") s += c.budgetMinor; return s }
    private fun save(minor: Long, cat: String? = "food") = runBlocking { repo.saveTx(Tx(type = "expense", amountMinor = minor, categoryId = cat, date = today, month = month)) }
    private fun budgets(vararg b: Pair<String, Long>) = runBlocking { cat.forEach { c -> if (c.kind == "expense") repo.setBudget(c.id, b.toMap()[c.id] ?: 0L) } }
    /** Worked out here again, without the app's own sums. */
    private fun dial(why: String, m: String = month) {
        val s = spent(m); val b = budget(); val left = b - s; val p = s * 100.0 / b
        val text = when { s == 0L -> "0%"; p < 1 -> "<1%"; p > 999.5 -> ">999%"; left > 0 && p >= 99.5 -> "99%"; left < 0 && p < 100.5 -> "101%"; else -> "${Math.round(p)}%" }
        val a = Math.abs(left)
        val line = (if (a < 1_000_000) money(a) else if (a < 100_000_000) Money.whole(a, "GHS") else Money.short(a, "GHS")) + if (left < 0) " over" else " left"
        sees(By.desc("$text of the budget used, $line"), "$why: $text, $line")
    }
    private fun gone(s: BySelector, what: String) { ins.uiAutomation.clearCache(); if (d.wait(Until.gone(s), 6000) != true) { shot("STOPPED"); error("still there: $what") }; step("ok  $what") }
    private fun open() { ins.targetContext.startActivity(Intent(ins.targetContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)); d.wait(Until.hasObject(By.text("Home")), 20000); Thread.sleep(1500) }
    private val toDial = By.desc("Show the dial"); private val toAmount = By.desc("Show the amount"); private val anyDial = By.descContains("of the budget used")

    /** What each square card should say, worked out again from the saved entries. */
    private fun card(id: String?, why: String) {
        for (i in 1..12) { if (d.hasObject(By.desc(cardText(id)))) break; Thread.sleep(500) } // saving takes a moment
        val want = cardText(id); sees(By.desc(want), "$why: $want")
        val r = d.findObject(By.desc(want)).visibleBounds; if (!d.hasObject(By.text("Undo")) && Math.abs(r.width() - r.height()) > 4 && r.bottom < d.displayHeight * 8 / 10) { shot("STOPPED"); error("not square: $r") }
    }
    private fun cardText(id: String?): String {
        val c = cat.firstOrNull { it.id == id }; val b = c?.budgetMinor ?: 0L; var s = 0L
        for (t in all()) if (t.status == "confirmed" && t.type == "expense" && t.month == month && t.categoryId == id) s += t.amountMinor
        val left = b - s; val p = s * 100.0 / maxOf(b, 1L)
        val text = when { s == 0L -> "0%"; p < 1 -> "<1%"; p > 999.5 -> ">999%"; left > 0 && p >= 99.5 -> "99%"; left < 0 && p < 100.5 -> "101%"; else -> "${Math.round(p)}%" }
        return "${c?.name ?: "Uncategorised"}: " + if (b > 0) "$text used, ${if (Math.abs(left) < 100_000_000) Money.whole(Math.abs(left), "GHS") else Money.short(left, "GHS").removePrefix("-")} ${if (left < 0) "over" else "left"}" else if (s > 0) Money.whole(s, "GHS") + " spent" else "No budget"
    }
    private fun holdCard(name: String) { Thread.sleep(1500); on(By.descStartsWith("$name: ")) { it.longClick() } }

    @Test fun flows() {
        File(files, "steps.txt").writeText("")
        val kept = File(files, "before.txt").readText()
        eq("every entry and budget is the same after the update", fingerprint(), kept)
        open()
        sees(money(spent(month))); sees("${money(budget() - spent(month))} left"); eq("starts on the view people know", d.hasObject(anyDial), false); shot("home-before")
        tap(toDial); dial("home"); sees(money(spent(month))); shot("home-dial")
        tap("Budgets"); sees(money(budget() - spent(month))); gone(anyDial, "each page has its own choice"); shot("budgets-before")
        tap(toDial); dial("budgets"); sees(Money.whole(budget(), "GHS")); sees(By.textEndsWith("a day until the month ends"), "daily figure"); shot("budgets-dial")
        eq("looking changed nothing", fingerprint(), kept)
        // the categories as square cards
        tap(By.desc("Show as cards")); for (id in listOf("food", "rent", "data", "transport")) card(id, "budgets card"); shot("budgets-cards"); card("school", "no budget yet")
        sees("Categories"); dial("dial stays with the cards"); tap("Home"); sees(By.desc("Settings"), "on Home"); gone(By.descStartsWith("Food: "), "cards are chosen per page")
        tap(By.desc("Show as cards")); card("food", "home card"); card("rent", "home card"); shot("home-cards"); eq("cards changed nothing", fingerprint(), kept)
        on(By.descStartsWith("Food: ")) { it.click() }; sees("Categories"); if (mode == "small") { d.swipe(d.displayWidth / 2, d.displayHeight * 6 / 10, d.displayWidth / 2, d.displayHeight * 3 / 10, 20); Thread.sleep(700) }
        on(By.descStartsWith("School: ")) { it.click() }; sees("School budget"); type("80"); tap("Save"); Thread.sleep(700); card("school", "budget set from its card"); holdCard("School"); shot("hold-card"); tap("Remove budget"); card("school", "removed by holding it"); tap("Undo"); card("school", "undo"); runBlocking { repo.setBudget("school", 0) }; Thread.sleep(500)
        eq("budgets as before", budget(), 147000L); if (mode == "small") { d.swipe(d.displayWidth / 2, d.displayHeight * 3 / 10, d.displayWidth / 2, d.displayHeight * 7 / 10, 20); Thread.sleep(700) }
        val prev = Dates.shift(month, -1); tap(Dates.monthTitle(month)); tap(Dates.monthTitle(prev)); dial("last month", prev); shot("last-month")
        tap("Home"); dial("last month on Home", prev); tap(Dates.monthTitle(prev)); tap(Dates.monthTitle(month)); dial("this month again")
        save(5075); dial("after an entry"); tap("Activity"); tap("Reports"); sees("Account balance"); shot("reports"); tap("Home"); dial("back on Home")
        // over, just over, exactly, almost, a little, very large
        budgets("food" to 10000L, "rent" to 5000L); dial("over"); shot("home-over"); tap("Budgets"); dial("over"); card("food", "over"); card("rent", "over"); gone(By.textEndsWith("a day until the month ends"), "no daily figure when over"); shot("budgets-over")
        budgets("food" to spent(month) - 1); dial("one pesewa over"); budgets("food" to spent(month)); dial("exactly used up"); shot("exact"); budgets("food" to spent(month) + 1); dial("one pesewa left")
        budgets("food" to 100_000_000L); dial("a little of a lot"); shot("little"); save(1_234_567_890L, "rent"); dial("very large, over"); card("rent", "large, no budget"); shot("large-over"); tap("Home"); dial("very large, over"); shot("home-large-over")
        budgets("food" to 9_876_543_200L); dial("very large"); shot("home-large")
        // no budget at all: no dial and nothing to switch to
        budgets(); gone(anyDial, "no budget: no dial"); gone(toAmount, "no budget: no button"); sees("Spent"); shot("home-no-budget"); budgets("food" to 60000L, "rent" to 1_300_000_000L); dial("budget back, dial back")
        tap(toAmount); sees(By.textEndsWith(" left"), "amount again"); gone(anyDial, "home back to the amount"); card("rent", "cards stay without the big dial"); shot("home-back"); tap(By.desc("Show as a list")); gone(By.descStartsWith("Food: "), "home back to the list"); sees("Rent & bills")
        File(files, "last.txt").writeText(fingerprint())
    }

    /** The app was closed and opened again. */
    @Test fun afterRestart() {
        n = 40; eq("same entries after closing the app", fingerprint(), File(files, "last.txt").readText()); open()
        sees(By.textEndsWith(" left"), "Home still shows the amount"); eq("no dial on Home", d.hasObject(anyDial), false); tap("Budgets"); dial("Budgets still shows the dial"); card("food", "and its cards"); shot("restarted")
        runBlocking { db.txs().all().forEach { repo.deleteTx(it.id) } }; dial("nothing spent"); shot("nothing-spent"); tap(toAmount); gone(anyDial, "back to the amount"); step("done")
    }
}
