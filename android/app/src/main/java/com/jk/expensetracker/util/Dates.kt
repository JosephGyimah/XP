package com.jk.expensetracker.util

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object Dates {
    private val fmtMonthLong = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())
    private val fmtMonthOnly = DateTimeFormatter.ofPattern("LLLL", Locale.getDefault())
    private val fmtMonthShort = DateTimeFormatter.ofPattern("MMM", Locale.getDefault())
    private val fmtMonthShortYear = DateTimeFormatter.ofPattern("MMM yyyy", Locale.getDefault())
    private val fmtDayMonth = DateTimeFormatter.ofPattern("d MMMM", Locale.getDefault())
    private val fmtDay = DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())
    private val fmtDayYear = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.getDefault())

    fun thisMonth(): String = YearMonth.now().toString()
    fun today(): LocalDate = LocalDate.now()
    fun fromMillis(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate()

    fun shift(month: String, by: Int): String = YearMonth.parse(month).plusMonths(by.toLong()).toString()

    /** Months ending at [end], oldest first. */
    fun monthsEnding(end: String, count: Int): List<String> =
        (count - 1 downTo 0).map { shift(end, -it) }

    fun monthLabel(month: String): String = YearMonth.parse(month).format(fmtMonthLong)
    /** The year only when it isn't this one: "December", "December 2025". */
    fun monthTitle(month: String): String =
        if (month.take(4) == thisMonth().take(4)) YearMonth.parse(month).format(fmtMonthOnly) else monthLabel(month)
    fun monthShort(month: String): String = YearMonth.parse(month).format(fmtMonthShort)
    fun monthShortYear(month: String): String = YearMonth.parse(month).format(fmtMonthShortYear)
    fun dayLabel(date: String): String = when (val d = LocalDate.parse(date)) {
        today() -> "Today"
        today().minusDays(1) -> "Yesterday"
        else -> d.format(if (d.year == today().year) fmtDay else fmtDayYear)
    }
    /** "24 December" */
    fun dayMonth(month: String, day: Int): String = YearMonth.parse(month).atDay(day).format(fmtDayMonth)
    fun daysIn(month: String): Int = YearMonth.parse(month).lengthOfMonth()
}
