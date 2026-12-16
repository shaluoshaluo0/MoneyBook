package com.personal.moneybook.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import java.io.File
import java.time.LocalDateTime
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class RecurringTest {
    @Test fun concurrentCatchUpAndRestore() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, MoneyBookDatabase::class.java).build()
        val file = File.createTempFile("rules",".zip",context.cacheDir)
        try {
            runBlocking {
                val repo = LedgerRepository(db)
                repo.initialize()
                repo.saveAccount(null,"现金","CNY",0)
                val exchange = Exchange(db)
                val original = exchange.snapshot()
                val store = RecurringStore(db)
                val start = LocalDateTime.of(2024,1,31,9,0)
                val rule = RecurringBill(accountId = original.accounts.single().id,
                    categoryId = original.categories.first { it.kind == "expense" }.id,
                    amount = 100, note = "测试", firstDay = start.toLocalDate().toEpochDay(),
                    seconds = 32400, frequency = "MONTHLY")
                store.change(null,rule)
                assertEquals(0,store.post(start.minusSeconds(1)))
                val end = start.plusMonths(2)
                assertEquals(3,List(2) { async(Dispatchers.IO) { store.post(end) } }.awaitAll().sum())
                val after = exchange.snapshot()
                assertEquals(3L,after.recurring.single().nextIndex)
                assertEquals(3,after.bills.size)
                Backup.write(file,Archive(System.currentTimeMillis(),"0.1.0-test.17",after))
                exchange.replace(after,null)
                assertTrue(exchange.snapshot().recurring.isEmpty())
                exchange.replace(exchange.snapshot(),Backup.read(file).data)
                assertEquals(after,exchange.snapshot())
                assertEquals(0,store.post(end))
                val current = after.recurring.single()
                store.change(current,current.copy(paused = true))
                assertEquals(0,store.post(end.plusMonths(1)))
                store.change(current.copy(paused = true),null)
                assertEquals(3,exchange.snapshot().bills.size)
            }
        } finally {
            db.close()
            file.delete()
        }
    }
}
