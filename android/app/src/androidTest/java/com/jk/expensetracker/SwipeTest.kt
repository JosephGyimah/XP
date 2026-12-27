package com.jk.expensetracker

import android.content.Intent
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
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
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class SwipeTest {
    private val ins = InstrumentationRegistry.getInstrumentation()
    private val app get() = ins.targetContext.applicationContext as ExpenseApp
    private val db get() = AppDatabase.get(app)
    private val d = UiDevice.getInstance(ins)
    private val files get() = ins.targetContext.getExternalFilesDir(null)!!
    private val mode = InstrumentationRegistry.getArguments().getString("mode") ?: "light"
    private var n = 0
    private val w get() = d.displayWidth
    private val h get() = d.displayHeight
    private val mid get() = h * 55 / 100
    private val tabs = listOf("Home", "Activity", "Budgets", "Reports")
    private val marks = listOf(By.desc("Settings"), By.desc("Search"), By.textStartsWith("Left of"), By.text("Account balance"))

    private fun step(s: String) = File(files, "steps.txt").appendText(s + "\n")
    private fun shot(name: String) { d.takeScreenshot(File(File(files, "shots").apply { mkdirs() }, "$mode-%02d-$name.png".format(++n))) }
    private fun <T> on(s: BySelector, act: (UiObject2) -> T) {
        repeat(5) {
            val o = d.wait(Until.findObject(s), 5000) ?: run { ins.uiAutomation.clearCache(); d.wait(Until.findObject(s), 5000) } ?: run { shot("STOPPED"); error("not found: $s") }
            try { act(o); Thread.sleep(500); return } catch (e: StaleObjectException) { Thread.sleep(300) }
        }
        error("kept changing: $s")
    }
    private fun tap(s: BySelector) = on(s) { it.click() }
    private fun tap(t: String) = tap(By.text(t))
    private fun yes(what: String, ok: Boolean, more: Any? = "") { if (!ok) { shot("STOPPED"); error("$what: $more") }; step("ok  $what") }
    private fun sees(s: BySelector, what: String) { if (d.wait(Until.hasObject(s), 6000) != true) { ins.uiAutomation.clearCache(); yes(what, d.wait(Until.hasObject(s), 6000) == true) } else step("ok  $what") }
    private fun gone(s: BySelector, what: String) { ins.uiAutomation.clearCache(); yes(what, d.wait(Until.gone(s), 6000) == true) }
    private fun fingerprint() = runBlocking { db.categories().all().joinToString("|") { "${it.id},${it.name},${it.budgetMinor}" } + "\n" + db.txs().all().sortedBy { it.id }.joinToString("|") { "${it.uid},${it.amountMinor},${it.categoryId},${it.date},${it.status},${it.note}" } }
    private fun open() { ins.targetContext.startActivity(Intent(ins.targetContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)); d.wait(Until.hasObject(By.text("Home")), 20000); Thread.sleep(2500) }

    // ---- a finger ----
    private var down = 0L; private var fx = 0f; private var fy = 0f
    private fun send(a: Int, x: Float, y: Float) { fx = x; fy = y; val e = MotionEvent.obtain(down, SystemClock.uptimeMillis(), a, x, y, 0).apply { source = InputDevice.SOURCE_TOUCHSCREEN }; ins.uiAutomation.injectInputEvent(e, true); e.recycle() }
    private fun press(x: Float, y: Float) { down = SystemClock.uptimeMillis(); send(MotionEvent.ACTION_DOWN, x, y) }
    private fun move(x: Float, y: Float, ms: Long) { val x0 = fx; val y0 = fy; val t0 = SystemClock.uptimeMillis(); while (true) { val t = ((SystemClock.uptimeMillis() - t0).toFloat() / ms).coerceAtMost(1f); send(MotionEvent.ACTION_MOVE, x0 + (x - x0) * t, y0 + (y - y0) * t); if (t >= 1f) return; Thread.sleep(6) } }
    private fun lift() = send(MotionEvent.ACTION_UP, fx, fy)
    private fun swipe(x0: Float, y0: Float, x1: Float, y1: Float, ms: Long = 180) { press(x0, y0); move(x1, y1, ms); lift() }
    private fun next(ms: Long = 180) = swipe(w * .8f, mid.toFloat(), w * .25f, mid.toFloat(), ms)
    private fun prev(ms: Long = 180) = swipe(w * .25f, mid.toFloat(), w * .8f, mid.toFloat(), ms)

    private fun lit() = tabs.filter { t -> d.findObjects(By.selected(true)).any { o -> try { o.text == t || o.contentDescription == t || o.hasObject(By.text(t)) } catch (e: StaleObjectException) { false } } }
    /** Stopped on section [i]: its own part of the screen is there, the others' isn't, and its tab is the lit one. */
    private fun at(i: Int, why: String) {
        Thread.sleep(900); var ok = false
        for (k in 1..12) { ins.uiAutomation.clearCache(); val o = d.findObject(marks[i]); ok = o != null && marks.withIndex().all { (j, m) -> j == i || !d.hasObject(m) } && lit() == listOf(tabs[i]); if (ok) break; Thread.sleep(400) }
        yes("$why: on ${tabs[i]}", ok, "there: ${marks.map { d.hasObject(it) }}, lit: ${lit()}, in ${d.currentPackageName}: ${d.findObjects(By.clazz("android.widget.TextView")).take(12).map { it.text }}")
    }

    @Test fun flows() {
        File(files, "steps.txt").writeText("")
        val kept = File(files, "before.txt").readText(); yes("every entry and budget is the same after the update", fingerprint() == kept)
        open(); at(0, "opens"); shot("home")
        // the screens
        press(w * .8f, mid.toFloat()); move(w * .3f, mid.toFloat(), 300); Thread.sleep(500); shot("halfway"); ins.uiAutomation.clearCache()
        yes("both screens show while the finger is down", d.hasObject(marks[0]) || d.hasObject(marks[1])); lift(); at(1, "swipe left")
        next(); at(2, "again"); next(); at(3, "again"); shot("reports"); next(); at(3, "nothing past the last")
        prev(); at(2, "swipe right"); prev(); at(1, "again"); prev(); at(0, "again"); prev(); at(0, "nothing before the first")
        press(w * .6f, mid.toFloat()); move(w * .45f, mid.toFloat(), 600); Thread.sleep(300); lift(); at(0, "a small slow swipe goes back")
        next(90); Thread.sleep(350); next(90); at(2, "two quick swipes"); prev(90); Thread.sleep(350); prev(90); at(0, "and back")
        // up and down stays up and down, and the list keeps its place
        next(); at(1, "swipe"); swipe(w * .5f, h * .7f, w * .54f, h * .35f, 300); at0(1, "scrolling the list stays"); gone(By.desc("Search"), "the list moved")
        val row = d.findObjects(By.textContains("GH\u20B5")).map { it.visibleBounds }.first { it.top > h * .4 && it.top < h * .7 }
        val seen = d.findObjects(By.textContains("GH\u20B5")).map { it.text to it.visibleBounds.top }
        swipe(row.exactCenterX(), row.exactCenterY(), w * .15f, row.exactCenterY()); at(2, "a swipe that starts on an entry changes the screen"); prev(); at0(1, "back"); ins.uiAutomation.clearCache()
        val again = d.findObjects(By.textContains("GH\u20B5")).map { it.text to it.visibleBounds.top }; yes("the list kept its place", again == seen, "$seen / $again")
        press(row.exactCenterX(), row.exactCenterY()); Thread.sleep(900); lift(); Thread.sleep(600); sees(By.text("Edit"), "press and hold still opens the options"); shot("hold"); d.pressBack(); Thread.sleep(700)
        press(row.exactCenterX(), row.exactCenterY()); Thread.sleep(40); lift(); Thread.sleep(900); sees(By.text("Save"), "a tap opens the entry"); next(); Thread.sleep(800); d.findObject(By.text("Save"))?.visibleBounds?.let { swipe(it.exactCenterX() + w * .15f, it.exactCenterY(), it.exactCenterX() - w * .2f, it.exactCenterY()) }; Thread.sleep(1200); ins.uiAutomation.clearCache(); sees(By.text("Save"), "an open entry isn't swiped away"); leave("Save"); at0(1, "back in the list")
        ins.uiAutomation.clearCache(); yes("still in its place", d.findObjects(By.textContains("GH\u20B5")).map { it.text to it.visibleBounds.top } == seen)
        repeat(4) { swipe(w * .5f, h * .35f, w * .5f, h * .75f, 120); Thread.sleep(500) }; at(1, "top of the list")
        // search waits for you, and lets go of the keyboard
        tap(By.desc("Search")); tap(By.clazz("android.widget.EditText")); ins.sendStringSync("Trotro"); Thread.sleep(700); shot("search"); swipe(w * .8f, h * .35f, w * .2f, h * .35f); at(2, "swipe from search")
        yes("keyboard is put away", !d.executeShellCommand("dumpsys input_method").contains("mInputShown=true")); prev(); Thread.sleep(900); sees(By.text("Trotro"), "search is still there"); tap(By.desc("Close search")); at(1, "search closed")
        // Pace keeps its own drag
        tap("Reports"); at(3, "tap"); tap("Pace"); if (mode == "small") { swipe(w * .5f, h * .6f, w * .5f, h * .3f, 300); Thread.sleep(800) }; val days = Dates.daysIn(Dates.thisMonth()); val today = Dates.today().dayOfMonth
        fun dayText(k: Int): String = "Spent by ${Dates.dayMonth(Dates.thisMonth(), k.coerceAtMost(today))}"
        val c = d.wait(Until.findObject(By.desc("Running total")), 6000).visibleBounds; val cy = c.top + c.height() * .4f
        fun x(k: Int) = c.left + c.width() * k.toFloat() / days
        swipe(x(3), cy, x(9), cy, 400); sees(By.text(dayText(9)), "dragging on Pace picks the day"); swipe(x(20), cy, x(6), cy, 400); sees(By.text(dayText(6)), "both ways"); sees(By.desc("Running total"), "and the screen stays"); shot("pace")
        if (mode == "small") { swipe(w * .5f, h * .3f, w * .5f, h * .7f, 300); Thread.sleep(800) }; for (k in 1..3) { ins.uiAutomation.clearCache(); if (d.hasObject(By.text("Account balance"))) break; swipe(w * .5f, h * .3f, w * .5f, h * .7f, 300); Thread.sleep(900) }; val b = d.findObject(By.text("Account balance")).visibleBounds.exactCenterY(); swipe(w * .25f, b, w * .8f, b); at(2, "a swipe beside the chart moves on"); next(); at(3, "back to Reports"); sees(By.text(dayText(6)), "with the same chart and day"); tap("Months")
        // the bar
        val spots = tabs.map { t -> d.findObject(By.text(t)).visibleBounds }; val by = spots[0].exactCenterY()
        fun X(i: Float) = spots[0].exactCenterX() + (spots[3].exactCenterX() - spots[0].exactCenterX()) * i / 3
        tap("Home"); at(0, "tap Home from Reports"); press(X(0f), by); move(X(1.5f), by, 500); Thread.sleep(500); shot("bar-halfway"); move(X(2.1f), by, 200); Thread.sleep(300); lift(); at(2, "drag the pill to Budgets")
        press(X(0f), by); move(X(1f), by, 400); Thread.sleep(500); lift(); at(1, "started away from the pill: it comes to the finger"); swipe(X(1f), by, X(1.6f), by, 70); at(2, "a flick on the bar goes one further")
        swipe(X(2f), by, w - 3f, by, 250); at(3, "far past the end"); swipe(X(3f), by, w * .02f + 60, by, 500); at(0, "all the way back")
        for (i in listOf(3, 1, 2, 0)) { tap(tabs[i]); at(i, "tap") }
        press(X(3f), by); lift(); Thread.sleep(90); press(X(1f), by); lift(); at(1, "two taps in a hurry"); press(X(3f), by); lift(); Thread.sleep(120); prev(); Thread.sleep(1500); ins.uiAutomation.clearCache(); step("--  swiped while it was gliding: " + lit()); yes("and it comes to rest on one screen", marks.count { d.hasObject(it) } == 1)
        // back goes Home first
        tap("Budgets"); at(2, "Budgets"); d.pressBack(); at(0, "Back goes to Home first"); tap("Activity"); at(1, "Activity"); swipe(2f, mid.toFloat(), w * .5f, mid.toFloat(), 200); Thread.sleep(1200); ins.uiAutomation.clearCache(); step("--  a swipe from the very edge: " + lit())
        if (!d.hasObject(marks[0])) tap("Home"); at(0, "Home")
        // other screens aren't sections
        tap(By.desc("Settings")); sees(By.desc("Back"), "Settings"); val rows = d.findObject(By.text("Currency")).visibleBounds; for (y in listOf(rows.exactCenterY(), d.findObject(By.text("Sync")).visibleBounds.exactCenterY())) { swipe(w * .8f, y, w * .25f, y); Thread.sleep(900) }; ins.uiAutomation.clearCache(); yes("a swipe does nothing in Settings", d.hasObject(By.desc("Back")) && d.findObject(By.text("Currency"))?.visibleBounds == rows && d.hasObject(By.text("Import and export"))); d.pressBack(); at(0, "back from Settings")
        tap("Budgets"); at(2, "Budgets"); on(By.text("Transport")) { it.click() }; sees(By.text("Transport budget"), "a budget opens"); prev(); Thread.sleep(700); d.findObject(By.text("Save"))?.visibleBounds?.let { swipe(it.exactCenterX() - w * .15f, it.exactCenterY(), it.exactCenterX() + w * .2f, it.exactCenterY()) }; Thread.sleep(1200); ins.uiAutomation.clearCache(); sees(By.text("Transport budget"), "and isn't swiped away"); leave("Save"); at(2, "back to Budgets, not Home")
        // the month and turning the phone
        if (mode == "light") { d.setOrientationLeft(); Thread.sleep(3000); ins.uiAutomation.clearCache(); step("--  turned: " + lit()); shot("turned"); yes("turned: still Budgets", lit() == listOf("Budgets")); d.setOrientationNatural(); Thread.sleep(3000); at(2, "turned back") }
        // how evenly it moves
        measure("screens") { repeat(3) { next(); Thread.sleep(600) }; repeat(3) { prev(); Thread.sleep(600) } }
        measure("bar") { repeat(2) { swipe(X(0f), by, X(3f), by, 900); Thread.sleep(600); swipe(X(3f), by, X(0f), by, 900); Thread.sleep(600) } }
        tap("Activity"); at(1, "Activity"); measure("list, for comparison") { repeat(3) { swipe(w * .5f, h * .7f, w * .5f, h * .35f); Thread.sleep(600); swipe(w * .5f, h * .35f, w * .5f, h * .7f); Thread.sleep(600) } }
        yes("swiping changed nothing", fingerprint() == kept); step("done")
    }
    private fun leave(mark: String) { for (k in 1..3) { d.pressBack(); Thread.sleep(900); ins.uiAutomation.clearCache(); if (!d.hasObject(By.text(mark))) return } }
    /** Like [at], when the top of the screen is scrolled away. */
    private fun at0(i: Int, why: String) { Thread.sleep(1200); ins.uiAutomation.clearCache(); yes("$why: on ${tabs[i]}", lit() == listOf(tabs[i]), lit()) }
    private fun measure(name: String, act: () -> Unit) {
        d.executeShellCommand("dumpsys gfxinfo com.jk.expensetracker reset"); act(); val g = d.executeShellCommand("dumpsys gfxinfo com.jk.expensetracker framestats"); File(files, "frames-$name.txt").writeText(g)
        step("TIME $name: " + g.lines().filter { l -> listOf("Total frames", "Janky frames:", "50th", "90th", "95th", "Slow UI").any { l.contains(it) } }.joinToString("; ") { it.trim() })
        // the app's own share of each frame: from the start of the frame until it is handed to the graphics chip
        val own = ArrayList<Double>(); var head = emptyList<String>(); for (l in g.lines()) { if (l.startsWith("Flags,")) head = l.split(","); else if (head.isNotEmpty() && l.count { it == ',' } >= head.size - 1 && l.first().isDigit()) { val v = l.split(",")
            fun q(k: String) = v[head.indexOf(k)].toLong()
            if (q("Flags") == 0L) own.add((q("SyncStart") - q("HandleInputStart")) / 1e6) } }
        own.sort(); if (own.isNotEmpty()) step("TIME $name, the app's own work per frame: middle %.1f ms, 95%% under %.1f, longest %.1f, frames %d".format(own[own.size / 2], own[own.size * 95 / 100], own.last(), own.size))
    }

    /** The list in the released app, before the update. */
    @Test fun baseline() { open(); tap("Activity"); Thread.sleep(2000); measure("list, released app") { repeat(3) { swipe(w * .5f, h * .7f, w * .5f, h * .35f); Thread.sleep(600); swipe(w * .5f, h * .35f, w * .5f, h * .7f); Thread.sleep(600) } } }

    /** For the recording. */
    @Test fun demo() {
        open(); Thread.sleep(1500); val spots = tabs.map { t -> d.findObject(By.text(t)).visibleBounds }; val by = spots[0].exactCenterY()
        fun X(i: Float) = spots[0].exactCenterX() + (spots[3].exactCenterX() - spots[0].exactCenterX()) * i / 3
        repeat(3) { next(350); Thread.sleep(900) }; repeat(3) { prev(350); Thread.sleep(900) }
        Thread.sleep(500); press(X(0f), by); Thread.sleep(100); move(X(3f), by, 1800); Thread.sleep(200); move(X(1f), by, 1200); Thread.sleep(200); lift(); Thread.sleep(1200); press(X(3f), by); lift(); Thread.sleep(1200); press(X(0f), by); lift(); Thread.sleep(1500)
    }
}
