package com.personal.moneybook.data

import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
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
    fun incomeExpenseEditAndDeleteKeepBalancesConsistent() = runBlocking {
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
        var balances = repository.observeBalances(ledgerId).first().associateBy { it.id }
        val stats = Statistics(ScopeFilter.month(LocalDate.of(2026,5,1)), categories, repository.observeTransactions(ledgerId).first())
        assertEquals("40.00", stats.balance.display("CNY"))
        assertEquals(14_000L, balances.getValue(cash.id).balanceMinor)
        assertEquals(0L, balances.getValue(bank.id).balanceMinor)

        repository.saveTransaction(ledgerId, TransactionDraft(
            id = incomeId, kind = TransactionKind.INCOME, amountMinor = 4_000, accountId = cash.id,
            categoryId = incomeCategory.id, date = LocalDate.of(2026, 5, 1), note = "修改后"
        ))
        balances = repository.observeBalances(ledgerId).first().associateBy { it.id }
        assertEquals(13_000L, balances.getValue(cash.id).balanceMinor)

        val renamedCategory = categories.first { it.id == expenseCategory.id }
        repository.saveCategory(renamedCategory.id, "餐饮改名", renamedCategory.kind)
        assertEquals(renamedCategory.id, repository.observeTransactions(ledgerId).first().first { it.id == expenseId }.categoryId)

        repository.deleteTransaction(expenseId)
        balances = repository.observeBalances(ledgerId).first().associateBy { it.id }
        assertEquals(14_000L, balances.getValue(cash.id).balanceMinor)
        assertEquals(0L, balances.getValue(bank.id).balanceMinor)
        assertEquals(1, repository.observeTransactions(ledgerId).first().size)
    }

    @Test
    fun referencedCategoryKeepsHistoryAndInvalidKindsAreRejected() = runBlocking {
        repository.saveAccount(null, "现金", "CNY", 1_000)
        repository.saveAccount(null, "外币", "USD", 500)
        val accounts = repository.observeAccounts(ledgerId).first()
        val category = repository.observeCategories().first().first { it.kind == CategoryKind.EXPENSE }
        val expense = TransactionDraft(
            kind = TransactionKind.EXPENSE, amountMinor = 100, accountId = accounts.first().id,
            categoryId = category.id, date = LocalDate.of(2026, 5, 1)
        )
        val id = repository.saveTransaction(ledgerId, expense)
        assertThrows(IllegalArgumentException::class.java) { runBlocking { repository.deleteCategory(category.id) } }
        repository.saveTransaction(ledgerId, expense.copy(id = id, note = "修改备注"))
        for (invalid in listOf(expense.copy(kind = "income"), expense.copy(
            kind = "unknown"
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
    fun editsRecalculateBothAccountsAndStatistics() = runBlocking {
        repository.saveAccount(null, "现金", "CNY", 1000)
        repository.saveAccount(null, "卡", "CNY", 2000)
        repository.saveAccount(null, "外币", "USD", 1)
        val date = LocalDate.now()
        suspend fun verify(a: Long, b: Long, net: Long, usd: Long = 1) {
            assertEquals(listOf(a,b,usd), repository.observeBalances(ledgerId).first().map { it.balanceMinor })
            val report = Statistics(ScopeFilter.month(date), repository.observeCategories().first(),
                repository.observeTransactions(ledgerId).first())
            assertEquals(net.toBigDecimal(),report.balance)
        }
        verify(1000,2000,0)
        val draft = TransactionDraft(kind="expense", amountMinor=101, accountId=1, categoryId=1, date=date)
        val id = repository.saveTransaction(ledgerId,draft)
        verify(899,2000,-101)
        repository.saveTransaction(ledgerId,draft.copy(id=id,accountId=2,amountMinor=203))
        verify(1000,1797,-203)
        val income = draft.copy(id=id,accountId=2,kind="income",categoryId=8)
        repository.saveTransaction(ledgerId,income)
        verify(1000,2101,101)
        repository.saveAccount(2,"卡","CNY",3000)
        verify(1000,3101,101)
        repository.saveTransaction(ledgerId,income.copy(amountMinor=9007199254740993L,accountId=3))
        verify(1000,3000,0,9007199254740994L)
        repository.deleteTransaction(id)
        verify(1000,3000,0)
        assertEquals(0, repository.observeTransactions(ledgerId).first().size)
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
        assertThrows(IllegalArgumentException::class.java) { runBlocking { repository.deleteCategory(parentId) } }
        assertEquals(child, database.categoryDao().getById(childId))
        assertEquals(parentId, repository.observeCategories().first().first { it.id == parentId }.id)
    }

    @Test
    fun referencedCategoryNeedsMigrationAndHistoryRemainsEditable() = runBlocking {
        repository.saveAccount(null, "现金", "CNY", 1000)
        val account = repository.observeBalances(ledgerId).first().single()
        val parent = repository.observeCategories().first().first { it.kind == CategoryKind.EXPENSE }
        repository.saveCategory(null, "午餐", CategoryKind.EXPENSE, parent.id)
        val id = repository.observeCategories().first().first { it.name == "午餐" }.id
        val transactionId = repository.saveTransaction(ledgerId, TransactionDraft(
            kind = TransactionKind.EXPENSE, amountMinor = 100, accountId = account.id,
            categoryId = id, date = LocalDate.of(2026, 12, 13)
        ))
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
        repository.saveTransaction(ledgerId, draft)
        assertEquals(3, repository.observeTransactions(ledgerId).first().size)
    }

    @Test fun overflowRollsBackAcrossWritesAndDeletes() = runBlocking {
        repository.saveAccount(null, "边界", "CNY", Long.MAX_VALUE)
        repository.saveAccount(null, "普通", "CNY", 0)
        val day = LocalDate.of(2024, 2, 29)
        val income = TransactionDraft(kind = "income", amountMinor = 1, accountId = 1, categoryId = 8, date = day)
        rejected { repository.saveTransaction(ledgerId, income) }
        val expense = repository.saveTransaction(ledgerId, income.copy(kind = "expense", categoryId = 1))
        val receipt = repository.saveTransaction(ledgerId, income)
        rejected { repository.saveTransaction(ledgerId, income.copy(id = receipt, amountMinor = 2)) }
        rejected { repository.saveTransaction(ledgerId, income.copy(id = expense, kind = "expense", categoryId = 1, accountId = 2)) }
        rejected { repository.deleteTransaction(expense) }
        rejected { repository.deleteSelected(ledgerId, setOf(expense)) }
        assertEquals(2, repository.observeTransactions(ledgerId).first().size)
        repository.deleteSelected(ledgerId, setOf(expense, receipt))
        assertEquals(Long.MAX_VALUE, repository.observeBalances(ledgerId).first().first().balanceMinor)
        repository.saveTransaction(ledgerId, income.copy(accountId = 2))
        rejected { repository.saveAccount(2, "普通", "CNY", Long.MAX_VALUE) }
        assertEquals(1L, repository.observeBalances(ledgerId).first().last().balanceMinor)
    }

    @Test fun inactiveHistoryAndLeapDayReconcile() = runBlocking {
        repository.saveAccount(null, "现金", "CNY", 500)
        repository.saveAccount(null, "外币", "USD", 0)
        repository.saveCategory(null, "早餐", "expense", 1)
        val day = LocalDate.of(2024,2,29)
        val bill = TransactionDraft(kind = "expense", amountMinor = 101, accountId = 1, categoryId = 12, date = day)
        val child = repository.saveTransaction(ledgerId, bill)
        val direct = repository.saveTransaction(ledgerId, bill.copy(categoryId = 1, date = day.minusDays(1)))
        repository.saveTransaction(ledgerId, bill.copy(accountId = 2))
        repository.saveTransaction(ledgerId, bill.copy(date = LocalDate.of(2023,12,31)))
        val dao = database.categoryDao()
        database.withTransaction { dao.update(checkNotNull(dao.getById(1)).copy(isActive = false)) }
        rejected { repository.saveCategory(null, "新分类", "expense", 1) }
        repository.saveCategory(12, "早点", "expense", 1)
        val categories = repository.observeCategories().first()
        val rows = repository.observeTransactions(ledgerId).first()
        assertEquals("早点", rows.single { it.id == child }.categoryName)
        val month = Statistics(ScopeFilter.month(day), categories, rows)
        val detail = totals(entriesFor(rows, java.time.YearMonth.from(day))).associateBy { it.currency }
        assertEquals("202", detail.getValue("CNY").expense.toString())
        assertEquals("101", detail.getValue("USD").expense.toString())
        assertEquals(month.expense, month.ranks("expense").sumOf { it.amount })
        assertEquals("202", month.expense.toPlainString())
        assertEquals("101", month.ranks("expense",1).single { it.category.id == 1L }.amount.toPlainString())
        assertEquals("303", Statistics(ScopeFilter(PeriodMode.CUSTOM, LocalDate.of(2023,12,31), day), categories, rows).expense.toPlainString())
        repository.deleteSelected(ledgerId, setOf(child,direct))
        assertEquals(399L, repository.observeBalances(ledgerId).first().first().balanceMinor)
        assertEquals("0", Statistics(ScopeFilter.year(day),categories,repository.observeTransactions(ledgerId).first()).expense.toPlainString())
    }

    private suspend fun rejected(action: suspend () -> Unit) {
        val error = runCatching { action() }.exceptionOrNull()
        org.junit.Assert.assertTrue(error is IllegalArgumentException || error is IllegalStateException)
    }

    @Test fun rollbackAndMigrateOnlyToSameKind() = runBlocking {
        repository.saveAccount(null, "现金", "CNY", 1000)
        val from = 1L
        val target = 2L
        val draft = TransactionDraft(kind = "expense", amountMinor = 200, accountId = 1, categoryId = from,
            date = LocalDate.now(), secondOfDay = 100, note = "测试")
        val ids = List(2) { repository.saveTransaction(ledgerId, draft) }
        val before = ids.map { checkNotNull(database.transactionDao().getById(it)) }
        val balances = repository.observeBalances(ledgerId).first()
        for (invalid in listOf(null, from, 8L, 999L)) rejected { repository.deleteCategory(from, invalid, 2) }
        rejected { repository.deleteCategory(from, target, 1) }
        val sql = database.openHelper.writableDatabase
        sql.execSQL("""CREATE TRIGGER stop_delete BEFORE DELETE ON categories
            WHEN OLD.id=1 AND (SELECT count(*) FROM transactions WHERE categoryId=2)=2
            BEGIN SELECT RAISE(ABORT, '模拟迁移后的删除失败'); END""")
        val failure = runCatching { repository.deleteCategory(from, target, 2) }.exceptionOrNull()
        org.junit.Assert.assertTrue(failure?.message.orEmpty().contains("模拟迁移后的删除失败"))
        assertEquals(before, ids.map { database.transactionDao().getById(it) })
        assertEquals(from, database.categoryDao().getById(from)?.id)
        sql.execSQL("DROP TRIGGER stop_delete")
        repository.deleteCategory(from, target, 2)
        assertEquals(null, database.categoryDao().getById(from))
        assertEquals(before.map { it.copy(categoryId = target) }, ids.map { database.transactionDao().getById(it) })
        assertEquals(balances, repository.observeBalances(ledgerId).first())
    }

    @Test fun moveRetainsBillsAndRejectsBadDestinations() = runBlocking {
        repository.saveAccount(null, "现金", "CNY", 0)
        for ((from, to, other) in listOf(Triple(1L, 3L, 8L), Triple(8L, 9L, 1L))) {
            val kind = checkNotNull(database.categoryDao().getById(from)).kind
            repository.saveCategory(null, "测试", kind, from, "egg", 0xFF6750A4)
            repository.saveCategory(null, "测试", kind, to)
            val all = repository.observeCategories().first()
            val child = all.single { it.parentId == from }
            val duplicate = all.single { it.parentId == to }
            val id = repository.saveTransaction(ledgerId, TransactionDraft(kind = kind, amountMinor = 300,
                accountId = 1, categoryId = child.id, date = LocalDate.now(), secondOfDay = 120))
            val before = database.transactionDao().getById(id)
            val balances = repository.observeBalances(ledgerId).first()
            for (invalid in listOf(other, duplicate.id, to, child.id, 999L)) {
                rejected { repository.saveCategory(child.id, "测试", kind, invalid, confirmedRows = 1) }
            }
            repository.deleteCategory(duplicate.id)
            rejected { repository.saveCategory(child.id, "测试", kind, to) }
            repository.saveCategory(child.id, "测试", kind, to, confirmedRows = 1)
            assertEquals(child.copy(parentId = to), database.categoryDao().getById(child.id))
            assertEquals(before, database.transactionDao().getById(id))
            assertEquals(balances, repository.observeBalances(ledgerId).first())
            repository.deleteCategory(child.id, to, 1)
            assertEquals(before?.copy(categoryId = to), database.transactionDao().getById(id))
        }
    }

    @Test fun accountDeletionGuardsBothKindsEvenAtZero() = runBlocking {
        repository.saveAccount(null, "现金", "CNY", 100)
        repository.saveAccount(null, "银行卡", "CNY", -100)
        repository.saveAccount(null, "外币", "USD", 0)
        rejected { repository.deleteAccount(1) }
        rejected { repository.deleteAccount(2) }
        repository.saveAccount(3, "美元", "USD", 0)
        assertEquals("美元", database.accountDao().getById(3)?.name)
        repository.deleteAccount(3)
        val id = repository.saveTransaction(ledgerId, TransactionDraft(kind = "expense", amountMinor = 100,
            accountId = 1, categoryId = 1, date = LocalDate.now()))
        val other = repository.saveTransaction(ledgerId, TransactionDraft(kind = "income", amountMinor = 100,
            accountId = 2, categoryId = 8, date = LocalDate.now()))
        val before = repository.observeTransactions(ledgerId).first()
        for (account in listOf(1L, 2L)) {
            rejected { repository.deleteAccount(account) }
            rejected { repository.saveAccount(account, "外币", "USD", 0) }
        }
        assertEquals(before, repository.observeTransactions(ledgerId).first())
        assertEquals(listOf(0L, 0L), repository.observeBalances(ledgerId).first().map { it.balanceMinor })
        repository.deleteTransaction(id)
        repository.deleteTransaction(other)
        repository.saveTransaction(ledgerId, TransactionDraft(kind = "expense", amountMinor = 100,
            accountId = 1, categoryId = 1, date = LocalDate.now()))
        repository.saveTransaction(ledgerId, TransactionDraft(kind = "income", amountMinor = 100,
            accountId = 2, categoryId = 8, date = LocalDate.now()))
        for (account in listOf(1L, 2L)) rejected { repository.deleteAccount(account) }
        assertEquals(listOf(0L, 0L), repository.observeBalances(ledgerId).first().map { it.balanceMinor })
    }
}
