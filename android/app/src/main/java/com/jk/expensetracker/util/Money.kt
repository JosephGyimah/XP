package com.jk.expensetracker.util

import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

object Money {
    data class Currency(val code: String, val symbol: String, val name: String)

    val currencies = listOf(
        Currency("GHS", "GH₵", "Ghana cedi"),
        Currency("NGN", "₦", "Nigerian naira"),
        Currency("XOF", "CFA", "West African CFA franc"),
        Currency("KES", "KSh", "Kenyan shilling"),
        Currency("ZAR", "R", "South African rand"),
        Currency("USD", "$", "US dollar"),
        Currency("EUR", "€", "Euro"),
        Currency("GBP", "£", "British pound"),
        Currency("CAD", "CA$", "Canadian dollar"),
        Currency("INR", "₹", "Indian rupee"),
    )

    fun symbol(code: String): String = currencies.firstOrNull { it.code == code }?.symbol ?: code

    /** 123456 -> "GH₵1,234.56" */
    fun format(minor: Long, code: String): String {
        val nf = NumberFormat.getNumberInstance(Locale.US).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
        return (if (minor < 0) "-" else "") + symbol(code) + nf.format(abs(minor) / 100.0)
    }

    /** 36090 -> "GH₵361". For lists, where pesewas are only noise. */
    fun whole(minor: Long, code: String): String =
        (if (minor < 0) "-" else "") + symbol(code) + NumberFormat.getIntegerInstance(Locale.US).format((abs(minor) + 50) / 100)

    /** Compact form for chart labels: "GH₵1.2k". */
    fun short(minor: Long, code: String): String {
        val v = abs(minor) / 100.0
        val s = when {
            v >= 1_000_000 -> String.format(Locale.US, "%.1fm", v / 1_000_000)
            v >= 1_000 -> String.format(Locale.US, "%.1fk", v / 1_000)
            else -> String.format(Locale.US, "%.0f", v)
        }
        return (if (minor < 0) "-" else "") + symbol(code) + s
    }

    /** 123456 -> "1234.56" (for CSV and edit fields). */
    fun plain(minor: Long): String = String.format(Locale.US, "%.2f", minor / 100.0)

    /** "1,234.5" -> 123450. Null when empty, invalid or not above zero ([zero] allows 0 too). */
    fun parse(input: String, zero: Boolean = false): Long? =
        input.replace(",", "").trim().toBigDecimalOrNull()
            ?.takeIf { it.signum() > 0 || (zero && it.signum() == 0) }
            ?.movePointRight(2)
            ?.setScale(0, RoundingMode.HALF_UP)
            ?.toLong()
}
