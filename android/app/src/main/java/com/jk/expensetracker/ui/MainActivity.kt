package com.jk.expensetracker.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import com.jk.expensetracker.ui.theme.ExpenseTheme

class MainActivity : ComponentActivity() {

    /** Set when opened from a "new transaction" notification. */
    private val openReview = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) openReview.value = intent?.getStringExtra(EXTRA_OPEN) == OPEN_REVIEW
        setContent {
            ExpenseTheme {
                AppRoot(openReview = openReview.value, onReviewOpened = { openReview.value = false })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getStringExtra(EXTRA_OPEN) == OPEN_REVIEW) openReview.value = true
    }

    companion object {
        const val EXTRA_OPEN = "open"
        const val OPEN_REVIEW = "review"
    }
}
