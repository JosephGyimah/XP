package com.jk.expensetracker.util

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object Dates {
    private val fmtMonthLong = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())
    private val fmtMonthShort = DateTimeFormatter.ofPattern("MMM", Locale.getDefault())
    private val fmtMonthShortYear = DateTimeFormatter.ofPattern("MMM yyyy", Locale.getDefault())
    private val fmtDay = DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())

    fun thisMonth(): String = YearMonth.now().toString()
    fun today(): LocalDate = LocalDate.now()
    fun fromMillis(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate()

    fun shift(month: String, by: Int): String = YearMonth.parse(month).plusMonths(by.toLong()).toString()

    /** Months ending at [end], oldest first. */
    fun monthsEnding(end: String, count: Int): List<String> =
        (count - 1 downTo 0).map { shift(end, -it) }

    fun monthLabel(month: String): String = YearMonth.parse(month).format(fmtMonthLong)
    fun monthShort(month: String): String = YearMonth.parse(month).format(fmtMonthShort)
    fun monthShortYear(month: String): String = YearMonth.parse(month).format(fmtMonthShortYear)
    fun dayLabel(date: String): String = LocalDate.parse(date).format(fmtDay)
    fun daysIn(month: String): Int = YearMonth.parse(month).lengthOfMonth()
}
