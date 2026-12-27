package com.jk.expensetracker.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

object TxType {
    const val EXPENSE = "expense"
    const val INCOME = "income"
}

object TxStatus {
    /** Counted in totals, budgets and reports. */
    const val CONFIRMED = "confirmed"
    /** Read from a text and waiting for the user to check it. */
    const val PENDING = "pending"
    /** Read from a text and thrown away. Kept so the same text is never added again. */
    const val DISMISSED = "dismissed"
}

object TxSource {
    const val MANUAL = "manual"
    const val SMS = "sms"
    const val IMPORT = "import"
}

@Entity(tableName = "categories")
data class Category(
    @PrimaryKey val id: String,
    val name: String,
    /** [TxType.EXPENSE] or [TxType.INCOME]. */
    val kind: String,
    /** ARGB colour, e.g. 0xFFFF4F00. */
    val color: Long,
    /** Monthly budget in minor units (pesewas). 0 means no budget. Same every month. */
    val budgetMinor: Long = 0,
    val sort: Int = 0,
)

@Entity(
    tableName = "transactions",
    indices = [Index("month"), Index("status"), Index(value = ["smsKey"], unique = true), Index(value = ["uid"], unique = true)],
)
data class Tx(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    /** Amount in minor units (pesewas), always positive. */
    val amountMinor: Long,
    val categoryId: String?,
    /** yyyy-MM-dd */
    val date: String,
    /** yyyy-MM, kept separately so month queries are simple. */
    val month: String,
    val note: String = "",
    val status: String = TxStatus.CONFIRMED,
    val source: String = TxSource.MANUAL,
    val counterparty: String? = null,
    /** Transaction ID from the text, used to avoid duplicates. */
    val reference: String? = null,
    val smsSender: String? = null,
    /** Hash of sender + text. Unique, so the same text is never stored twice. */
    val smsKey: String? = null,
    val smsBody: String? = null,
    /** When it was added, or for one read from a text, when the text came. */
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    /** Stable id shared across phones. Used as the document id in Firestore. */
    val uid: String = UUID.randomUUID().toString(),
)

object DefaultCategories {
    private val palette = listOf(
        0xFFFF4F00, 0xFF2F6FED, 0xFF0A9B6C, 0xFFC2388F, 0xFFD99A00, 0xFF7A4FE0,
        0xFF00A3B8, 0xFFE0533D, 0xFF6B8A1F, 0xFF8A5A3C, 0xFF5A6578, 0xFFE07CB0,
    )
    val PALETTE: List<Long> get() = palette

    val list: List<Category> = listOf(
        Triple("food", "Food", TxType.EXPENSE),
        Triple("transport", "Transport", TxType.EXPENSE),
        Triple("data", "Data & airtime", TxType.EXPENSE),
        Triple("rent", "Rent & bills", TxType.EXPENSE),
        Triple("school", "School", TxType.EXPENSE),
        Triple("shopping", "Shopping", TxType.EXPENSE),
        Triple("health", "Health", TxType.EXPENSE),
        Triple("fun", "Fun & games", TxType.EXPENSE),
        Triple("other", "Other", TxType.EXPENSE),
        Triple("allowance", "Allowance", TxType.INCOME),
        Triple("work", "Work & gigs", TxType.INCOME),
        Triple("gifts", "Gifts", TxType.INCOME),
        Triple("otherin", "Other income", TxType.INCOME),
    ).mapIndexed { i, (id, name, kind) ->
        Category(id = id, name = name, kind = kind, color = palette[i % palette.size], sort = i)
    }
}

object SubStatus {
    /** Seen in texts and still taking airtime, as far as we know. */
    const val ACTIVE = "active"
    /** The user opened the cancel text or code and we're waiting for the network to confirm. */
    const val CANCELLING = "cancelling"
    const val CANCELLED = "cancelled"
}

/** An airtime (value-added service) subscription spotted in the network's texts. Stays on this phone. */
@Entity(tableName = "subscriptions", indices = [Index(value = ["nameKey"], unique = true)])
data class Subscription(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** Lower-case name with no spaces, so the same service from different texts is one row. */
    val nameKey: String,
    val sender: String,
    /** Price in minor units (pesewas), 0 if no text gave one. */
    val priceMinor: Long = 0,
    /** "daily", "weekly", "monthly" or null. */
    val period: String? = null,
    val status: String = SubStatus.ACTIVE,
    /** How the service's own texts say to cancel, if they do. */
    val cancelSmsTo: String? = null,
    val cancelSmsText: String? = null,
    val cancelUssd: String? = null,
    /** yyyy-MM-dd */
    val firstSeen: String,
    val lastCharged: String? = null,
    val chargeCount: Int = 0,
    val paidMinor: Long = 0,
    val updatedAt: Long = System.currentTimeMillis(),
)
