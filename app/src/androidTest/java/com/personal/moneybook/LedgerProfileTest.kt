package com.personal.moneybook

import android.os.Debug
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.personal.moneybook.data.*
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import org.junit.Test

// 仅同机对照工作流注入行计数器，测试独占临时库。
class LedgerProfileTest {
    @Test fun sample() = runBlocking {
        val args = InstrumentationRegistry.getArguments()
        val size = args.getString("profileSize")?.toInt() ?: return@runBlocking
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val out = File(context.filesDir, "ledger.csv")
        val counter = TransactionRow::class.java.getField("created").get(null) as AtomicInteger
        val reads = AtomicInteger()
        val db = Room.databaseBuilder(context, MoneyBookDatabase::class.java, "profile-$size.db")
            .setQueryCallback({ sql, _ ->
                if (sql.trimStart().startsWith("SELECT", true)) reads.incrementAndGet()
            }, { it.run() }).build()
        val repo = LedgerRepository(db)
        val day = LocalDate.of(2026, 6, 30)
        val ledger = repo.initialize()
        repo.saveAccount(null, "合成", "CNY", 0)
        val account = repo.observeAccounts(ledger).first().single().id
        val cats = repo.observeCategories().first()
        fun bill(i: Int) = TransactionEntity(i.toLong(), ledger, "expense", 100L+i, "CNY",
            account, 1, day.toEpochDay() - i%730, if (i%10==0) "目标" else "合成", i%86400)
        db.exchangeDao().bills((1..size).map(::bill))
        val peak = AtomicInteger()
        val monitor = launch(Dispatchers.IO) {
            while (isActive) {
                peak.set(maxOf(peak.get(), Debug.getPss().toInt()))
                delay(100)
            }
        }
        suspend fun measure(label: String, block: suspend () -> Unit) {
            reads.set(0)
            counter.set(0)
            val start = System.nanoTime()
            block()
            val us = (System.nanoTime()-start)/1000
            out.appendText("$size,$label,$us,${reads.get()},${counter.get()},${Debug.getPss()},${peak.get()}\n")
        }
        try {
            repeat(3) {
                val events = Channel<List<TransactionRow>>(Channel.UNLIMITED)
                lateinit var rows: List<TransactionRow>
                lateinit var job: Job
                suspend fun awaitRows(predicate: (List<TransactionRow>) -> Boolean) {
                    withTimeout(30000) {
                        do { rows = events.receive() } while (!predicate(rows))
                    }
                }
                measure("首次") {
                    job = launch { repo.observeTransactions(ledger).collect { events.send(it) } }
                    awaitRows { it.size == size }
                }
                val draft = TransactionDraft(null,"expense",123,account,1,day.plusDays(1))
                var key = 0L
                measure("新增") {
                    key = repo.saveTransaction(ledger,draft)
                    awaitRows { it.first().id == key }
                }
                measure("修改") {
                    repo.saveTransaction(ledger,draft.copy(id=key,date=day.minusYears(5)))
                    awaitRows { it.last().id == key }
                }
                measure("删除") {
                    repo.deleteTransaction(key)
                    awaitRows { it.size == size }
                }
                measure("月度") { check(totals(entriesFor(rows,YearMonth.from(day))).isNotEmpty()) }
                measure("年度") { check(Statistics(ScopeFilter.year(day),cats,rows).expense.signum()>0) }
                measure("全部") { check(rows.groupBy { it.occurredAtEpochDay }.mapValues { totals(it.value) }.isNotEmpty()) }
                measure("自定义") {
                    check(Statistics(ScopeFilter(PeriodMode.CUSTOM,day.minusDays(61),day),cats,rows).expense.signum()>0)
                }
                measure("搜索") { check(EntryQuery("目标").filter(rows,emptyMap()).size == size/10) }
                measure("批删") {
                    repo.deleteSelected(ledger,(1L..100L).toSet())
                    awaitRows { it.size == size-100 }
                }
                job.cancelAndJoin()
                db.exchangeDao().bills((1..100).map(::bill))
            }
            delay(1000)
            measure("静置") {}
        } finally {
            monitor.cancelAndJoin()
            db.close()
        }
    }
}
