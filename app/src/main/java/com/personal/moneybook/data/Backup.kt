package com.personal.moneybook.data

import androidx.room.withTransaction
import java.io.*
import java.security.MessageDigest
import java.util.zip.*

data class Archive(val time: Long, val version: String, val data: Snapshot) {
    fun summary() = java.time.Instant.ofEpochMilli(time).atZone(java.time.ZoneId.systemDefault()).toLocalDateTime().toString()+
        " · "+version+"\n账本 "+data.ledgers.size+"，账户 "+data.accounts.size+"，分类 "+data.categories.size+
        "，账单 "+data.bills.size+"，周期规则 "+data.recurring.size+"，活动批次 "+data.batches.count { !it.closed }
}

private const val MAX_BYTES = 48L*1024*1024

object Backup {
    // 容器版本决定清单布局，数据版本决定快照解码方式，均独立于应用版本。
    private const val FORMAT = 1
    private const val SNAPSHOT_SCHEMA = 6
    private val legacy = Regex("""0\.1\.0-test\.\d{1,10}""")
    private val stable = Regex("""1\.(0|[1-9][0-9]{0,8})\.(0|[1-9][0-9]{0,8})""")

    private fun checkMetadata(version: String, time: Long) {
        require(legacy.matches(version) || stable.matches(version)) { "不支持的备份来源版本" }
        require(time >= 0) { "备份时间无效" }
    }

    private fun digest() = MessageDigest.getInstance("SHA-256")

    private fun DataOutputStream.string(s: String) {
        val bytes = s.toByteArray()
        require(bytes.size <= 262144)
        writeInt(bytes.size)
        write(bytes)
    }

    private fun DataInputStream.string(): String {
        val n = readInt()
        require(n in 0..262144)
        val bytes = ByteArray(n).also { readFully(it) }
        return Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString()
    }

    private fun <T> DataInputStream.rows(block: DataInputStream.() -> T): List<T> {
        val n = readInt()
        require(n in 0..300000)
        return List(n) { block() }
    }

    private fun DataOutputStream.encode(s: Snapshot) {
        string(s.prefs.pattern); string(s.prefs.frequency); writeInt(s.prefs.retention)
        writeInt(s.ledgers.size)
        for (v in s.ledgers) { writeLong(v.id); string(v.name); string(v.currencyCode); writeBoolean(v.isArchived) }
        writeInt(s.accounts.size)
        for (v in s.accounts) {
            writeLong(v.id); writeLong(v.ledgerId); string(v.name); string(v.currencyCode)
            writeLong(v.openingBalanceMinor); writeBoolean(v.isArchived)
        }
        writeInt(s.categories.size)
        for (v in s.categories) {
            writeLong(v.id); string(v.name); string(v.kind); writeLong(v.parentId ?: 0)
            string(v.icon); writeLong(v.colorArgb); writeInt(v.sortOrder); writeBoolean(v.isActive)
        }
        writeInt(s.bills.size)
        for (v in s.bills) {
            writeLong(v.id); writeLong(v.ledgerId); string(v.kind); writeLong(v.amountMinor); string(v.currencyCode)
            writeLong(v.accountId); writeLong(v.categoryId); writeLong(v.occurredAtEpochDay); string(v.note)
            writeInt(v.secondOfDay ?: -1)
        }
        writeInt(s.batches.size)
        for (v in s.batches) {
            writeLong(v.id); writeLong(v.createdAt); string(v.fileName); string(v.template); writeLong(v.ledgerId)
            writeInt(v.total); writeInt(v.imported); writeInt(v.income); writeInt(v.expense); writeInt(v.zeros)
            writeInt(v.duplicates); writeInt(v.errors); writeInt(v.accounts); writeInt(v.parents); writeInt(v.children)
            writeBoolean(v.closed)
        }
        writeInt(s.sources.size)
        for (v in s.sources) { writeLong(v.id); writeLong(v.batchId) }
        writeInt(s.wallets.size)
        for (v in s.wallets) { writeLong(v.id); writeLong(v.batchId) }
        writeInt(s.labels.size)
        for (v in s.labels) { writeLong(v.id); writeLong(v.batchId) }
        writeInt(s.recurring.size)
        for (v in s.recurring) {
            writeLong(v.id); writeLong(v.accountId); writeLong(v.categoryId); writeLong(v.amount)
            string(v.note); writeLong(v.firstDay); writeInt(v.seconds); string(v.frequency)
            writeLong(v.nextIndex); writeBoolean(v.paused)
        }
    }

    private fun DataInputStream.decode(schema: Int): Snapshot {
        val settings = Preferences(1,string(),string(),readInt())
        return Snapshot(
            rows { LedgerEntity(readLong(),string(),string(),readBoolean()) },
            rows { AccountEntity(readLong(),readLong(),string(),string(),readLong(),readBoolean()) },
            rows { CategoryEntity(readLong(),string(),string(),readLong().takeUnless { it == 0L },string(),readLong(),readInt(),readBoolean()) },
            rows { TransactionEntity(readLong(),readLong(),string(),readLong(),string(),readLong(),readLong(),
                readLong(),string(),readInt().takeUnless { it == -1 }) },
            rows { ImportBatch(readLong(),readLong(),string(),string(),readLong(),readInt(),readInt(),readInt(),
                readInt(),readInt(),readInt(),readInt(),readInt(),readInt(),readInt(),readBoolean()) },
            rows { TransactionOrigin(readLong(),readLong()) },
            rows { AccountOrigin(readLong(),readLong()) },
            rows { CategoryOrigin(readLong(),readLong()) }, settings,
            if (schema == 5) emptyList() else rows {
                RecurringBill(readLong(),readLong(),readLong(),readLong(),string(),readLong(),readInt(),
                    string(),readLong(),readBoolean())
            }
        )
    }

    fun write(file: File, archive: Archive) {
        checkMetadata(archive.version, archive.time)
        validate(archive.data)
        ZipOutputStream(file.outputStream().buffered()).use { zip ->
            zip.putNextEntry(ZipEntry("data.bin"))
            val md = digest()
            val stream = DataOutputStream(java.security.DigestOutputStream(zip,md).buffered())
            stream.encode(archive.data)
            stream.flush()
            require(stream.size() <= MAX_BYTES)
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("manifest"))
            DataOutputStream(zip).apply {
                writeInt(FORMAT); writeInt(SNAPSHOT_SCHEMA); string(archive.version); writeLong(archive.time)
                string("data.bin"); writeInt(stream.size()); string("SHA-256"); write(md.digest()); flush()
            }
            zip.closeEntry()
        }
    }

    fun read(file: File): Archive {
        require(file.length() in 1..MAX_BYTES)
        ZipFile(file).use { zip ->
            require(zip.size() == 2)
            val manifest = requireNotNull(zip.getEntry("manifest"))
            val payload = requireNotNull(zip.getEntry("data.bin"))
            require(manifest.size in 1..1024 && payload.size in 1..MAX_BYTES)
            val input = DataInputStream(zip.getInputStream(manifest))
            require(input.readInt() == FORMAT)
            val schema = input.readInt()
            require(schema in 5..SNAPSHOT_SCHEMA) { "不支持此备份版本" }
            val version = input.string()
            val time = input.readLong()
            checkMetadata(version, time)
            require(input.string() == "data.bin" && input.readInt().toLong() == payload.size && input.string() == "SHA-256")
            val expected = ByteArray(32)
            input.readFully(expected)
            require(input.read() == -1)
            val md = digest()
            val raw = zip.getInputStream(payload)
            val block = ByteArray(16384)
            var count = 0L
            while (true) {
                val n = raw.read(block)
                if (n < 0) break
                count += n
                require(count <= payload.size)
                md.update(block,0,n)
            }
            require(count == payload.size && MessageDigest.isEqual(expected,md.digest())) { "备份校验失败" }
            val data = DataInputStream(zip.getInputStream(payload).buffered())
            val result = data.decode(schema)
            require(data.read() == -1)
            validate(result)
            return Archive(time,version,result)
        }
    }

    fun validate(s: Snapshot) {
        fun <T> index(list: List<T>, key: (T) -> Long) = list.associateBy(key).also {
            require(it.size == list.size && it.keys.all { id -> id in 1L until Long.MAX_VALUE })
        }
        val ledgers = index(s.ledgers) { it.id }
        require(s.ledgers.any { !it.isArchived })
        val accounts = index(s.accounts) { it.id }
        val cats = index(s.categories) { it.id }
        val bills = index(s.bills) { it.id }
        val batches = index(s.batches) { it.id }
        require(s.prefs.retention in 1..100 && s.prefs.frequency in listOf("关闭","每天","每周","每月"))
        CsvExport.formatter(s.prefs.pattern)
        for (ledger in s.ledgers) { require(ledger.name.isNotBlank()); MoneyAmount.scale(ledger.currencyCode) }
        for (a in s.accounts) {
            require(a.ledgerId in ledgers && a.name.isNotBlank())
            MoneyAmount.scale(a.currencyCode)
        }
        for (c in s.categories) {
            require(c.kind in listOf("income","expense") && c.name.isNotBlank())
            c.parentId?.let { require(cats.getValue(it).kind == c.kind && cats.getValue(it).parentId == null) }
        }
        index(s.recurring) { it.id }
        for (rule in s.recurring) {
            rule.validate()
            require(rule.accountId in accounts && rule.categoryId in cats)
        }
        val sums = mutableMapOf<Long,Long>()
        for (b in s.bills) {
            val a = accounts.getValue(b.accountId)
            require(a.ledgerId == b.ledgerId && b.currencyCode == a.currencyCode && b.amountMinor > 0)
            require(cats.getValue(b.categoryId).kind == b.kind && (b.secondOfDay == null || b.secondOfDay in 0..86399))
            require(java.time.LocalDate.ofEpochDay(b.occurredAtEpochDay).year in 1..9999)
            sums[a.id] = Math.addExact(sums[a.id] ?: 0L,if (b.kind=="income") b.amountMinor else -b.amountMinor)
        }
        for (a in s.accounts) Math.addExact(a.openingBalanceMinor,sums[a.id] ?: 0L)
        for (b in s.batches) {
            require(b.ledgerId in ledgers && b.imported > 0 && b.income.toLong()+b.expense == b.imported.toLong())
            require(listOf(b.income,b.expense,b.zeros,b.duplicates,b.errors,b.parents,b.children,b.accounts).all { it >= 0 })
            require(b.imported.toLong()+b.zeros+b.errors+b.duplicates == b.total.toLong())
        }
        index(s.sources) { it.id }
        index(s.wallets) { it.id }
        index(s.labels) { it.id }
        for (o in s.sources) require(!batches.getValue(o.batchId).closed && bills.getValue(o.id).ledgerId == batches.getValue(o.batchId).ledgerId)
        for (o in s.wallets) require(accounts.getValue(o.id).ledgerId == batches.getValue(o.batchId).ledgerId)
        for (o in s.labels) require(o.id in cats && o.batchId in batches)
    }
}

suspend fun Exchange.configure(change: (Preferences) -> Preferences) = db.withTransaction {
    val dao = db.exchangeDao()
    dao.settings(change(dao.settings() ?: Preferences()))
}

internal suspend fun Exchange.replace(before: Snapshot, replacement: Snapshot?) = db.withTransaction {
    require(snapshot() == before) { "当前数据已变化，请重新操作" }
    val dao = db.exchangeDao()
    replacement?.let { Backup.validate(it) }
    db.recurringDao().clear()
    dao.clearBills()
    dao.clearAccounts()
    dao.clearCategories()
    dao.clearBatches()
    dao.clearLedgers()
    dao.clearSettings()
    if (replacement == null) {
        db.openHelper.writableDatabase.execSQL("DROP TABLE IF EXISTS legacy_v3")
        LedgerRepository(db).initialize()
    } else {
        dao.restoreLedgers(replacement.ledgers)
        dao.restoreAccounts(replacement.accounts)
        dao.restoreCategories(replacement.categories)
        dao.restoreBatches(replacement.batches)
        dao.bills(replacement.bills)
        dao.sources(replacement.sources)
        replacement.wallets.forEach { dao.wallet(it) }
        replacement.labels.forEach { dao.label(it) }
        dao.settings(replacement.prefs)
        replacement.recurring.forEach { db.recurringDao().insert(it) }
        check(snapshot() == replacement) { "恢复核对失败" }
    }
    Unit
}
