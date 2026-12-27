package com.jk.expensetracker.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY sort, name")
    fun observeAll(): Flow<List<Category>>

    @Query("SELECT * FROM categories ORDER BY sort, name")
    suspend fun all(): List<Category>

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun get(id: String): Category?

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun count(): Int

    @Query("SELECT COALESCE(MAX(sort), 0) FROM categories")
    suspend fun maxSort(): Int

    @Upsert
    suspend fun upsert(category: Category)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(list: List<Category>)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface TxDao {
    @Query("SELECT * FROM transactions WHERE status = 'confirmed' AND month = :month ORDER BY date DESC, id DESC")
    fun observeMonth(month: String): Flow<List<Tx>>

    @Query("SELECT * FROM transactions WHERE status = 'confirmed' AND month >= :from AND month <= :to ORDER BY date DESC, id DESC")
    fun observeRange(from: String, to: String): Flow<List<Tx>>

    @Query("SELECT * FROM transactions WHERE status = 'pending' ORDER BY date DESC, id DESC")
    fun observePending(): Flow<List<Tx>>

    @Query("SELECT COUNT(*) FROM transactions WHERE status = 'pending'")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT * FROM transactions WHERE status = 'confirmed' ORDER BY date DESC, id DESC")
    suspend fun allConfirmed(): List<Tx>

    @Query("SELECT * FROM transactions WHERE status = 'pending'")
    suspend fun allPending(): List<Tx>

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun get(id: Long): Tx?

    @Query("SELECT * FROM transactions WHERE uid = :uid LIMIT 1")
    suspend fun getByUid(uid: String): Tx?

    @Query("SELECT * FROM transactions WHERE smsKey = :key LIMIT 1")
    suspend fun getBySmsKey(key: String): Tx?

    @Query("SELECT * FROM transactions")
    suspend fun all(): List<Tx>

    @Query("SELECT * FROM transactions WHERE categoryId = :categoryId")
    suspend fun inCategory(categoryId: String): List<Tx>

    /** Money out in one category in one month, leaving out entry [exceptId]. */
    @Query(
        "SELECT COALESCE(SUM(amountMinor), 0) FROM transactions WHERE status = 'confirmed' AND type = 'expense' " +
            "AND categoryId = :categoryId AND month = :month AND id != :exceptId"
    )
    suspend fun spentIn(categoryId: String, month: String, exceptId: Long): Long

    /** Money in minus money out for entries after a moment: later days, or the same [day] but added after [at]. "" means all. Stops at [today]. */
    @Query(
        "SELECT COALESCE(SUM(CASE type WHEN 'income' THEN amountMinor ELSE -amountMinor END), 0) FROM transactions " +
            "WHERE status = 'confirmed' AND date <= :today AND (date > :day OR (date = :day AND createdAt > :at))"
    )
    fun observeNetAfter(day: String, at: Long, today: String): Flow<Long>

    @Query("DELETE FROM transactions WHERE uid = :uid")
    suspend fun deleteByUid(uid: String)

    @Insert
    suspend fun insert(tx: Tx): Long

    /** Returns -1 when a row with the same smsKey already exists. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(tx: Tx): Long

    @Update
    suspend fun update(tx: Tx)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("UPDATE transactions SET categoryId = NULL WHERE categoryId = :categoryId")
    suspend fun clearCategory(categoryId: String)

    @Query(
        "SELECT categoryId FROM transactions WHERE status = 'confirmed' AND counterparty = :counterparty " +
            "AND categoryId IS NOT NULL ORDER BY updatedAt DESC LIMIT 1"
    )
    suspend fun lastCategoryFor(counterparty: String): String?

    @Query("SELECT EXISTS(SELECT 1 FROM transactions WHERE reference = :reference AND amountMinor = :amountMinor)")
    suspend fun existsReference(reference: String, amountMinor: Long): Boolean
}

@Dao
interface SubscriptionDao {
    @Query("SELECT * FROM subscriptions ORDER BY CASE status WHEN 'cancelled' THEN 1 ELSE 0 END, updatedAt DESC")
    fun observeAll(): Flow<List<Subscription>>

    @Query("SELECT * FROM subscriptions WHERE nameKey = :nameKey LIMIT 1")
    suspend fun getByKey(nameKey: String): Subscription?

    @Query("SELECT * FROM subscriptions WHERE id = :id")
    suspend fun get(id: Long): Subscription?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(s: Subscription): Long

    @Update
    suspend fun update(s: Subscription)

    @Query("DELETE FROM subscriptions WHERE id = :id")
    suspend fun delete(id: Long)
}
