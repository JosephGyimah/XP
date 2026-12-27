package com.jk.expensetracker.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jk.expensetracker.ExpenseApp
import com.jk.expensetracker.data.Balance
import com.jk.expensetracker.data.Category
import com.jk.expensetracker.data.SubStatus
import com.jk.expensetracker.data.Subscription
import com.jk.expensetracker.data.Tx
import com.jk.expensetracker.data.TxSource
import com.jk.expensetracker.data.TxType
import com.jk.expensetracker.sms.SmsImporter
import com.jk.expensetracker.util.Csv
import com.jk.expensetracker.util.Dates
import com.jk.expensetracker.util.Money
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import kotlin.math.abs

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = (application as ExpenseApp).repo
    private fun <T> kotlinx.coroutines.flow.Flow<T>.state(initial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)

    /** The month shown on Home, Activity, Budgets and at the end of Reports. yyyy-MM */
    val month = MutableStateFlow(Dates.thisMonth())

    /** Which chart Reports shows: "months", "cats", "days" or "pace". */
    val reportView = MutableStateFlow("months")

    /** How many months Reports compares: 3, 6 or 12. */
    val reportMonths = MutableStateFlow(6)

    val currency: StateFlow<String> = repo.prefs.currency
    val smsAuto: StateFlow<Boolean> = repo.prefs.smsAuto

    /** The other views that are switched on: "home-dial", "home-cards", "budgets-dial", "budgets-cards". */
    val views: StateFlow<Set<String>> = repo.prefs.views

    val categories: StateFlow<List<Category>> = repo.categories.state(emptyList())
    val monthTx: StateFlow<List<Tx>> = month.flatMapLatest { repo.month(it) }.state(emptyList())
    val pending: StateFlow<List<Tx>> = repo.pending.state(emptyList())
    val pendingCount: StateFlow<Int> = repo.pendingCount.state(0)
    val subscriptions: StateFlow<List<Subscription>> = repo.subscriptions.state(emptyList())

    /** Category ids, most used first. The pickers show these and keep the rest behind "More". */
    val usual: StateFlow<List<String>> = repo.range(Dates.shift(Dates.thisMonth(), -2), Dates.thisMonth())
        .map { l -> l.mapNotNull { it.categoryId }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Entries for the report window, plus the month before it (for comparisons). */
    val reportTx: StateFlow<List<Tx>> = combine(month, reportMonths) { m, n -> m to n }
        .flatMapLatest { (m, n) -> repo.range(Dates.shift(m, -n), m) }
        .state(emptyList())

    /** Everything left overall, whatever month is showing. Null until it is read. */
    val balance: StateFlow<Long?> = repo.balance.map<Long, Long?> { it }.state(null)
    val balanceSet: StateFlow<Balance> = repo.prefs.balance

    init {
        viewModelScope.launch { repo.ensureDefaults() }
    }

    fun setMonth(m: String) { month.value = m }
    fun setReportView(v: String) { reportView.value = v }
    fun setReportMonths(n: Int) { reportMonths.value = n }

    // ---- entries ----

    suspend fun getTx(id: Long): Tx? = repo.getTx(id)

    /** Saves an entry. [newBudget] is the category's first budget, when the user just set one for this entry. */
    fun saveTx(tx: Tx, newBudget: Long? = null) = viewModelScope.launch {
        firstBudget(tx.categoryId, newBudget)
        repo.saveTx(tx)
        sayWhatIsLeft(tx)
    }

    fun deleteTx(tx: Tx) = viewModelScope.launch {
        repo.deleteTx(tx.id)
        _notes.send(Note("Entry deleted") { viewModelScope.launch { repo.restoreTx(tx) } })
    }

    /** Money out in a category in one month, leaving out entry [exceptId]. */
    suspend fun spentIn(categoryId: String, month: String, exceptId: Long): Long = repo.spentIn(categoryId, month, exceptId)

    private suspend fun firstBudget(categoryId: String?, minor: Long?) {
        if (categoryId != null && minor != null) repo.setBudget(categoryId, minor)
    }

    /** After money out: "GH\u20B5154.50 left for Food". */
    private suspend fun sayWhatIsLeft(tx: Tx) {
        val c = tx.categoryId?.let { repo.getCategory(it) } ?: return
        if (tx.type != TxType.EXPENSE || c.budgetMinor <= 0) return
        val left = c.budgetMinor - repo.spentIn(c.id, tx.month)
        val amount = Money.format(abs(left), currency.value)
        val month = if (tx.month == Dates.thisMonth()) "" else " in " + Dates.monthTitle(tx.month)
        _notes.send(Note(if (left >= 0) "$amount left for ${c.name}$month" else "$amount over your ${c.name} budget$month"))
    }

    // ---- short messages at the bottom of the screen ----

    class Note(val text: String, val undo: (() -> Unit)? = null)

    private val _notes = Channel<Note>(Channel.BUFFERED)
    val notes = _notes.receiveAsFlow()

    // ---- review ----

    fun confirm(tx: Tx, categoryId: String?, type: String, newBudget: Long? = null) = viewModelScope.launch {
        firstBudget(categoryId, newBudget)
        repo.confirm(tx, categoryId, type)
        sayWhatIsLeft(tx.copy(categoryId = categoryId, type = type))
    }
    fun dismiss(tx: Tx) = viewModelScope.launch { repo.dismiss(tx) }
    fun confirmAll() = viewModelScope.launch { repo.confirmAllPending() }

    // ---- airtime subscriptions ----

    fun markCancelling(s: Subscription) = viewModelScope.launch { repo.setSubscriptionStatus(s, SubStatus.CANCELLING) }
    fun markCancelled(s: Subscription) = viewModelScope.launch { repo.setSubscriptionStatus(s, SubStatus.CANCELLED) }
    fun markActive(s: Subscription) = viewModelScope.launch { repo.setSubscriptionStatus(s, SubStatus.ACTIVE) }
    fun removeSubscription(s: Subscription) = viewModelScope.launch { repo.deleteSubscription(s.id) }

    // ---- categories and budgets ----

    fun saveCategory(c: Category) = viewModelScope.launch { repo.saveCategory(c) }
    fun addCategory(name: String, kind: String, color: Long) = viewModelScope.launch {
        val id = name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifEmpty { "cat" } +
            "-" + System.currentTimeMillis().toString(36)
        repo.saveCategory(Category(id = id, name = name.trim(), kind = kind, color = color, sort = repo.nextCategorySort()))
    }
    fun deleteCategory(id: String) = viewModelScope.launch { repo.deleteCategory(id) }
    fun setBudget(c: Category, minor: Long) = viewModelScope.launch { repo.setBudget(c.id, minor) }
    fun removeBudget(c: Category) = viewModelScope.launch {
        repo.setBudget(c.id, 0)
        _notes.send(Note("${c.name} budget removed") { setBudget(c, c.budgetMinor) })
    }

    // ---- settings ----

    fun setView(view: String, on: Boolean) = repo.prefs.setView(view, on)
    fun setCurrency(code: String) = repo.setCurrency(code)

    // ---- account balance ----

    fun setBalance(minor: Long) = repo.setBalance(minor)
    fun removeBalance() = viewModelScope.launch {
        val was = balanceSet.value
        repo.setBalance(null)
        _notes.send(Note("Balance removed") { repo.restoreBalance(was) })
    }

    // ---- sync across phones ----

    val syncAvailable: Boolean = repo.sync.available
    val syncAccount = repo.sync.account
    val syncProblem = repo.sync.problem

    /** Returns null when signed in or cancelled, or a message to show. */
    suspend fun signIn(activity: android.content.Context): String? =
        runCatching { repo.sync.signIn(activity); null }.getOrElse { it.message ?: "Sign-in didn't work." }

    fun signOut() = viewModelScope.launch { repo.sync.signOut() }
    fun setSmsAuto(on: Boolean) = repo.prefs.setSmsAuto(on)

    suspend fun importTexts(days: Int): SmsImporter.Result =
        SmsImporter.importInbox(getApplication<Application>(), repo, days)

    // ---- CSV ----

    suspend fun entriesCsv(): String = withContext(Dispatchers.IO) {
        val cats = categories.value.associateBy { it.id }
        Csv.entries(repo.allConfirmed(), cats, currency.value)
    }

    suspend fun writeText(uri: Uri, text: String) = withContext(Dispatchers.IO) {
        getApplication<Application>().contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
    }

    /** Imports a CSV exported from the web version (or this app). Returns how many entries were added. */
    suspend fun importCsv(uri: Uri): Int = withContext(Dispatchers.IO) {
        val app = getApplication<Application>()
        val text = app.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) } ?: return@withContext 0
        val rows = Csv.parse(text.removePrefix("﻿"))
        if (rows.isEmpty()) return@withContext 0
        val header = rows.first().map { it.trim().lowercase() }
        val iDate = header.indexOf("date")
        val iType = header.indexOf("type")
        val iCat = header.indexOf("category")
        val iAmount = header.indexOf("amount")
        val iNote = header.indexOf("note")
        if (iDate < 0 || iAmount < 0) return@withContext 0

        val known = categories.value.associateBy { it.name.lowercase() }.toMutableMap()
        var added = 0
        for (r in rows.drop(1)) {
            val date = r.getOrNull(iDate)?.trim()?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: continue
            val amount = r.getOrNull(iAmount)?.let { Money.parse(it) } ?: continue
            val type = if (r.getOrNull(iType)?.trim()?.lowercase() == TxType.INCOME) TxType.INCOME else TxType.EXPENSE
            val catName = r.getOrNull(iCat)?.trim().orEmpty()
            val cat = if (catName.isEmpty() || catName.equals("Uncategorised", true)) null else known[catName.lowercase()] ?: run {
                val c = Category(
                    id = "imp-" + catName.lowercase().replace(Regex("[^a-z0-9]+"), "-") + "-" + System.nanoTime().toString(36),
                    name = catName, kind = type, color = 0xFF5A6578, sort = repo.nextCategorySort(),
                )
                repo.saveCategory(c)
                known[catName.lowercase()] = c
                c
            }
            repo.saveTx(
                Tx(
                    type = type, amountMinor = amount, categoryId = cat?.id, date = date.toString(),
                    month = date.toString().take(7), note = r.getOrNull(iNote).orEmpty(), source = TxSource.IMPORT,
                ),
            )
            added++
        }
        added
    }
}
