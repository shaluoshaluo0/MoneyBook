package com.personal.moneybook.data

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class UpgradePersistenceTest {
    @Test
    fun dataSurvivesReplacement() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val phase = InstrumentationRegistry.getArguments().getString("upgradePhase")
        // 仅在 CI 全新模拟器的升级测试中使用应用实际库名，绝不重置已有库。
        if (phase == null) {
            val name = "upgrade-test-${System.nanoTime()}.db"
            try {
                writeFixture(context, name)
            } finally {
                context.deleteDatabase(name)
            }
        } else {
            when (phase) {
                "before" -> writeFixture(context, "moneybook.db")
                "after" -> verifyFixture(context, "moneybook.db")
                else -> error("无效的升级测试参数")
            }
        }
    }

    private fun open(context: Context, name: String) =
        Room.databaseBuilder(context, MoneyBookDatabase::class.java, name)
            .addMigrations(MoneyBookDatabase.MIGRATION_1_2).build()

    private fun writeFixture(context: Context, name: String) {
        assertFalse("已有数据库，拒绝写入", context.getDatabasePath(name).exists())
        val db = open(context, name)
        try {
            runBlocking {
                val repo = LedgerRepository(db)
                val ledger = repo.initialize()
                repo.saveAccount(null, "测试现金", "CNY", 10_000)
                repo.saveAccount(null, "测试银行卡", "CNY", 0)
                val (cash, bank) = repo.observeAccounts(ledger).first()
                val categories = repo.observeCategories().first()
                val date = LocalDate.of(2026, 5, 1)
                for ((kind, amount) in listOf(TransactionKind.INCOME to 5_000L, TransactionKind.EXPENSE to 1_000L)) {
                    repo.saveTransaction(ledger, TransactionDraft(
                        kind = kind, amountMinor = amount, accountId = cash.id, date = date,
                        categoryId = categories.first { it.kind == kind }.id, note = "升级验证"
                    ))
                }
                repo.saveTransaction(ledger, TransactionDraft(
                    kind = TransactionKind.TRANSFER, amountMinor = 2_000, accountId = cash.id,
                    toAccountId = bank.id, date = date
                ))
            }
        } finally {
            db.close()
        }
        verifyFixture(context, name)
    }

    private fun verifyFixture(context: Context, name: String) {
        assertTrue("覆盖后找不到原数据库", context.getDatabasePath(name).isFile)
        val db = open(context, name)
        try {
            runBlocking {
                val repo = LedgerRepository(db)
                val ledger = checkNotNull(db.ledgerDao().firstActive()).id
                val balances = repo.observeBalances(ledger).first()
                assertEquals(listOf("测试现金", "测试银行卡"), balances.map { it.name })
                assertEquals(listOf(12_000L, 2_000L), balances.map { it.balanceMinor })
                val rows = repo.observeTransactions(ledger).first()
                assertEquals(3, rows.size)
                val transfer = rows.single { it.kind == TransactionKind.TRANSFER }
                assertEquals(balances.first().id, transfer.accountId)
                assertEquals(balances.last().id, transfer.toAccountId)
                assertEquals(2_000L, transfer.amountMinor)
                assertEquals(5_000L, rows.single { it.kind == TransactionKind.INCOME }.amountMinor)
                assertEquals(1_000L, rows.single { it.kind == TransactionKind.EXPENSE }.amountMinor)
                assertEquals(2, rows.count { it.note == "升级验证" && it.categoryName != null })
            }
        } finally {
            db.close()
        }
    }
}
