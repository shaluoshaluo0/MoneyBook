package com.personal.moneybook.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class ExchangeTest {
    @Test fun sharedWithManual() = shared(true)
    @Test fun sharedWithoutManual() = shared(false)

    private fun shared(manual: Boolean) = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context,MoneyBookDatabase::class.java).build()
        val file = File.createTempFile("test",".zip",context.cacheDir)
        try {
            val repo = LedgerRepository(db)
            val id = repo.initialize()
            val ex = Exchange(db)
            val rows = BillCsv.read(("日期时间,类型,一级分类,二级分类,账户,币种,金额,备注\n"+
                "20261201,收入,新分类,新子类,测试账户,CNY,12.34,示例").reader()).toList()
            suspend fun plan(keep: Boolean) = ex.preview(id,"同名.csv",rows,BillCsv.standard.withIndex()
                .associate { it.value to it.index },null,null,keep,false)
            val first = plan(false)
            val a = ex.commit(first)
            assertTrue(runCatching { ex.commit(first) }.isFailure)
            assertTrue(plan(false).bills.isEmpty())
            val b = ex.commit(plan(true))
            assertNotEquals(a,b)
            val bill = ex.snapshot().bills.first()
            if (manual) repo.saveTransaction(id,TransactionDraft(kind=bill.kind,amountMinor=300,
                accountId=bill.accountId,categoryId=bill.categoryId,date=java.time.LocalDate.of(2026,12,2)))
            val saved = ex.snapshot()
            Backup.write(file,Archive(1,"0.1.0-test.12",saved))
            ex.replace(saved,null)
            ex.replace(ex.snapshot(),Backup.read(file).data)
            assertEquals(saved,ex.snapshot())
            ex.remove(ex.snapshot().removal(a))
            assertEquals(1,ex.snapshot().wallets.size)
            assertEquals(2,ex.snapshot().labels.size)
            ex.remove(ex.snapshot().removal(b))
            val final = ex.snapshot()
            assertEquals(if (manual) 1 else 0,final.accounts.size)
            assertEquals(if (manual) 2 else 0,final.labels.size)
            assertEquals(if (manual) 1 else 0,final.bills.size)
            ex.remove(final.removal(null))
            assertEquals(final,ex.snapshot())
            file.writeText("损坏")
            assertTrue(runCatching { Backup.read(file) }.isFailure)
        } finally {
            db.close()
            file.delete()
        }
    }
}
