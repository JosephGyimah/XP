package com.jk.expensetracker.data

import com.jk.expensetracker.sms.ParsedSms
import com.jk.expensetracker.sms.SmsParser
import com.jk.expensetracker.util.Dates
import com.jk.expensetracker.util.Money
import kotlinx.coroutines.flow.Flow

class Repository(private val db: AppDatabase, val prefs: Prefs) {

    val categories: Flow<List<Category>> = db.categories().observeAll()
    val pending: Flow<List<Tx>> = db.txs().observePending()
    val pendingCount: Flow<Int> = db.txs().observePendingCount()

    fun month(month: String): Flow<List<Tx>> = db.txs().observeMonth(month)
    fun range(from: String, to: String): Flow<List<Tx>> = db.txs().observeRange(from, to)

    suspend fun ensureDefaults() {
        if (db.categories().count() == 0) db.categories().insertAll(DefaultCategories.list)
    }

    // ---- entries ----

    suspend fun getTx(id: Long): Tx? = db.txs().get(id)
    suspend fun allConfirmed(): List<Tx> = db.txs().allConfirmed()

    suspend fun saveTx(tx: Tx): Long {
        val fixed = tx.copy(month = tx.date.take(7), updatedAt = System.currentTimeMillis())
        return if (fixed.id == 0L) db.txs().insert(fixed) else { db.txs().update(fixed); fixed.id }
    }

    suspend fun deleteTx(id: Long) = db.txs().delete(id)

    /** Puts a deleted entry back (used by Undo). */
    suspend fun restoreTx(tx: Tx) { db.txs().insertIgnore(tx) }

    suspend fun confirm(tx: Tx, categoryId: String?, type: String = tx.type) =
        db.txs().update(tx.copy(status = TxStatus.CONFIRMED, categoryId = categoryId, type = type, updatedAt = System.currentTimeMillis()))

    suspend fun dismiss(tx: Tx) =
        db.txs().update(tx.copy(status = TxStatus.DISMISSED, updatedAt = System.currentTimeMillis()))

    suspend fun confirmAllPending(): Int {
        val list = db.txs().allPending()
        list.forEach { confirm(it, it.categoryId) }
        return list.size
    }

    // ---- categories ----

    suspend fun saveCategory(c: Category) = db.categories().upsert(c)
    suspend fun nextCategorySort(): Int = db.categories().maxSort() + 1

    suspend fun deleteCategory(id: String) {
        db.txs().clearCategory(id)
        db.categories().delete(id)
    }

    // ---- transaction texts ----

    /**
     * Reads one text. If it is a transaction that is not stored yet, adds it as a pending
     * entry for the user to review and returns it. Otherwise returns null.
     */
    suspend fun addSmsTransaction(sender: String, body: String, timestampMillis: Long): Tx? {
        val parsed = SmsParser.parse(sender, body) ?: return null
        val id = parsed.transactionId
        if (id != null && db.txs().existsReference(id, parsed.amountMinor)) return null

        val date = Dates.fromMillis(timestampMillis)
        val categoryId = parsed.counterparty?.let { db.txs().lastCategoryFor(it) }
            ?: guessCategory(parsed, body)
        val tx = Tx(
            type = parsed.type,
            amountMinor = parsed.amountMinor,
            categoryId = categoryId,
            date = date.toString(),
            month = date.toString().take(7),
            note = noteFor(parsed),
            status = TxStatus.PENDING,
            source = TxSource.SMS,
            counterparty = parsed.counterparty,
            reference = id,
            smsSender = sender,
            smsKey = SmsParser.key(sender, body),
            smsBody = body,
        )
        val newId = db.txs().insertIgnore(tx)
        return if (newId == -1L) null else tx.copy(id = newId)
    }

    private fun noteFor(p: ParsedSms): String = listOfNotNull(
        p.counterparty?.let { if (p.type == TxType.INCOME) "From $it" else "To $it" },
        p.reference,
        p.feeMinor.takeIf { it > 0 }?.let { "fee " + Money.plain(it) },
    ).joinToString(" · ")

    private suspend fun guessCategory(p: ParsedSms, body: String): String? {
        val text = (body + " " + (p.counterparty ?: "")).lowercase()
        val existing = db.categories().all().filter { it.kind == p.type }.map { it.id }.toSet()
        val rules = if (p.type == TxType.EXPENSE) expenseRules else incomeRules
        return rules.firstOrNull { (_, words) -> words.any { it in text } }?.first?.takeIf { it in existing }
    }

    private val expenseRules = listOf(
        "data" to listOf("airtime", "bundle", " data "),
        "transport" to listOf("bolt", "uber", "yango", "taxi", "trotro", "fuel", "goil", "star oil", "shell"),
        "rent" to listOf("ecg", "electricity", "prepaid", "gwcl", "water", "dstv", "gotv", "rent"),
        "food" to listOf("restaurant", "kfc", "pizza", "chicken", "food", "kitchen", "chop", "glovo"),
        "shopping" to listOf("shoprite", "melcom", "game store", "palace", "china mall", "jumia", "max mart"),
        "school" to listOf("university", "school", "fees", "hall"),
        "fun" to listOf("netflix", "spotify", "steam", "playstation", "showmax", "cinema"),
        "health" to listOf("pharmacy", "hospital", "clinic", "chemist"),
    )
    private val incomeRules = listOf(
        "work" to listOf("salary", "payroll", "wages"),
    )
}
