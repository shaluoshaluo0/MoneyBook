package com.personal.moneybook.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class ExchangeTest {
    @Test fun simpleExportFailureAndReimport() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),MoneyBookDatabase::class.java).build()
        try {
            val repo = LedgerRepository(db)
            val ledger = repo.initialize()
            repo.saveAccount(null,"合成卡","CNY",1200)
            val note = "=中文,含\"引号\"\n第二行"
            repo.saveTransaction(ledger,TransactionDraft(null,"expense",123,1,1,java.time.LocalDate.of(2026,12,1),note,3723))
            val ex = Exchange(db)
            val before = ex.snapshot()
            val bills = repo.observeTransactions(ledger).first()
            val broken = object : java.io.Writer() {
                override fun write(cbuf: CharArray, off: Int, len: Int) { throw java.io.IOException("模拟写入失败") }
                override fun flush() {}
                override fun close() {}
            }
            assertTrue(runCatching { CsvExport.write(broken,bills,before.categories,CsvExport.formats.first(),true) }.exceptionOrNull() is java.io.IOException)
            assertEquals(before,ex.snapshot())
            val out = java.io.StringWriter()
            CsvExport.write(out,bills,before.categories,CsvExport.formats.first(),true)
            val rows = BillCsv.read(out.toString().reader()).toList()
            val plan = ex.preview(ledger,"简易.csv",rows,BillCsv.simple.withIndex().associate { it.value to it.index },null,false,true,true)
            ex.commit(plan)
            val after = ex.snapshot()
            val imported = after.bills.single { it.id != before.bills.single().id }
            assertEquals("钱包",after.accounts.single { it.id == imported.accountId }.name)
            assertEquals(before.bills.single().copy(id=imported.id,accountId=imported.accountId),imported)
        } finally { db.close() }
    }

    @Test fun safetyCopyGatesClearAndRepeatedRestore() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(app, MoneyBookDatabase::class.java).build()
        val file = File.createTempFile("safety", ".zip", app.cacheDir)
        try {
            val ledger = LedgerRepository(db).initialize()
            val ex = Exchange(db)
            val rows = BillCsv.read("日期时间,类型,一级分类,二级分类,账户,币种,金额,备注\n20261201,支出,合成餐饮,合成午餐,合成卡,CNY,-12.34,模拟".reader()).toList()
            ex.commit(ex.preview(ledger, "合成.csv", rows, BillCsv.standard.withIndex()
                .associate { it.value to it.index }, null, false, false, false))
            val before = ex.snapshot()
            assertEquals(1234L, before.bills.single().amountMinor)
            assertEquals(before.bills.single().id, before.sources.single().id)
            val service = com.personal.moneybook.LocalBackup(app, ex)
            val invalid = android.net.Uri.fromFile(File(file, "not-a-directory.zip"))
            for (replacement in listOf(null, Archive(1, "1.0.0", before.copy(prefs = Preferences(retention = 8))))) {
                val failure = runCatching { service.replace(replacement, invalid) }.exceptionOrNull()
                assertTrue(failure is java.io.IOException)
                assertEquals(before, ex.snapshot())
            }
            val uri = android.net.Uri.fromFile(file)
            service.manual(uri)
            assertEquals(before, service.load(uri).data)
            file.writeText("损坏")
            service.replace(null, uri)
            assertTrue(ex.snapshot().bills.isEmpty())
            assertEquals(before, service.load(uri).data)
            for (version in listOf("0.1.0-test.32", "1.0.0", "1.0.0")) {
                Backup.write(file, Archive(123, version, before))
                service.replace(service.load(uri), null)
                assertEquals(before, ex.snapshot())
            }
        } finally {
            db.close()
            file.delete()
        }
    }

    @Test fun failedDirectoryResetRollsBackRestoreAndClear() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Context>()
        val prefs = app.getSharedPreferences("reset_failure_test", Context.MODE_PRIVATE)
        val failing = object : android.content.SharedPreferences by prefs {
            override fun edit(): android.content.SharedPreferences.Editor {
                val editor = prefs.edit()
                return object : android.content.SharedPreferences.Editor by editor {
                    override fun clear(): android.content.SharedPreferences.Editor = this
                    override fun commit() = false
                }
            }
        }
        val context = object : android.content.ContextWrapper(app) {
            override fun getSharedPreferences(name: String, mode: Int) =
                if (name == "local_backup") failing else super.getSharedPreferences(name, mode)
        }
        val db = Room.inMemoryDatabaseBuilder(app, MoneyBookDatabase::class.java).build()
        try {
            LedgerRepository(db).initialize()
            val exchange = Exchange(db)
            val archive = Archive(1, "模拟", exchange.snapshot())
            exchange.configure { it.copy(retention = 9) }
            val before = exchange.snapshot()
            val service = com.personal.moneybook.LocalBackup(context, exchange)
            for (input in listOf(archive, null)) {
                val failure = runCatching { service.replace(input, null) }.exceptionOrNull()
                assertEquals("自动备份设置未能清除", failure?.message)
                assertEquals(before, exchange.snapshot())
            }
        } finally { db.close() }
    }

    @Test fun correctedSignsBeforeDuplicatesAndTotals() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),MoneyBookDatabase::class.java).build()
        try {
            val repo = LedgerRepository(db)
            val ledger = repo.initialize()
            val ex = Exchange(db)
            val fields = BillCsv.standard.reversed()
            val mapping = fields.withIndex().associate { it.value to it.index }
            val rows = BillCsv.read(("说明,数值,单位,卡,子,类,方向,时间\n"+
                ",-10,CNY,合成卡,,工资,收入,20261201\n"+
                ",10,CNY,合成卡,,工资,收入,20261201\n"+
                ",3,CNY,合成卡,,午餐,支出,20261201\n"+
                ",0,CNY,合成卡,,午餐,支出,20261201\n"+
                ",1,CNY,合成卡,,午餐,,20261201").reader()).toList()
            suspend fun plan() = ex.preview(ledger,"合成.csv",rows,mapping,null,false,false,false)
            val preview = plan()
            assertEquals(1,preview.duplicateCount)
            assertEquals(1,preview.batch.errors)
            assertEquals(1,preview.batch.zeros)
            assertEquals(2,preview.corrections)
            assertTrue(preview.summary().contains("自动修正金额正负号 2 笔"))
            assertEquals("CNY 收入 10.00 支出 3.00 净额 7.00",preview.totals)
            ex.commit(preview)
            assertFalse(plan().summary().contains("自动修正"))
            assertEquals(700L,repo.observeBalances(ledger).first().single { it.name=="合成卡" }.balanceMinor)
            val bills = repo.observeTransactions(ledger).first()
            val cats = ex.snapshot().categories
            val stats = Statistics(ScopeFilter.month(java.time.LocalDate.of(2026,12,1)),cats,bills)
            assertEquals("10.00",stats.income.display("CNY"))
            assertEquals("3.00",stats.expense.display("CNY"))
            val writer = java.io.StringWriter()
            CsvExport.write(writer,bills,cats,CsvExport.formats.first())
            assertEquals(setOf("10.00","-3.00"),BillCsv.read(writer.toString().reader()).drop(1).map { it.fields[6] }.toSet())
        } finally { db.close() }
    }

    @Test fun expiredGrantRetriesWithoutAdvancingSuccess() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Context>()
        val isolated = object : android.content.ContextWrapper(app) {
            override fun getSharedPreferences(name: String, mode: Int) =
                app.getSharedPreferences("simulated_grant_failure",mode)
        }
        val db = Room.inMemoryDatabaseBuilder(app,MoneyBookDatabase::class.java).build()
        val exchange = Exchange(db)
        val service = com.personal.moneybook.LocalBackup(isolated,exchange)
        try {
            LedgerRepository(db).initialize()
            exchange.configure { it.copy(frequency="每天") }
            val tree = "content://invalid/tree/expired"
            service.local.edit().clear().putString("tree",tree).putLong("last",1L).apply()
            val before = exchange.snapshot()
            repeat(2) {
                val error = runCatching { service.auto(false) }.exceptionOrNull()
                assertTrue(error is com.personal.moneybook.DirectoryFailure)
                assertEquals(error?.message,service.local.getString("error",null))
                assertEquals(1L,service.local.getLong("last",0))
                assertEquals(tree,service.local.getString("tree",null))
            }
            assertEquals(before,exchange.snapshot())
        } finally { service.local.edit().clear().apply(); db.close() }
    }

    @Test fun optionalBackupAndFailedWrite() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context,MoneyBookDatabase::class.java).build()
        val file = File.createTempFile("safety",".zip",context.cacheDir)
        try {
            LedgerRepository(db).initialize()
            val ex = Exchange(db)
            val service = com.personal.moneybook.LocalBackup(context,ex)
            val initial = ex.snapshot()
            ex.configure { it.copy(retention=9) }
            val changed = ex.snapshot()
            val archive = Archive(1,"0.1.0-test.12",initial)
            val invalid = android.net.Uri.fromFile(context.cacheDir)
            assertTrue(runCatching { service.replace(archive,invalid) }.isFailure)
            assertTrue(runCatching { service.replace(null,invalid) }.isFailure)
            assertEquals(changed,ex.snapshot())
            assertTrue(runCatching { service.saveSettings("content://invalid/tree/missing","每天",3) }.isFailure)
            assertEquals(changed,ex.snapshot())
            service.replace(archive,null)
            assertEquals(initial,ex.snapshot())
            ex.configure { it.copy(retention=9) }
            service.replace(null,android.net.Uri.fromFile(file))
            assertEquals(changed,Backup.read(file).data)
            assertEquals(Preferences(),ex.snapshot().prefs)
            service.replace(Backup.read(file),null)
            assertEquals(changed,ex.snapshot())
            assertTrue(file.exists())
        } finally { db.close(); file.delete() }
    }

    @Test fun bothTemplatesWithSingleDigitHours() = runBlocking {
        for (header in listOf(BillCsv.simple,BillCsv.standard)) {
            val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),MoneyBookDatabase::class.java).build()
            try {
                val ledger = LedgerRepository(db).initialize()
                val exchange = Exchange(db)
                val rows = listOf(BillCsv.Record(1,header)) + (1..923).map {
                    val date = if (it <= 130) "2025/10/12 7:58" else "2025/10/15 17:54"
                    BillCsv.Record(it+1,if (header == BillCsv.simple) listOf(date,"餐饮","-1","合成")
                        else listOf(date,"支出","餐饮","","钱包","CNY","-1","合成"))
                }
                val plan = exchange.preview(ledger,"合成.csv",rows,header.withIndex().associate { it.value to it.index },null,false,true,false)
                assertEquals(0,plan.batch.errors)
                exchange.commit(plan)
                assertEquals(923,exchange.snapshot().bills.size)
            } finally { db.close() }
        }
    }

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
            val original = ex.snapshot()
            val target = original.removal(a)
            repo.saveAccount(bill.accountId,"修改后的账户","CNY",0)
            assertTrue(runCatching { ex.remove(target) }.isFailure)
            assertEquals(2,ex.snapshot().sources.size)
            repo.saveTransaction(id,TransactionDraft(id=bill.id,kind=bill.kind,amountMinor=500,accountId=bill.accountId,
                categoryId=bill.categoryId,date=java.time.LocalDate.of(2026,12,3),note="已编辑"))
            val saved = ex.snapshot()
            assertEquals(original.sources,saved.sources)
            assertEquals(original.wallets,saved.wallets)
            assertTrue(runCatching { ex.replace(saved,saved.copy(bills=saved.bills.reversed())) }.isFailure)
            assertEquals(saved,ex.snapshot())
            Backup.write(file,Archive(1,"0.1.0-test.12",saved))
            val other = Room.inMemoryDatabaseBuilder(context,MoneyBookDatabase::class.java).build()
            try {
                LedgerRepository(other).initialize()
                val target = Exchange(other)
                target.replace(target.snapshot(),Backup.read(file).data)
                assertEquals(saved,target.snapshot())
                target.remove(target.snapshot().removal(null))
                assertEquals(if (manual) 1 else 0,target.snapshot().bills.size)
            } finally { other.close() }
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

    @Test fun removalBalanceRollback() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),MoneyBookDatabase::class.java).build()
        try {
            val repo = LedgerRepository(db)
            val ledger = repo.initialize()
            repo.saveAccount(null,"钱包","CNY",Long.MAX_VALUE)
            val ex = Exchange(db)
            val rows = BillCsv.read("日期时间,一级分类,金额,备注\n20261201,支出分类,-1.00,合成".reader()).toList()
            val batch = ex.commit(ex.preview(ledger,"合成.csv",rows,BillCsv.simple.withIndex().associate { it.value to it.index },null,null,true,false))
            val cat = repo.observeCategories().first().first { it.kind=="income" }
            repo.saveTransaction(ledger,TransactionDraft(null,"income",100,1,cat.id,java.time.LocalDate.now()))
            val before = ex.snapshot()
            assertTrue(runCatching { ex.remove(before.removal(batch)) }.isFailure)
            assertEquals(before,ex.snapshot())
        } finally { db.close() }
    }

    @Test fun archiveAndCsvFaults() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context,MoneyBookDatabase::class.java).build()
        val file = File.createTempFile("fault",".zip",context.cacheDir)
        try {
            val repo = LedgerRepository(db)
            val ledger = repo.initialize()
            repo.saveAccount(null,"合成卡","CNY",1200)
            val day = java.time.LocalDate.of(2026,12,1)
            val note = "=中文,含\"引号\"\n第二行"
            repo.saveTransaction(ledger,TransactionDraft(null,"expense",123,1,1,day,note,3723))
            db.recurringDao().insert(RecurringBill(0,1,1,123,note,day.toEpochDay(),3723,"MONTHLY"))
            val ex = Exchange(db)
            ex.configure { it.copy(retention=7,frequency="每周") }
            val saved = ex.snapshot()
            assertTrue(runCatching { Backup.read(file) }.isFailure)
            Backup.write(file,Archive(1,"0.1.0-test.29",saved))
            val restored = Backup.read(file).data
            assertEquals(saved,restored)
            val map = BillCsv.standard.withIndex().associate { it.value to it.index }
            for ((index,pattern) in CsvExport.formats.take(3).withIndex()) {
                val out = java.io.StringWriter()
                CsvExport.write(out,repo.observeTransactions(ledger).first(),saved.categories,pattern)
                val rows = BillCsv.read(BillCsv.decode(out.toString().toByteArray(),"UTF-8").reader()).toList()
                val plan = ex.preview(ledger,"回导.csv",rows,map,null,false,true,true)
                assertEquals(saved.bills.single().copy(id=0,secondOfDay=listOf(3723,3720,0)[index]),plan.bills.single())
                if (index == 0) {
                    ex.commit(plan)
                    assertEquals(plan.bills.single(),ex.snapshot().bills.last().copy(id=0))
                    ex.replace(ex.snapshot(),restored)
                }
            }
            val sql = db.openHelper.writableDatabase
            sql.execSQL("CREATE TRIGGER fail_insert BEFORE INSERT ON transactions BEGIN SELECT RAISE(ABORT,'模拟中断'); END")
            assertTrue(runCatching { ex.replace(saved,restored) }.isFailure)
            assertEquals(saved,ex.snapshot())
            sql.execSQL("DROP TRIGGER fail_insert")
            val input = "日期时间,一级分类,金额,备注\n"+"20261201,测试,-1.00,模拟\n".repeat(1001)
            val plan = ex.preview(ledger,"批量.csv",BillCsv.read(input.reader()).toList(),
                BillCsv.simple.withIndex().associate { it.value to it.index },null,false,true,false)
            sql.execSQL("CREATE TRIGGER fail_batch BEFORE INSERT ON transactions WHEN (SELECT COUNT(*) FROM transactions)>500 BEGIN SELECT RAISE(ABORT,'模拟空间不足'); END")
            assertTrue(runCatching { ex.commit(plan) }.isFailure)
            assertEquals(saved,ex.snapshot())
            sql.execSQL("DROP TRIGGER fail_batch")
            ex.replace(saved,null)
            ex.replace(ex.snapshot(),restored)
            assertEquals(saved,ex.snapshot())
        } finally { db.close(); file.delete() }
    }

    @Test fun syntheticRoundTrips() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        for (size in listOf(1000,10000,50000,100000)) {
            val db = Room.inMemoryDatabaseBuilder(context,MoneyBookDatabase::class.java).build()
            val file = File.createTempFile("scale",".zip",context.cacheDir)
            val csv = File.createTempFile("scale",".csv",context.cacheDir)
            try {
                val id = LedgerRepository(db).initialize()
                val ex = Exchange(db)
                var start = System.nanoTime()
                fun measure(label: String, bytes: Long) {
                    val runtime = Runtime.getRuntime()
                    val ms = (System.nanoTime()-start)/1000000
                    androidx.test.platform.app.InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")?.let {
                        File(it,"scale.csv").appendText("$size,$label,$ms,${runtime.totalMemory()-runtime.freeMemory()}\n")
                    }
                    android.util.Log.i("MoneyBookDateTest","合成 $size 笔 $label "+ms+"毫秒 文件字节 $bytes 堆使用 "+(runtime.totalMemory()-runtime.freeMemory()))
                    start = System.nanoTime()
                }
                suspend fun load() {
                    val text = "日期时间,一级分类,金额,备注\n"+"20261201,合成分类,-1.00,合成\n".repeat(size)
                    val rows = BillCsv.read(text.reader()).toList()
                    val plan = ex.preview(id,"合成.csv",rows,BillCsv.simple.withIndex().associate { it.value to it.index },null,null,true,false)
                    assertEquals(size,plan.bills.size)
                    ex.commit(plan)
                    measure("导入",text.toByteArray().size.toLong())
                }
                load()
                val repo = LedgerRepository(db)
                val day = java.time.LocalDate.of(2026,12,1)
                val account = repo.observeBalances(id).first().single().id
                val draft = TransactionDraft(null,"expense",100,account,1,day)
                start = System.nanoTime()
                val key = repo.saveTransaction(id,draft)
                measure("新增",0)
                repo.saveTransaction(id,draft.copy(id=key,amountMinor=200))
                measure("修改",0)
                repo.deleteTransaction(key)
                measure("单删",0)
                db.recurringDao().net(account)
                measure("净额校验查询",0)
                repo.observeBalances(id).first()
                measure("余额",0)
                suspend fun pages() {
                    val rows = repo.observeTransactions(id).first()
                    measure("明细读取",0)
                    Statistics(ScopeFilter.month(day),repo.observeCategories().first(),rows)
                    measure("统计计算",0)
                }
                pages()
                val saved = ex.snapshot()
                start = System.nanoTime()
                csv.bufferedWriter().use {
                    CsvExport.write(it,repo.observeTransactions(id).first(),saved.categories,CsvExport.formats.first())
                }
                measure("导出",csv.length())
                assertEquals(size+1,csv.bufferedReader().use { BillCsv.read(it).count() })
                start = System.nanoTime()
                Backup.write(file,Archive(1,"0.1.0-test.12",saved))
                measure("备份",file.length())
                val keys = saved.bills.take(1000).map { it.id }.toSet()
                assertTrue(runCatching { repo.deleteSelected(id,keys + Long.MAX_VALUE) }.isFailure)
                assertEquals(saved,ex.snapshot())
                start = System.nanoTime()
                repo.deleteSelected(id,keys)
                measure("批删千笔",0)
                ex.remove(ex.snapshot().removal(null))
                measure("删除",0)
                assertTrue(ex.snapshot().bills.isEmpty())
                ex.replace(ex.snapshot(),Backup.read(file).data)
                measure("恢复",file.length())
                assertEquals(saved,ex.snapshot())
            } finally { db.close(); file.delete(); csv.delete() }
        }
    }
}
