package com.jk.expensetracker.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [Category::class, Tx::class, Subscription::class], version = 3, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun categories(): CategoryDao
    abstract fun txs(): TxDao
    abstract fun subscriptions(): SubscriptionDao

    companion object {
        /** v2 adds a stable uid to every entry so it can be synced across phones. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN uid TEXT NOT NULL DEFAULT ''")
                db.execSQL("UPDATE transactions SET uid = lower(hex(randomblob(16))) WHERE uid = ''")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_transactions_uid ON transactions(uid)")
            }
        }

        /** v3 adds the airtime subscriptions list. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `subscriptions` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `nameKey` TEXT NOT NULL, " +
                        "`sender` TEXT NOT NULL, `priceMinor` INTEGER NOT NULL, `period` TEXT, `status` TEXT NOT NULL, " +
                        "`cancelSmsTo` TEXT, `cancelSmsText` TEXT, `cancelUssd` TEXT, `firstSeen` TEXT NOT NULL, " +
                        "`lastCharged` TEXT, `chargeCount` INTEGER NOT NULL, `paidMinor` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)"
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_subscriptions_nameKey` ON `subscriptions` (`nameKey`)")
            }
        }

        @Volatile
        private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "expenses.db")
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { instance = it }
            }
    }
}
