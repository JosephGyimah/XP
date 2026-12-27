package com.jk.expensetracker.util

import com.jk.expensetracker.data.Tx
import com.jk.expensetracker.data.TxType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class InsightsTest {
    private val today = "2026-12-24"
    private val dec = "2026-12"
    private fun tx(date: String, minor: Long, cat: String? = "food", type: String = TxType.EXPENSE) =
        Tx(type = type, amountMinor = minor, categoryId = cat, date = date, month = date.take(7))

    private val list = listOf(
        tx("2026-12-01", 10000), tx("2026-12-05", 2010), tx("2026-12-05", 20, "rent"), tx("2026-12-24", 500, "deleted"), tx("2026-12-24", 700, null),
        tx("2026-12-02", 90000, "work", TxType.INCOME), tx("2026-11-30", 6000), tx("2026-11-24", 4000),
    )

    @Test fun splitAddsUpAndIsBiggestFirst() {
        val s = Insights.split(list, dec, setOf("food", "rent"))
        assertEquals(13230L, s.total)
        assertEquals(listOf(Insights.Part("food", 12010), Insights.Part(null, 1200), Insights.Part("rent", 20)), s.parts)
        assertEquals("91%", Insights.percent(12010, s.total))
        assertEquals("<1%", Insights.percent(20, s.total))
        assertEquals(0L, Insights.split(emptyList(), dec, emptySet()).total)
    }

    @Test fun daysCountUpToToday() {
        val d = Insights.days(list, dec, today)
        assertEquals(listOf(24, 1, 1, 21, 24), listOf(d.end, d.from, d.best, d.none, d.counted))
        assertEquals(551L, d.average)
        assertEquals(2030L, d.values[4])
        assertEquals(30, Insights.days(list, "2026-11", today).end)
        assertEquals(24, Insights.days(emptyList(), dec, today).none)
    }

    @Test fun firstMonthStartsAtTheFirstEntry() {
        val d = Insights.days(listOf(tx("2026-12-20", 1000)), dec, today)
        assertEquals(listOf(20, 5, 4), listOf(d.from, d.counted, d.none))
        assertEquals(200L, d.average)
    }

    @Test fun paceRunsUpAndComparesTheSameDay() {
        val p = Insights.pace(list, dec, today)
        assertEquals(listOf(24, 31), listOf(p.end, p.days))
        assertEquals(listOf(13230L, 10000L, 4000L, 10000L), listOf(p.now[24], p.now[4], p.beforeAt(24), p.beforeAt(31)))
        val later = Insights.pace(listOf(tx("2026-12-28", 300)), dec, today)
        assertEquals(28, later.end)
        assertFalse(later.hasBefore)
        val feb = Insights.pace(listOf(tx("2027-01-31", 900), tx("2027-02-03", 100)), "2027-02", "2027-03-05")
        assertEquals(listOf(28L, 0L), listOf(feb.end.toLong(), feb.beforeAt(28)))
    }

    @Test fun dialIsNeverFullWhileSomethingIsLeft() {
        fun d(spent: Long, budget: Long) = Insights.used(spent, budget).let { "${it.text} ${it.bars} ${it.left}" }
        assertEquals("0% 0 1000", d(0, 1000))
        assertFalse(Insights.used(2000, 0).over)
        assertEquals("<1% 1 99999", d(1, 100000))
        assertEquals("35% 8 650", d(350, 1000))
        assertEquals("76% 16 240", d(760, 1000))
        assertEquals("99% 20 1", d(99999, 100000))
        assertEquals("100% 21 0", d(1000, 1000))
        assertEquals("101% 21 -1", d(100001, 100000))
        assertEquals(">999% 21 -99000", d(100000, 1000))
        assertEquals(listOf(0, 1, 4, 8, 10, 11, 11), listOf(0L, 1, 350, 760, 999, 1000, 1200).map { Insights.used(it, 1000, 11).bars })
        assertEquals(1f, Insights.used(5000, 1000).turn, 0f)
    }

    @Test fun levels() = assertEquals(listOf(0, 1, 1, 2, 4), listOf(0L, 1, 4, 30, 100).map { Insights.level(it, 100) })
}
