package com.jk.expensetracker.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * What the user said they had ([minor]) on [day] (yyyy-MM-dd) at the time [at]. [minor] is null when it isn't set.
 * [changed] is when this was last touched, so the newest change wins between phones.
 */
data class Balance(val minor: Long?, val day: String, val at: Long, val changed: Long = at)

/** Small settings store. One instance lives in [com.jk.expensetracker.ExpenseApp]. */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _currency = MutableStateFlow(sp.getString(KEY_CURRENCY, "GHS") ?: "GHS")
    val currency: StateFlow<String> = _currency.asStateFlow()

    private val _smsAuto = MutableStateFlow(sp.getBoolean(KEY_SMS_AUTO, false))
    /** Whether new transaction texts are picked up as they arrive. */
    val smsAuto: StateFlow<Boolean> = _smsAuto.asStateFlow()

    private val _balance = MutableStateFlow(
        Balance(
            if (sp.contains(KEY_BALANCE)) sp.getLong(KEY_BALANCE, 0) else null,
            sp.getString(KEY_BALANCE_DAY, "").orEmpty(), sp.getLong(KEY_BALANCE_AT, 0), sp.getLong(KEY_BALANCE_CHANGED, 0),
        ),
    )
    val balance: StateFlow<Balance> = _balance.asStateFlow()

    fun setBalance(b: Balance) {
        sp.edit().apply { if (b.minor != null) putLong(KEY_BALANCE, b.minor) else remove(KEY_BALANCE) }
            .putString(KEY_BALANCE_DAY, b.day).putLong(KEY_BALANCE_AT, b.at).putLong(KEY_BALANCE_CHANGED, b.changed).apply()
        _balance.value = b
    }

    private val _views = MutableStateFlow(sp.getStringSet(KEY_VIEWS, null).orEmpty().toSet())
    /** The other views that are switched on: "home-dial", "home-cards", "budgets-dial", "budgets-cards". */
    val views: StateFlow<Set<String>> = _views.asStateFlow()

    fun setView(view: String, on: Boolean) {
        val next = if (on) _views.value + view else _views.value - view
        sp.edit().putStringSet(KEY_VIEWS, next).apply()
        _views.value = next
    }

    fun setCurrency(code: String) {
        sp.edit().putString(KEY_CURRENCY, code).apply()
        _currency.value = code
    }

    /** Whether this phone's entries were already uploaded once for this account. */
    fun uploadedFor(accountId: String): Boolean = sp.getBoolean("uploaded_$accountId", false)
    fun setUploadedFor(accountId: String) { sp.edit().putBoolean("uploaded_$accountId", true).apply() }

    fun setSmsAuto(on: Boolean) {
        sp.edit().putBoolean(KEY_SMS_AUTO, on).apply()
        _smsAuto.value = on
    }

    private companion object {
        const val KEY_CURRENCY = "currency"
        const val KEY_VIEWS = "views"
        const val KEY_SMS_AUTO = "smsAuto"
        const val KEY_BALANCE = "balanceMinor"
        const val KEY_BALANCE_DAY = "balanceDay"
        const val KEY_BALANCE_AT = "balanceAt"
        const val KEY_BALANCE_CHANGED = "balanceChanged"
    }
}
