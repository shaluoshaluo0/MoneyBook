package com.personal.moneybook.data

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [LedgerEntity::class, AccountEntity::class, CategoryEntity::class, TransactionEntity::class, ImportBatch::class, TransactionOrigin::class, AccountOrigin::class, CategoryOrigin::class, Preferences::class, RecurringBill::class], version = 6, exportSchema = true)
abstract class MoneyBookDatabase : RoomDatabase() {
    abstract fun exchangeDao(): ExchangeDao
    abstract fun ledgerDao(): LedgerDao
    abstract fun accountDao(): AccountDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao

    abstract fun recurringDao(): RecurringDao

    companion object {
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE recurring (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, accountId INTEGER NOT NULL, categoryId INTEGER NOT NULL, amount INTEGER NOT NULL, note TEXT NOT NULL, firstDay INTEGER NOT NULL, seconds INTEGER NOT NULL, frequency TEXT NOT NULL, nextIndex INTEGER NOT NULL, paused INTEGER NOT NULL)")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE preferences (id INTEGER NOT NULL PRIMARY KEY, pattern TEXT NOT NULL, frequency TEXT NOT NULL, retention INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE import_batches (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, createdAt INTEGER NOT NULL, fileName TEXT NOT NULL, template TEXT NOT NULL, ledgerId INTEGER NOT NULL, total INTEGER NOT NULL, imported INTEGER NOT NULL, income INTEGER NOT NULL, expense INTEGER NOT NULL, zeros INTEGER NOT NULL, duplicates INTEGER NOT NULL, errors INTEGER NOT NULL, accounts INTEGER NOT NULL, parents INTEGER NOT NULL, children INTEGER NOT NULL, closed INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE transactions_origin (id INTEGER NOT NULL PRIMARY KEY, batchId INTEGER NOT NULL, FOREIGN KEY(id) REFERENCES transactions(id) ON DELETE CASCADE, FOREIGN KEY(batchId) REFERENCES import_batches(id))")
                db.execSQL("CREATE INDEX index_transactions_origin_batchId ON transactions_origin(batchId)")
                db.execSQL("CREATE TABLE accounts_origin (id INTEGER NOT NULL PRIMARY KEY, batchId INTEGER NOT NULL, FOREIGN KEY(id) REFERENCES accounts(id) ON DELETE CASCADE, FOREIGN KEY(batchId) REFERENCES import_batches(id))")
                db.execSQL("CREATE INDEX index_accounts_origin_batchId ON accounts_origin(batchId)")
                db.execSQL("CREATE TABLE categories_origin (id INTEGER NOT NULL PRIMARY KEY, batchId INTEGER NOT NULL, FOREIGN KEY(id) REFERENCES categories(id) ON DELETE CASCADE, FOREIGN KEY(batchId) REFERENCES import_batches(id))")
                db.execSQL("CREATE INDEX index_categories_origin_batchId ON categories_origin(batchId)")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val supported = "kind IN ('income','expense') AND categoryId IS NOT NULL"
                // 旧库中无法映射为收支的行仅封存原始字段，不改写期初或虚构收支。
                db.query("SELECT * FROM transactions WHERE NOT ($supported)").use { rows ->
                    if (rows.moveToFirst()) {
                        db.execSQL("CREATE TABLE legacy_v3 (id INTEGER PRIMARY KEY, payload TEXT NOT NULL)")
                        do {
                            val payload = org.json.JSONObject()
                            for (i in 0 until rows.columnCount) {
                                payload.put(rows.getColumnName(i), rows.getString(i) ?: org.json.JSONObject.NULL)
                            }
                            db.execSQL("INSERT INTO legacy_v3 VALUES (?,?)",
                                arrayOf(rows.getLong(rows.getColumnIndexOrThrow("id")), payload.toString()))
                        } while (rows.moveToNext())
                    }
                }
                db.execSQL("""CREATE TABLE transactions_new (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, ledgerId INTEGER NOT NULL,
                    kind TEXT NOT NULL, amountMinor INTEGER NOT NULL, currencyCode TEXT NOT NULL,
                    accountId INTEGER NOT NULL, categoryId INTEGER NOT NULL, occurredAtEpochDay INTEGER NOT NULL,
                    note TEXT NOT NULL, secondOfDay INTEGER)""")
                db.execSQL("""INSERT INTO transactions_new SELECT id,ledgerId,kind,amountMinor,currencyCode,
                    accountId,categoryId,occurredAtEpochDay,note,secondOfDay FROM transactions WHERE $supported""")
                db.execSQL("DROP TABLE transactions")
                db.execSQL("ALTER TABLE transactions_new RENAME TO transactions")
                for (column in listOf("occurredAtEpochDay","ledgerId","accountId","categoryId")) {
                    db.execSQL("CREATE INDEX index_transactions_$column ON transactions($column)")
                }
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN secondOfDay INTEGER")
            }
        }

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS index_categories_isActive ON categories(isActive)")
            }
        }
    }
}
