package com.personal.moneybook.data

import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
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
            val prefs = context.getSharedPreferences("appearance_and_notifications", Context.MODE_PRIVATE)
            when (phase) {
                "revokeTestDirectory" -> runBlocking {
                    check(android.os.Build.FINGERPRINT.contains("generic") || android.os.Build.MODEL.contains("sdk"))
                    val db = open(context,"moneybook.db")
                    try {
                        val service = com.personal.moneybook.LocalBackup(context,Exchange(db))
                        val tree = android.net.Uri.parse(checkNotNull(service.local.getString("tree",null)))
                        check(android.provider.DocumentsContract.getTreeDocumentId(tree) == "primary:AAAMB14A")
                        val old = service.local.getString("history",null)
                        for (flag in listOf(android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                            android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)) {
                            context.contentResolver.releasePersistableUriPermission(tree,flag)
                            val failure = runCatching { service.auto(true) }.exceptionOrNull()
                            check(failure is com.personal.moneybook.DirectoryFailure)
                            check(service.local.getString("error",null)?.contains("授权") == true)
                            assertEquals(old,service.local.getString("history",null))
                        }
                    } finally { db.close() }
                }
                "interruptWrite", "verifyInterrupted" -> runBlocking {
                    val name = "isolated-interrupt-30.db"
                    if (phase == "interruptWrite") check(!context.getDatabasePath(name).exists())
                    val db = open(context,name)
                    val repo = LedgerRepository(db)
                    val ex = Exchange(db)
                    try {
                        if (phase == "interruptWrite") {
                            val id = repo.initialize()
                            repo.saveAccount(null,"合成","CNY",123)
                            val before = ex.snapshot()
                            db.withTransaction {
                                repo.saveTransaction(id,TransactionDraft(null,"expense",100,1,1,LocalDate.now()))
                                val rows = BillCsv.read(("日期时间,一级分类,金额,备注\n"+"20261201,测试,-1,模拟\n".repeat(1001)).reader()).toList()
                                ex.commit(ex.preview(id,"模拟.csv",rows,BillCsv.simple.withIndex().associate { it.value to it.index },null,false,true,false))
                                ex.replace(ex.snapshot(),before.copy(accounts=before.accounts.map { it.copy(openingBalanceMinor=456) }))
                                java.io.File(context.filesDir,"interrupt-ready").writeText("ready")
                                kotlinx.coroutines.delay(90000)
                                error("未收到强制关闭")
                            }
                        } else {
                            val result = ex.snapshot()
                            assertEquals(123L,result.accounts.single().openingBalanceMinor)
                            assertTrue(result.bills.isEmpty() && result.batches.isEmpty() && result.sources.isEmpty())
                            assertEquals(11,result.categories.size)
                        }
                    } finally { db.close() }
                }
                "setTheme" -> {
                    val settingsDb = open(context,"moneybook.db")
                    try {
                        runBlocking { Exchange(settingsDb).configure { it.copy(retention = 7) } }
                    } finally { settingsDb.close() }
                    check(context.getSharedPreferences("local_backup", Context.MODE_PRIVATE)
                        .edit().putString("history", "[]").commit())
                    check(prefs.edit().putString("appearance","深色").commit())
                    val scheduler = checkNotNull(context.getSystemService(android.app.job.JobScheduler::class.java))
                    val service = android.content.ComponentName(context,"com.personal.moneybook.BackupService")
                    val job = android.app.job.JobInfo.Builder(512,service).setPeriodic(43200000L).setPersisted(true).build()
                    assertEquals(android.app.job.JobScheduler.RESULT_SUCCESS, scheduler.schedule(job))
                }
                "checkTheme" -> {
                    val settingsDb = open(context,"moneybook.db")
                    try {
                        runBlocking { assertEquals(7, Exchange(settingsDb).snapshot().prefs.retention) }
                    } finally { settingsDb.close() }
                    assertEquals("[]", context.getSharedPreferences("local_backup", Context.MODE_PRIVATE)
                        .getString("history", null))
                    val scheduler = checkNotNull(context.getSystemService(android.app.job.JobScheduler::class.java))
                    val job = checkNotNull(scheduler.getPendingJob(512))
                    assertTrue(job.isPersisted && job.isPeriodic)
                    assertEquals(43200000L, job.intervalMillis)
                    scheduler.cancel(512)
                    assertEquals("深色", prefs.getString("appearance",null))
                    androidx.test.core.app.ActivityScenario.launch(com.personal.moneybook.MainActivity::class.java).use {
                        it.recreate()
                        assertEquals("深色", prefs.getString("appearance",null))
                    }
                }
                "fresh" -> {
                    assertFalse(context.getDatabasePath("moneybook.db").exists())
                    val fresh = open(context, "moneybook.db")
                    try {
                        runBlocking {
                            val repo = LedgerRepository(fresh)
                            val ledger = repo.initialize()
                            assertTrue(repo.observeTransactions(ledger).first().isEmpty())
                            assertTrue(repo.observeAccounts(ledger).first().isEmpty())
                            assertEquals(11, repo.observeCategories().first().size)
                        }
                    } finally { fresh.close() }
                    androidx.test.core.app.ActivityScenario.launch(com.personal.moneybook.MainActivity::class.java).use {
                        it.onActivity { activity -> assertFalse(activity.isFinishing) }
                        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
                        assertEquals("跟随系统",prefs.getString("appearance",null))
                        it.recreate()
                        assertEquals("跟随系统",prefs.getString("appearance",null))
                    }
                }
                "exportFixture", "restoreFixture" -> verifyArchive(context,phase)
                "before" -> writeLegacy(context)
                "after" -> verifyFixture(context, "moneybook.db")
                else -> error("无效的升级测试参数")
            }
        }
    }

    private fun verifyArchive(context: Context, phase: String) = runBlocking {
        val file = java.io.File(context.filesDir,"stage5.zip")
        val db = open(context,"moneybook.db")
        try {
            val exchange = Exchange(db)
            val initial = exchange.snapshot()
            if (phase == "exportFixture") {
                assertEquals(2,initial.bills.size)
                val csv = "日期时间,一级分类,金额,备注\n20261201,跨安装测试,-2.34,合成"
                repeat(2) {
                    val plan = exchange.preview(1,"同名.csv",BillCsv.read(csv.reader()).toList(),
                        BillCsv.simple.withIndex().associate { it.value to it.index },null,null,true,false)
                    exchange.commit(plan)
                }
                Backup.write(file,Archive(System.currentTimeMillis(),"0.1.0-test.12",exchange.snapshot()))
            } else {
                assertTrue(initial.bills.isEmpty())
                val before = java.io.File(context.filesDir,"before.zip")
                Backup.write(before,Archive(System.currentTimeMillis(),"0.1.0-test.12",initial))
                assertEquals(initial,Backup.read(before).data)
                val saved = Backup.read(file).data
                exchange.replace(initial,saved)
                assertEquals(saved,exchange.snapshot())
                assertEquals(2,saved.sources.size)
                exchange.remove(saved.removal(saved.batches.last().id))
                assertEquals(1,exchange.snapshot().wallets.size)
                exchange.remove(exchange.snapshot().removal(null))
                assertEquals(2,exchange.snapshot().bills.size)
                assertTrue(exchange.snapshot().wallets.isEmpty())
                assertTrue(exchange.snapshot().labels.isEmpty())
            }
        } finally { db.close() }
    }

    // 旧 APK 提供 v2 的 Room 实现，不能从旧进程调用 v3 的构造函数或迁移对象。
    private fun writeLegacy(context: Context) {
        val name = "moneybook.db"
        assertFalse(context.getDatabasePath(name).exists())
        val db = Room.databaseBuilder(context, MoneyBookDatabase::class.java, name).build()
        try {
            val repo = LedgerRepository(db)
            val ledger = runBlocking { repo.initialize() }
            val sql = db.openHelper.writableDatabase
            assertEquals(2, sql.version)
            db.runInTransaction {
                sql.execSQL("INSERT INTO accounts VALUES (1,$ledger,'测试现金','CNY',10000,0),(2,$ledger,'测试银行卡','CNY',0,0)")
                sql.execSQL("INSERT INTO categories VALUES (100,'三餐','expense',1,'category',0,0,1)")
                sql.execSQL("""INSERT INTO transactions VALUES
                    (1,$ledger,'income',5000,'CNY',1,NULL,8,20574,'升级验证'),
                    (2,$ledger,'expense',1000,'CNY',1,NULL,100,20574,'升级验证'),
                    (3,$ledger,'transfer',2000,'CNY',1,2,NULL,20574,'')""")
            }
            checkFixture(db)
        } finally { db.close() }
    }

    private fun open(context: Context, name: String) =
        Room.databaseBuilder(context, MoneyBookDatabase::class.java, name)
            .addMigrations(MoneyBookDatabase.MIGRATION_1_2, MoneyBookDatabase.MIGRATION_2_3, MoneyBookDatabase.MIGRATION_3_4, MoneyBookDatabase.MIGRATION_4_5, MoneyBookDatabase.MIGRATION_5_6).build()

    private fun writeFixture(context: Context, name: String) {
        assertFalse("已有数据库，拒绝写入", context.getDatabasePath(name).exists())
        val db = open(context, name)
        try {
            runBlocking {
                val repo = LedgerRepository(db)
                val ledger = repo.initialize()
                repo.saveAccount(null, "测试现金", "CNY", 10_000)
                repo.saveAccount(null, "测试银行卡", "CNY", 0)
                val (cash) = repo.observeAccounts(ledger).first()
                val categories = repo.observeCategories().first()
                val date = LocalDate.of(2026, 5, 1)
                for ((kind, amount) in listOf(TransactionKind.INCOME to 5_000L, TransactionKind.EXPENSE to 1_000L)) {
                    repo.saveTransaction(ledger, TransactionDraft(
                        kind = kind, amountMinor = amount, accountId = cash.id, date = date,
                        categoryId = categories.first { it.kind == kind }.id, note = "升级验证"
                    ))
                }
            }
        } finally {
            db.close()
        }
        verifyFixture(context, name)
    }

    private fun verifyFixture(context: Context, name: String) {
        assertTrue("覆盖后找不到原数据库", context.getDatabasePath(name).isFile)
        val db = if (context.packageManager.getPackageInfo(context.packageName, 0).versionCode < 11)
            Room.databaseBuilder(context, MoneyBookDatabase::class.java, name)
                .addMigrations(MoneyBookDatabase.MIGRATION_1_2, MoneyBookDatabase.MIGRATION_2_3).build()
        else if (context.packageManager.getPackageInfo(context.packageName, 0).versionCode == 11)
            Room.databaseBuilder(context, MoneyBookDatabase::class.java, name)
                .addMigrations(MoneyBookDatabase.MIGRATION_1_2, MoneyBookDatabase.MIGRATION_2_3, MoneyBookDatabase.MIGRATION_3_4).build()
        // test.12 至 test.16 的应用包只提供到 Room v5 的迁移对象。
        else if (context.packageManager.getPackageInfo(context.packageName, 0).versionCode < 17)
            Room.databaseBuilder(context, MoneyBookDatabase::class.java, name)
                .addMigrations(MoneyBookDatabase.MIGRATION_1_2, MoneyBookDatabase.MIGRATION_2_3,
                    MoneyBookDatabase.MIGRATION_3_4, MoneyBookDatabase.MIGRATION_4_5).build()
        else open(context, name)
        try {
            checkFixture(db)
            if (name == "moneybook.db" && db.openHelper.readableDatabase.version >= 4) {
                db.openHelper.readableDatabase.query("SELECT payload FROM legacy_v3 WHERE id=3").use {
                    assertTrue(it.moveToFirst())
                    assertEquals(2000L, org.json.JSONObject(it.getString(0)).getLong("amountMinor"))
                }
            }
            if (name == "moneybook.db") runBlocking {
                val repo = LedgerRepository(db)
                val rows = repo.observeTransactions(1).first()
                assertTrue(rows.all { it.secondOfDay == null && it.occurredAtEpochDay == 20574L })
                assertEquals(100L, rows.single { it.kind == "expense" }.categoryId)
                assertEquals(12, repo.observeCategories().first().size)
                assertEquals(1L, db.categoryDao().getById(100)?.parentId)
                if (context.packageManager.getPackageInfo(context.packageName, 0).versionCode == 7) {
                    // 使用旧版也具备的事务接口，避免调用新版本才有的移动参数。
                    db.runInTransaction {
                        db.openHelper.writableDatabase.execSQL("UPDATE categories SET icon='coffee', colorArgb=${0xFF6750A4} WHERE id=100")
                    }
                }
                assertEquals(0xFF6750A4, db.categoryDao().getById(100)?.colorArgb)
                assertEquals("coffee", db.categoryDao().getById(100)?.icon)
            }
        } finally { db.close() }
    }

    private fun checkFixture(db: MoneyBookDatabase) {
            runBlocking {
                val repo = LedgerRepository(db)
                val ledger = checkNotNull(db.ledgerDao().firstActive()).id
                val balances = repo.observeBalances(ledger).first()
                assertEquals(listOf("测试现金", "测试银行卡"), balances.map { it.name })
                val sql = db.openHelper.readableDatabase
                val legacy = sql.version < 4
                assertEquals(if (legacy) listOf(12_000L,2_000L) else listOf(14_000L,0L), balances.map { it.balanceMinor })
                val rows = repo.observeTransactions(ledger).first()
                assertEquals(if (legacy) 3 else 2, rows.size)
                if (legacy) sql.query("SELECT accountId,toAccountId,amountMinor FROM transactions WHERE id=3").use {
                    assertTrue(it.moveToFirst())
                    assertEquals(balances.first().id,it.getLong(0))
                    assertEquals(balances.last().id,it.getLong(1))
                    assertEquals(2000L,it.getLong(2))
                }
                assertEquals(5_000L, rows.single { it.kind == TransactionKind.INCOME }.amountMinor)
                assertEquals(1_000L, rows.single { it.kind == TransactionKind.EXPENSE }.amountMinor)
                assertEquals(2, rows.count { it.note == "升级验证" && it.categoryName != null })
            }
    }
}
