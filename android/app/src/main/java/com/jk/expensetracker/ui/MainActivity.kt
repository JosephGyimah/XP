package com.jk.expensetracker.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import com.jk.expensetracker.ui.theme.ExpenseTheme

class MainActivity : ComponentActivity() {

    /** Set when opened from a notification: OPEN_REVIEW, OPEN_SUBSCRIPTIONS or null. */
    private val openTarget = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) openTarget.value = intent?.getStringExtra(EXTRA_OPEN)
        setContent {
            ExpenseTheme {
                AppRoot(openTarget = openTarget.value, onOpened = { openTarget.value = null })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(EXTRA_OPEN)?.let { openTarget.value = it }
    }

    companion object {
        const val EXTRA_OPEN = "open"
        const val OPEN_REVIEW = "review"
        const val OPEN_SUBSCRIPTIONS = "subscriptions"
    }
}
