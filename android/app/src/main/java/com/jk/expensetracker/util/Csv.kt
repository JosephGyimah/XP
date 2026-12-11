package com.jk.expensetracker.util

import com.jk.expensetracker.data.Category
import com.jk.expensetracker.data.Tx

/** Same format as the web version: date,type,category,amount,currency,note */
object Csv {
    const val HEADER = "date,type,category,amount,currency,note"

    fun cell(v: String): String =
        if (v.any { it == '"' || it == ',' || it == '\n' || it == '\r' }) "\"" + v.replace("\"", "\"\"") + "\"" else v

    fun row(vararg cells: String): String = cells.joinToString(",") { cell(it) }

    fun entries(txs: List<Tx>, categories: Map<String, Category>, currency: String): String =
        (listOf(HEADER) + txs.sortedWith(compareBy<Tx>({ it.date }, { it.id })).map { t ->
            row(t.date, t.type, categories[t.categoryId]?.name ?: "Uncategorised", Money.plain(t.amountMinor), currency, t.note)
        }).joinToString("\n")

    /** Splits CSV text into rows of cells, handling quotes. */
    fun parse(text: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val cell = StringBuilder()
        var quoted = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (quoted) {
                if (c == '"') {
                    if (i + 1 < text.length && text[i + 1] == '"') { cell.append('"'); i++ } else quoted = false
                } else cell.append(c)
            } else when (c) {
                '"' -> quoted = true
                ',' -> { row.add(cell.toString()); cell.setLength(0) }
                '\r' -> {}
                '\n' -> { row.add(cell.toString()); cell.setLength(0); rows.add(row); row = mutableListOf() }
                else -> cell.append(c)
            }
            i++
        }
        if (cell.isNotEmpty() || row.isNotEmpty()) { row.add(cell.toString()); rows.add(row) }
        return rows.filter { r -> r.any { it.isNotBlank() } }
    }
}
