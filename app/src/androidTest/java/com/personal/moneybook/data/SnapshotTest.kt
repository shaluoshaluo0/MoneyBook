package com.personal.moneybook.data

import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.platform.app.InstrumentationRegistry
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import org.junit.Assert.assertEquals
import org.junit.Test

class SnapshotTest {
    @Test fun otherConnectionAndLocalEdit() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "snapshot-${System.nanoTime()}.db"
        fun open() = Room.databaseBuilder(context, MoneyBookDatabase::class.java, name).build()
        val db = open()
        val other = open()
        val events = Channel<List<TransactionRow>>(Channel.UNLIMITED)
        val repo = LedgerRepository(db)
        val ledger = repo.initialize()
        repo.saveAccount(null, "合成", "CNY", 0)
        val observer = launch { repo.observeTransactions(ledger).collect { events.send(it) } }
        try {
            withTimeout(10000) { check(events.receive().isEmpty()) }
            val draft = TransactionDraft(null,"expense",100,1,1,LocalDate.now())
            // 另一个写连接不发本实例的失效通知，本地提交必须同时补回远端变动。
            LedgerRepository(other).saveTransaction(ledger,draft)
            repo.saveTransaction(ledger,draft.copy(amountMinor=200))
            withTimeout(10000) { assertEquals(listOf(2L,1L),events.receive().map { it.id }) }
        } finally {
            observer.cancelAndJoin()
            other.close()
            db.close()
            context.deleteDatabase(name)
        }
    }

    @Test fun editsAgreeWithFullRead() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, MoneyBookDatabase::class.java).build()
        val repo = LedgerRepository(db)
        val ledger = repo.initialize()
        repo.saveAccount(null, "甲", "CNY", 0)
        repo.saveAccount(null, "乙", "USD", 0)
        val cats = repo.observeCategories().first()
        val day = LocalDate.of(2026, 1, 1)
        val period = ScopeFilter(PeriodMode.CUSTOM,day.minusDays(1),day)
        val events = Channel<List<TransactionRow>>(Channel.UNLIMITED)
        val observer = launch { repo.observeTransactions(ledger).collect { events.send(it) } }
        suspend fun verify() {
            val expected = db.transactionDao().allRows(ledger).sortedWith(
                compareByDescending<TransactionRow> { it.occurredAtEpochDay }
                    .thenByDescending { it.secondOfDay }.thenByDescending { it.id })
            val actual = withTimeout(10000) { events.receive() }
            assertEquals(expected,actual)
            assertEquals(entriesFor(expected,YearMonth.from(day)),entriesFor(actual,YearMonth.from(day)))
            assertEquals(expected.groupBy { it.occurredAtEpochDay }.mapValues { totals(it.value) },
                actual.groupBy { it.occurredAtEpochDay }.mapValues { totals(it.value) })
            val search = EntryQuery("合成",period=period)
            assertEquals(search.filter(expected,emptyMap()),search.filter(actual,emptyMap()))
            for (code in listOf("CNY","USD")) {
                val f = period.copy(currency=code)
                assertEquals(Statistics(f,cats,expected).expense,Statistics(f,cats,actual).expense)
            }
        }
        try {
            verify()
            val draft = TransactionDraft(null,"expense",100,1,1,day,"合成")
            val key = repo.saveTransaction(ledger,draft)
            verify()
            db.withTransaction {
                repo.saveTransaction(ledger,draft.copy(secondOfDay=0))
                repo.saveTransaction(ledger,draft.copy(accountId=2,secondOfDay=0))
            }
            verify()
            repo.saveTransaction(ledger,draft.copy(id=key,date=day.minusDays(1),accountId=2))
            verify()
            runCatching { db.withTransaction { repo.deleteTransaction(key); error("模拟回滚") } }
            db.withTransaction {
                repeat(515) { repo.saveTransaction(ledger,draft.copy(id=key,amountMinor=1L+it)) }
                repo.saveTransaction(ledger,draft.copy(id=2,amountMinor=888))
            }
            verify()
            repo.saveAccount(2,"丙","USD",0)
            verify()
            repo.deleteSelected(ledger,setOf(2L,3L))
            verify()
            repo.deleteTransaction(key)
            verify()
            db.exchangeDao().bills(List(520) {
                TransactionEntity(ledgerId=ledger,kind="expense",amountMinor=1,accountId=1,
                    categoryId=1,occurredAtEpochDay=day.toEpochDay()+it)
            })
            verify()
        } finally {
            observer.cancelAndJoin()
            db.close()
        }
    }
}
