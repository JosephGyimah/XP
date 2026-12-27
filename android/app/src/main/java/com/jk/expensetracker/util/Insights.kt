package com.jk.expensetracker.util

import com.jk.expensetracker.data.Tx
import com.jk.expensetracker.data.TxType
import kotlin.math.ceil
import kotlin.math.pow

/** The sums behind the dial and the charts in Reports. No drawing here. The web version has the same ones in js/insights.js. */
object Insights {
    private fun Tx.day() = date.takeLast(2).toInt()
    private fun out(txs: List<Tx>, month: String) = txs.filter { it.type == TxType.EXPENSE && it.month == month }

    /** One category's share. [id] is null for entries whose category no longer exists. */
    data class Part(val id: String?, val value: Long)
    data class Split(val total: Long, val parts: List<Part>)

    /** Where the money went: one part per category, biggest first. */
    fun split(txs: List<Tx>, month: String, known: Set<String>): Split {
        val parts = out(txs, month).groupBy { t -> t.categoryId?.takeIf { it in known } }
            .map { (id, l) -> Part(id, l.sumOf { it.amountMinor }) }.sortedByDescending { it.value }
        return Split(parts.sumOf { it.value }, parts)
    }

    /** "38%", or "<1%" for something small that isn't nothing. */
    fun percent(value: Long, all: Long): String {
        val p = if (all > 0) value * 100.0 / all else 0.0
        return if (p > 0 && p < 1) "<1%" else "${Math.round(p)}%"
    }

    /** How many bars the dial has. */
    const val DIAL = 21

    /** The dial: how much of the budget is used. [bars] of them are filled, [turn] is where the pointer stands, 0 to 1. */
    data class Used(val text: String, val bars: Int, val turn: Float, val left: Long) { val over get() = left < 0 }

    /** Never says 100% while some is left, and never 100% or less once it's over. */
    fun used(spent: Long, budget: Long, count: Int = DIAL): Used {
        if (spent <= 0 || budget <= 0) return Used("0%", 0, 0f, maxOf(budget, 0))
        val p = spent * 100.0 / budget
        val n = when { spent > budget -> maxOf(101L, Math.round(p)); spent == budget -> 100L; else -> minOf(99L, Math.round(p)) }
        val text = when { n > 999 -> ">999%"; p < 1 -> "<1%"; else -> "$n%" }
        return Used(text, (spent * (count - 1) / budget + 1).coerceAtMost(count.toLong()).toInt(), (p / 100).coerceAtMost(1.0).toFloat(), budget - spent)
    }

    /** Money out on each day, first of the month at index 0. */
    private fun perDay(txs: List<Tx>, month: String): LongArray =
        LongArray(Dates.daysIn(month)).also { v -> out(txs, month).forEach { v[it.day() - 1] += it.amountMinor } }

    /** How many days of the month to look at: up to [today], or up to the last entry if that is later. */
    private fun upTo(v: LongArray, month: String, today: String): Int {
        val now = today.take(7)
        return if (month < now) v.size else maxOf(1, v.indexOfLast { it > 0 } + 1, if (month == now) today.takeLast(2).toInt() else 0)
    }

    /** [from] is the first day counted, [best] the day with the most money out (0 if none), [none] the days without any. */
    class Days(val values: LongArray, val end: Int, val from: Int) {
        val top: Long = values.max()
        val best: Int = if (top > 0) values.indexOf(top) + 1 else 0
        val counted: Int = end - from + 1
        val none: Int = values.slice(from - 1 until end).count { it == 0L }
        val average: Long = Math.round(values.sum().toDouble() / counted)
    }

    /** In someone's first month the count starts at their first entry, not on the 1st. */
    fun days(txs: List<Tx>, month: String, today: String): Days {
        val v = perDay(txs, month)
        val first = if (txs.any { it.month < month }) null else txs.filter { it.month == month }.minOfOrNull { it.day() }
        return Days(v, upTo(v, month, today), first ?: 1)
    }

    /** 0 for nothing, then 1 to 4. The curve keeps small days visible next to a day when rent was paid. */
    fun level(value: Long, top: Long): Int =
        if (value <= 0 || top <= 0) 0 else ceil(4 * (value.toDouble() / top).pow(0.7)).toInt().coerceIn(1, 4)

    /** Running totals. Index 0 is the start of day 1, so index d is the total by the end of day d. */
    class Pace(val now: LongArray, val end: Int, val before: LongArray, val beforeMonth: String) {
        val days: Int = now.size - 1
        val hasBefore: Boolean = before.last() > 0
        /** The same day of the month before, or its last day if that month was shorter. */
        fun beforeDay(day: Int): Int = day.coerceAtMost(before.size - 1)
        fun beforeAt(day: Int): Long = before[beforeDay(day)]
    }

    fun pace(txs: List<Tx>, month: String, today: String): Pace {
        fun running(v: LongArray) = LongArray(v.size + 1).also { s -> v.forEachIndexed { i, x -> s[i + 1] = s[i] + x } }
        val v = perDay(txs, month)
        val before = Dates.shift(month, -1)
        return Pace(running(v), upTo(v, month, today), running(perDay(txs, before)), before)
    }
}
