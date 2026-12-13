package com.personal.moneybook.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LedgerRepositoryTest {
    private lateinit var database: MoneyBookDatabase
    private lateinit var repository: LedgerRepository
    private var ledgerId: Long = 0

    @Before
    fun createDatabase() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, MoneyBookDatabase::class.java).build()
        repository = LedgerRepository(database)
        ledgerId = repository.initialize()
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun incomeExpenseTransferEditAndDeleteKeepBalancesConsistent() = runBlocking {
        repository.saveAccount(null, "现金", "CNY", 10_000)
        repository.saveAccount(null, "银行卡", "CNY", 0)
        val accounts = repository.observeBalances(ledgerId).first()
        val cash = accounts[0]
        val bank = accounts[1]
        val categories = repository.observeCategories().first()
        val expenseCategory = categories.first { it.kind == CategoryKind.EXPENSE }
        val incomeCategory = categories.first { it.kind == CategoryKind.INCOME }

        val incomeId = repository.saveTransaction(ledgerId, TransactionDraft(
            kind = TransactionKind.INCOME, amountMinor = 5_000, accountId = cash.id,
            categoryId = incomeCategory.id, date = LocalDate.of(2026, 5, 1)
        ))
        val expenseId = repository.saveTransaction(ledgerId, TransactionDraft(
            kind = TransactionKind.EXPENSE, amountMinor = 1_000, accountId = cash.id,
            categoryId = expenseCategory.id, date = LocalDate.of(2026, 5, 2)
        ))
        val transferId = repository.saveTransaction(ledgerId, TransactionDraft(
            kind = TransactionKind.TRANSFER, amountMinor = 2_000, accountId = cash.id,
            toAccountId = bank.id, date = LocalDate.of(2026, 5, 3)
        ))

        var balances = repository.observeBalances(ledgerId).first().associateBy { it.id }
        assertEquals(12_000L, balances.getValue(cash.id).balanceMinor)
        assertEquals(2_000L, balances.getValue(bank.id).balanceMinor)

        repository.saveTransaction(ledgerId, TransactionDraft(
            id = incomeId, kind = TransactionKind.INCOME, amountMinor = 4_000, accountId = cash.id,
            categoryId = incomeCategory.id, date = LocalDate.of(2026, 5, 1), note = "修改后"
        ))
        balances = repository.observeBalances(ledgerId).first().associateBy { it.id }
        assertEquals(11_000L, balances.getValue(cash.id).balanceMinor)

        val renamedCategory = categories.first { it.id == expenseCategory.id }
        repository.saveCategory(renamedCategory.id, "餐饮改名", renamedCategory.kind)
        assertEquals(renamedCategory.id, repository.observeTransactions(ledgerId).first().first { it.id == expenseId }.categoryId)

        repository.deleteTransaction(expenseId)
        repository.deleteTransaction(transferId)
        balances = repository.observeBalances(ledgerId).first().associateBy { it.id }
        assertEquals(14_000L, balances.getValue(cash.id).balanceMinor)
        assertEquals(0L, balances.getValue(bank.id).balanceMinor)
        assertEquals(1, repository.observeTransactions(ledgerId).first().size)
    }

    @Test
    fun inactiveCategoryKeepsHistoryAndCrossCurrencyTransferIsRejected() = runBlocking {
        repository.saveAccount(null, "现金", "CNY", 1_000)
        repository.saveAccount(null, "外币", "USD", 500)
        val accounts = repository.observeAccounts(ledgerId).first()
        val category = repository.observeCategories().first().first { it.kind == CategoryKind.EXPENSE }
        val expense = TransactionDraft(
            kind = TransactionKind.EXPENSE, amountMinor = 100, accountId = accounts.first().id,
            categoryId = category.id, date = LocalDate.of(2026, 5, 1)
        )
        val id = repository.saveTransaction(ledgerId, expense)
        repository.setCategoryActive(category.id, false)
        repository.saveTransaction(ledgerId, expense.copy(id = id, note = "修改备注"))
        for (invalid in listOf(expense, expense.copy(
            kind = TransactionKind.TRANSFER, categoryId = null, toAccountId = accounts.last().id
        ))) {
            val failure = runCatching { repository.saveTransaction(ledgerId, invalid) }.exceptionOrNull()
            org.junit.Assert.assertTrue(failure is IllegalArgumentException)
        }
        val row = repository.observeTransactions(ledgerId).first().single()
        assertEquals(category.id, row.categoryId)
        assertEquals("修改备注", row.note)
        assertEquals(listOf(900L, 500L), repository.observeBalances(ledgerId).first().map { it.balanceMinor })
    }

    @Test
    fun invalidTransferDoesNotWriteAndTransferDoesNotChangeCombinedBalance() = runBlocking {
        repository.saveAccount(null, "账户一", "CNY", 1_000)
        repository.saveAccount(null, "账户二", "CNY", 2_000)
        val accounts = repository.observeBalances(ledgerId).first()
        val before = accounts.sumOf { it.balanceMinor }
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking {
                repository.saveTransaction(ledgerId, TransactionDraft(
                    kind = TransactionKind.TRANSFER, amountMinor = 500, accountId = accounts[0].id,
                    toAccountId = accounts[0].id, date = LocalDate.now()
                ))
            }
        }
        assertEquals(0, repository.observeTransactions(ledgerId).first().size)
        repository.saveTransaction(ledgerId, TransactionDraft(
            kind = TransactionKind.TRANSFER, amountMinor = 500, accountId = accounts[0].id,
            toAccountId = accounts[1].id, date = LocalDate.now()
        ))
        val after = repository.observeBalances(ledgerId).first().sumOf { it.balanceMinor }
        assertEquals(before, after)
    }

    @Test
    fun categoryHierarchyPreservesIdsAndRejectsInvalidParents() = runBlocking {
        val original = repository.observeCategories().first().first { it.kind == CategoryKind.EXPENSE }
        val parentId = original.id
        repository.saveCategory(parentId, "餐饮", CategoryKind.EXPENSE)
        repository.saveCategory(null, "午餐", CategoryKind.EXPENSE, parentId)
        val childId = repository.observeCategories().first().first { it.name == "午餐" }.id
        val child = repository.observeCategories().first().first { it.id == childId }
        assertEquals(parentId, child.parentId)
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { repository.saveCategory(null, "工资子类", CategoryKind.INCOME, parentId) }
        }
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { repository.saveCategory(childId, "循环", CategoryKind.EXPENSE, childId) }
        }
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { repository.saveCategory(parentId, "更深", CategoryKind.EXPENSE, original.id) }
        }
        repository.setCategoryActive(parentId, false)
        assertEquals(false, repository.observeCategories().first().first { it.id == childId }.isActive)
        assertEquals(parentId, repository.observeCategories().first().first { it.id == parentId }.id)
    }

    @Test
    fun referencedCategoryCannotBeDeletedAndInactiveHistoryRemainsEditable() = runBlocking {
        repository.saveAccount(null, "现金", "CNY", 1000)
        val account = repository.observeBalances(ledgerId).first().single()
        val parent = repository.observeCategories().first().first { it.kind == CategoryKind.EXPENSE }
        repository.saveCategory(null, "午餐", CategoryKind.EXPENSE, parent.id)
        val id = repository.observeCategories().first().first { it.name == "午餐" }.id
        val transactionId = repository.saveTransaction(ledgerId, TransactionDraft(
            kind = TransactionKind.EXPENSE, amountMinor = 100, accountId = account.id,
            categoryId = id, date = LocalDate.of(2026, 12, 13)
        ))
        repository.setCategoryActive(id, false)
        assertThrows(IllegalArgumentException::class.java) { runBlocking { repository.deleteCategory(id) } }
        repository.saveTransaction(ledgerId, TransactionDraft(
            id = transactionId, kind = TransactionKind.EXPENSE, amountMinor = 100,
            accountId = account.id, categoryId = id, date = LocalDate.of(2026, 12, 13), note = "保留历史"
        ))
        assertEquals("午餐", repository.observeTransactions(ledgerId).first().single().categoryName)
    }

    @Test fun parentAndChildAreBothValidForNewAndEditedRows() = runBlocking {
        repository.saveAccount(null, "现金", "CNY", 1000)
        val account = repository.observeBalances(ledgerId).first().single()
        val parent = repository.observeCategories().first().first { it.kind == "expense" }
        val draft = TransactionDraft(kind = parent.kind, amountMinor = 100, accountId = account.id,
            categoryId = parent.id, date = LocalDate.of(2024, 2, 29), secondOfDay = 0)
        val id = repository.saveTransaction(ledgerId, draft)
        repository.saveCategory(null, "早饭", parent.kind, parent.id, "egg", 0xFF2563EB)
        val child = repository.observeCategories().first().single { it.parentId == parent.id }
        val direct = repository.saveTransaction(ledgerId, draft)
        assertEquals(parent.id, database.transactionDao().getById(direct)?.categoryId)
        repository.saveTransaction(ledgerId, draft.copy(id = direct, categoryId = child.id))
        assertEquals(child.id, database.transactionDao().getById(direct)?.categoryId)
        repository.saveTransaction(ledgerId, draft.copy(id = direct))
        assertEquals(parent.id, database.transactionDao().getById(direct)?.categoryId)
        assertEquals(2, repository.observeTransactions(ledgerId).first().size)
        repository.deleteTransaction(direct)
        repository.saveTransaction(ledgerId, draft.copy(id = id, note = "保留"))
        repository.saveTransaction(ledgerId, draft.copy(categoryId = child.id, secondOfDay = 86399))
        repository.saveCategory(child.id, "早餐", parent.kind, parent.id, "coffee", 0xFF6750A4)
        assertEquals("coffee", database.categoryDao().getById(child.id)?.icon)
        val rows = repository.observeTransactions(ledgerId).first()
        assertEquals(listOf(child.id, parent.id), rows.map { it.categoryId })
        assertEquals(listOf(86399, 0), rows.map { it.secondOfDay })
        assertEquals(0, entriesFor(rows, java.time.YearMonth.of(2024, 3)).size)
        assertEquals(800L, repository.observeBalances(ledgerId).first().single().balanceMinor)
        repository.setCategoryActive(child.id, false)
        repository.saveTransaction(ledgerId, draft)
        assertEquals(3, repository.observeTransactions(ledgerId).first().size)
    }
}
