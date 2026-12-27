package com.jk.expensetracker.data

import com.jk.expensetracker.sms.ParsedSms
import com.jk.expensetracker.sms.SmsParser
import com.jk.expensetracker.sms.SubscriptionParser
import com.jk.expensetracker.sync.CloudSync
import com.jk.expensetracker.util.Dates
import com.jk.expensetracker.util.Money
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

class Repository(private val db: AppDatabase, val prefs: Prefs, val sync: CloudSync) {

    val categories: Flow<List<Category>> = db.categories().observeAll()
    val pending: Flow<List<Tx>> = db.txs().observePending()
    val pendingCount: Flow<Int> = db.txs().observePendingCount()
    val subscriptions: Flow<List<Subscription>> = db.subscriptions().observeAll()

    /**
     * Everything left. Starts from what the user said they had, and only entries after that moment move it: older ones were
     * already in the amount they typed. With nothing set it is all money in minus all money out.
     * An entry dated later than today waits for its day.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val balance: Flow<Long> = prefs.balance.flatMapLatest { b ->
        val today = Dates.today().toString()
        if (b.minor == null) db.txs().observeNetAfter("", 0, today) else db.txs().observeNetAfter(b.day, b.at, today).map { b.minor + it }
    }

    /** Called when a text shows a subscription we hadn't seen. Set by ExpenseApp to post a notification. */
    var onNewSubscription: ((Subscription) -> Unit)? = null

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
        val id = if (fixed.id == 0L) db.txs().insert(fixed) else { db.txs().update(fixed); fixed.id }
        sync.pushTx(fixed)
        return id
    }

    suspend fun deleteTx(id: Long) {
        val tx = db.txs().get(id) ?: return
        db.txs().delete(id)
        sync.deleteTx(tx.uid)
    }

    /** Puts a deleted entry back (used by Undo). */
    suspend fun restoreTx(tx: Tx) {
        val back = tx.copy(updatedAt = System.currentTimeMillis())
        db.txs().insertIgnore(back)
        sync.pushTx(back)
    }

    private suspend fun updateAndPush(tx: Tx) {
        db.txs().update(tx)
        sync.pushTx(tx)
    }

    suspend fun confirm(tx: Tx, categoryId: String?, type: String = tx.type) =
        updateAndPush(tx.copy(status = TxStatus.CONFIRMED, categoryId = categoryId, type = type, updatedAt = System.currentTimeMillis()))

    suspend fun dismiss(tx: Tx) =
        updateAndPush(tx.copy(status = TxStatus.DISMISSED, updatedAt = System.currentTimeMillis()))

    suspend fun confirmAllPending(): Int {
        val list = db.txs().allPending()
        list.forEach { confirm(it, it.categoryId) }
        return list.size
    }

    // ---- categories ----

    suspend fun saveCategory(c: Category) {
        db.categories().upsert(c)
        sync.pushCategory(c)
    }

    suspend fun getCategory(id: String): Category? = db.categories().get(id)

    /** 0 removes the budget. */
    suspend fun setBudget(categoryId: String, minor: Long) {
        db.categories().get(categoryId)?.let { saveCategory(it.copy(budgetMinor = minor)) }
    }

    /** Money out in a category in one month (yyyy-MM). [exceptId] leaves one entry out, e.g. the one being edited. */
    suspend fun spentIn(categoryId: String, month: String, exceptId: Long = 0): Long = db.txs().spentIn(categoryId, month, exceptId)

    suspend fun nextCategorySort(): Int = db.categories().maxSort() + 1

    suspend fun deleteCategory(id: String) {
        val now = System.currentTimeMillis()
        db.txs().inCategory(id).forEach { updateAndPush(it.copy(categoryId = null, updatedAt = now)) }
        db.categories().delete(id)
        sync.deleteCategory(id)
    }

    // ---- settings ----

    fun setCurrency(code: String) {
        prefs.setCurrency(code)
        sync.pushCurrency(code)
    }

    /** What the user has now. Null goes back to counting entries only. */
    fun setBalance(minor: Long?) = restoreBalance(Balance(minor, Dates.today().toString(), System.currentTimeMillis()))

    /** Puts [b] back as it was (used by Undo): it still counts from its own day and time. */
    fun restoreBalance(b: Balance) {
        val newest = b.copy(changed = System.currentTimeMillis())
        prefs.setBalance(newest)
        sync.pushBalance(newest)
    }

    // ---- texts ----

    /** What one text turned into. Both are null when the text was neither. */
    data class SmsOutcome(val tx: Tx?, val newSubscription: Subscription?)

    /** Reads one text: an airtime subscription text first, otherwise a Mobile Money or bank transaction. */
    suspend fun handleSms(sender: String, body: String, timestampMillis: Long): SmsOutcome {
        val sub = SubscriptionParser.parse(sender, body)
        if (sub != null) return addSubscriptionText(sender, body, timestampMillis, sub)
        return SmsOutcome(addSmsTransaction(sender, body, timestampMillis), null)
    }

    private suspend fun addSubscriptionText(
        sender: String,
        body: String,
        timestampMillis: Long,
        p: com.jk.expensetracker.sms.ParsedSubscription,
    ): SmsOutcome {
        val smsKey = SmsParser.key(sender, body)
        if (db.txs().getBySmsKey(smsKey) != null) return SmsOutcome(null, null) // this text was read before
        val dao = db.subscriptions()
        val key = SubscriptionParser.key(p.service)
        val date = Dates.fromMillis(timestampMillis).toString()
        val now = System.currentTimeMillis()

        val old = dao.getByKey(key)
        var sub = old ?: Subscription(name = p.service, nameKey = key, sender = sender.trim(), firstSeen = date)
        sub = sub.copy(
            priceMinor = p.priceMinor ?: sub.priceMinor,
            period = p.period ?: sub.period,
            cancelSmsTo = p.cancelSmsTo ?: sub.cancelSmsTo,
            cancelSmsText = p.cancelSmsText ?: sub.cancelSmsText,
            cancelUssd = p.cancelUssd ?: sub.cancelUssd,
            firstSeen = minOf(sub.firstSeen, date),
            updatedAt = now,
        )
        val lastSeen = old?.lastCharged
        val newStatus = when {
            p.kind == SubscriptionParser.CANCELLED -> SubStatus.CANCELLED
            // An older charge (from an inbox scan) doesn't undo a cancel.
            sub.status == SubStatus.CANCELLED && lastSeen != null && date <= lastSeen -> SubStatus.CANCELLED
            sub.status == SubStatus.CANCELLING && p.kind == SubscriptionParser.WELCOME -> SubStatus.CANCELLING
            else -> SubStatus.ACTIVE
        }
        sub = sub.copy(status = newStatus)

        // A charge becomes an expense to check, filed under Data & airtime.
        var tx: Tx? = null
        val price = p.priceMinor ?: sub.priceMinor
        if (p.kind == SubscriptionParser.CHARGE && price > 0) {
            val categoryId = db.categories().all().firstOrNull { it.id == "data" }?.id
            val entry = Tx(
                type = TxType.EXPENSE,
                amountMinor = price,
                categoryId = categoryId,
                date = date,
                month = date.take(7),
                note = "Airtime subscription",
                status = TxStatus.PENDING,
                source = TxSource.SMS,
                counterparty = sub.name,
                smsSender = sender,
                smsKey = smsKey,
                smsBody = body,
                createdAt = timestampMillis,
            )
            val newId = db.txs().insertIgnore(entry)
            if (newId != -1L) {
                sync.pushTx(entry)
                tx = entry.copy(id = newId)
                sub = sub.copy(
                    chargeCount = sub.chargeCount + 1,
                    paidMinor = sub.paidMinor + price,
                    lastCharged = maxOf(sub.lastCharged ?: date, date),
                )
            }
        } else {
            // Remember the text so an inbox scan doesn't count it twice.
            db.txs().insertIgnore(
                Tx(
                    type = TxType.EXPENSE, amountMinor = 0, categoryId = null, date = date, month = date.take(7),
                    note = "Airtime subscription text", status = TxStatus.DISMISSED, source = TxSource.SMS,
                    counterparty = sub.name, smsSender = sender, smsKey = smsKey,
                ),
            )
        }

        if (old == null) {
            val id = dao.insert(sub)
            sub = sub.copy(id = id)
        } else {
            dao.update(sub)
        }
        val isNew = old == null && sub.status != SubStatus.CANCELLED
        if (isNew && now - timestampMillis < 86_400_000L) onNewSubscription?.invoke(sub)
        return SmsOutcome(tx, if (isNew) sub else null)
    }

    suspend fun getSubscription(id: Long): Subscription? = db.subscriptions().get(id)

    suspend fun setSubscriptionStatus(s: Subscription, status: String) =
        db.subscriptions().update(s.copy(status = status, updatedAt = System.currentTimeMillis()))

    suspend fun deleteSubscription(id: Long) = db.subscriptions().delete(id)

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
            createdAt = timestampMillis,
        )
        val newId = db.txs().insertIgnore(tx)
        if (newId == -1L) return null
        sync.pushTx(tx)
        return tx.copy(id = newId)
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
