package com.personal.moneybook.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MigrationTest {
    @Test
    fun upgradePreservesHistoryAndBalancesAfterReopen() = verify(1)

    @Test fun iconsAndTimePersistAcrossReopen() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "icons-${System.nanoTime()}.db"
        try {
            repeat(2) { pass ->
                val db = Room.databaseBuilder(context, MoneyBookDatabase::class.java, name).build()
                try {
                    runBlocking {
                        val repo = LedgerRepository(db)
                        val ledger = repo.initialize()
                        if (pass == 0) {
                            repo.saveAccount(null, "现金", "CNY", 200)
                            repo.saveCategory(1, "餐饮", "expense", null, "soup", 0xFF2563EB)
                            repo.saveCategory(null, "早餐", "expense", 1, "egg", 0xFF6750A4)
                            val child = repo.observeCategories().first().single { it.parentId == 1L }
                            repo.saveTransaction(ledger, TransactionDraft(kind = "expense", amountMinor = 100,
                                accountId = 1, categoryId = child.id, date = java.time.LocalDate.ofEpochDay(100), secondOfDay = 12345))
                        }
                        val row = repo.observeTransactions(ledger).first().single()
                        assertEquals(12345, row.secondOfDay)
                        val parent = checkNotNull(db.categoryDao().getById(1))
                        val child = checkNotNull(db.categoryDao().getById(checkNotNull(row.categoryId)))
                        assertEquals("soup", parent.icon)
                        assertEquals(0xFF2563EB, parent.colorArgb)
                        assertEquals("egg", child.icon)
                        assertEquals(0xFF6750A4, child.colorArgb)
                        assertEquals(parent.id, child.parentId)
                    }
                } finally { db.close() }
            }
        } finally { context.deleteDatabase(name) }
    }

    @Test fun deletionAndMovedChildPersistAcrossReopen() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "delete-${System.nanoTime()}.db"
        try {
            repeat(3) { pass ->
                val db = Room.databaseBuilder(context, MoneyBookDatabase::class.java, name).build()
                try {
                    runBlocking {
                        val repo = LedgerRepository(db)
                        val ledger = repo.initialize()
                        when (pass) {
                            0 -> {
                                repo.saveAccount(null, "现金", "CNY", 0)
                                repo.deleteAccount(1)
                                repo.saveCategory(null, "三餐", "expense", 1)
                                repo.saveCategory(12, "三餐", "expense", 3)
                                repo.deleteCategory(1)
                            }
                            1 -> {
                                assertEquals(0, repo.observeAccounts(ledger).first().size)
                                assertEquals(null, db.categoryDao().getById(1))
                                assertEquals(3L, db.categoryDao().getById(12)?.parentId)
                                repo.deleteCategory(12)
                                repo.observeCategories().first().forEach { repo.deleteCategory(it.id) }
                            }
                            else -> assertTrue(repo.observeCategories().first().isEmpty())
                        }
                    }
                } finally { db.close() }
            }
        } finally { context.deleteDatabase(name) }
    }

    @Test fun currentUpgradeRetainsDateOnly() = verify(2)

    private fun verify(version: Int) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "migration-1-2-${System.nanoTime()}.db"
        try {
            // 按阶段一实体建库。v1 已有 isActive，但没有该列的索引。
            context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { db ->
                db.beginTransaction()
                try {
                    db.execSQL("""CREATE TABLE ledgers (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL, currencyCode TEXT NOT NULL, isArchived INTEGER NOT NULL)""")
                    db.execSQL("""CREATE TABLE accounts (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        ledgerId INTEGER NOT NULL, name TEXT NOT NULL, currencyCode TEXT NOT NULL,
                        openingBalanceMinor INTEGER NOT NULL, isArchived INTEGER NOT NULL)""")
                    db.execSQL("""CREATE TABLE categories (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL, kind TEXT NOT NULL, parentId INTEGER, icon TEXT NOT NULL,
                        colorArgb INTEGER NOT NULL, sortOrder INTEGER NOT NULL, isActive INTEGER NOT NULL)""")
                    db.execSQL("""CREATE TABLE transactions (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        ledgerId INTEGER NOT NULL, kind TEXT NOT NULL, amountMinor INTEGER NOT NULL,
                        currencyCode TEXT NOT NULL, accountId INTEGER NOT NULL, toAccountId INTEGER,
                        categoryId INTEGER, occurredAtEpochDay INTEGER NOT NULL, note TEXT NOT NULL)""")
                    for ((table, columns) in mapOf(
                        "accounts" to listOf("ledgerId"),
                        "categories" to listOf("parentId", "kind"),
                        "transactions" to listOf("occurredAtEpochDay", "ledgerId", "accountId", "categoryId")
                    )) {
                        columns.forEach { db.execSQL("CREATE INDEX index_${table}_$it ON $table($it)") }
                    }
                    db.execSQL("INSERT INTO ledgers VALUES(1,'旧账本','CNY',0)")
                    db.execSQL("INSERT INTO accounts VALUES(2,1,'现金','CNY',10000,0)")
                    db.execSQL("INSERT INTO categories VALUES(3,'旧分类','expense',NULL,'category',0,0,0)")
                    db.execSQL("INSERT INTO transactions VALUES(4,1,'expense',125,'CNY',2,NULL,3,20000,'测试')")
                    if (version == 2) db.execSQL("CREATE INDEX index_categories_isActive ON categories(isActive)")
                    db.version = version
                    db.setTransactionSuccessful()
                } finally {
                    db.endTransaction()
                }
            }
            repeat(2) {
                val db = Room.databaseBuilder(context, MoneyBookDatabase::class.java, name)
                    .addMigrations(MoneyBookDatabase.MIGRATION_1_2, MoneyBookDatabase.MIGRATION_2_3, MoneyBookDatabase.MIGRATION_3_4).build()
                try {
                    runBlocking {
                        val repository = LedgerRepository(db)
                        val ledgerId = repository.initialize()
                        assertEquals(1L, ledgerId)
                        assertEquals(false, repository.observeCategories().first().single().isActive)
                        val row = repository.observeTransactions(ledgerId).first().single()
                        assertEquals(4L, row.id)
                        assertEquals(20000L, row.occurredAtEpochDay)
                        assertEquals(null, row.secondOfDay)
                        assertEquals(4, db.openHelper.readableDatabase.version)
                        assertEquals("旧分类", row.categoryName)
                        assertEquals(3L, row.categoryId)
                        assertEquals("测试", row.note)
                        assertEquals(9875L, repository.observeBalances(ledgerId).first().single().balanceMinor)
                        db.openHelper.readableDatabase.query(
                            "SELECT 1 FROM sqlite_master WHERE type='index' AND name='index_categories_isActive'"
                        ).use { assertTrue(it.moveToFirst()) }
                    }
                } finally {
                    db.close()
                }
            }
        } finally {
            context.deleteDatabase(name)
        }
    }
}
