package com.jk.expensetracker.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Small settings store. One instance lives in [com.jk.expensetracker.ExpenseApp]. */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _currency = MutableStateFlow(sp.getString(KEY_CURRENCY, "GHS") ?: "GHS")
    val currency: StateFlow<String> = _currency.asStateFlow()

    private val _smsAuto = MutableStateFlow(sp.getBoolean(KEY_SMS_AUTO, false))
    /** Whether new transaction texts are picked up as they arrive. */
    val smsAuto: StateFlow<Boolean> = _smsAuto.asStateFlow()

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
        const val KEY_SMS_AUTO = "smsAuto"
    }
}
