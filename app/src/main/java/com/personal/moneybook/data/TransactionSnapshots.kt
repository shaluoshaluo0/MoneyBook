package com.personal.moneybook.data

import androidx.room.InvalidationTracker
import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flow

private val order = Comparator<TransactionRow> { a, b ->
    var result = b.occurredAtEpochDay.compareTo(a.occurredAtEpochDay)
    if (result == 0) result = (b.secondOfDay ?: -1).compareTo(a.secondOfDay ?: -1)
    if (result == 0) result = b.id.compareTo(a.id)
    result
}

// 只对已知降序的快照二分，其他来源（导出、测试等）仍按原顺序筛选。
internal class SortedBills(private val rows: List<TransactionRow>) : AbstractList<TransactionRow>(), RandomAccess {
    override val size get() = rows.size
    override fun get(index: Int) = rows[index]

    private fun boundary(day: Long, include: Boolean): Int {
        var lo = 0
        var hi = size
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            val value = rows[mid].occurredAtEpochDay
            if (value > day || (include && value == day)) lo = mid + 1 else hi = mid
        }
        return lo
    }

    fun range(days: LongRange) = rows.subList(boundary(days.last, false), boundary(days.first, true))
}

internal fun List<TransactionRow>.within(days: LongRange): List<TransactionRow> =
    if (this is SortedBills) range(days) else filter { it.occurredAtEpochDay in days }

private fun MoneyBookDatabase.invalidations() = callbackFlow<Unit> {
    val observer = object : InvalidationTracker.Observer("transactions", "accounts", "categories") {
        override fun onInvalidated(tables: Set<String>) { trySend(Unit) }
    }
    invalidationTracker.addObserver(observer)
    trySend(Unit)
    awaitClose { invalidationTracker.removeObserver(observer) }
}.conflate()

// 与 Room 一样只在主写连接上记录。超过上限后只保留全量刷新标志，避免导入时日志无限增长。
private const val limit = 512
private fun SupportSQLiteDatabase.installJournal() {
    execSQL("CREATE TEMP TABLE mb_changes(id INTEGER)")
    execSQL("CREATE TEMP TABLE mb_owner(token TEXT)")
    execSQL("INSERT INTO mb_owner VALUES(NULL)")
    for (table in listOf("transactions", "accounts", "categories")) {
        for (op in listOf("INSERT", "UPDATE", "DELETE")) {
            val record = when {
                table != "transactions" -> "INSERT INTO mb_changes VALUES(NULL);"
                op == "DELETE" -> "INSERT INTO mb_changes VALUES(OLD.id);"
                op == "UPDATE" -> "INSERT INTO mb_changes VALUES(OLD.id); INSERT INTO mb_changes SELECT NEW.id WHERE OLD.id != NEW.id;"
                else -> "INSERT INTO mb_changes VALUES(NEW.id);"
            }
            execSQL("CREATE TEMP TRIGGER mb_${table}_$op AFTER $op ON main.$table " +
                "WHEN NOT EXISTS(SELECT 1 FROM mb_changes WHERE rowid > $limit) BEGIN $record END")
        }
    }
}

private fun SupportSQLiteDatabase.scalar(sql: String) = query(sql).use {
    if (it.moveToFirst()) it.getString(0) else null
}

internal fun MoneyBookDatabase.transactionSnapshots(ledger: Long): Flow<List<TransactionRow>> = flow {
    val dao = transactionDao()
    var previous: SortedBills? = null
    var version: String? = null
    val token = java.util.UUID.randomUUID().toString()
    invalidations().collect {
        val before = previous
        val ids = HashSet<Long>()
        val (full, rows) = withTransaction {
            val sql = openHelper.writableDatabase
            if (sql.scalar("SELECT name FROM sqlite_temp_master WHERE name='mb_owner'") == null) {
                sql.installJournal()
            }
            // 其他连接提交、重连或另一订阅读走日志时，不能复用本地快照。
            val current = sql.scalar("PRAGMA data_version")
            var reload = before == null || current == null || current != version ||
                sql.scalar("SELECT token FROM mb_owner") != token
            if (!reload) sql.query("SELECT id FROM mb_changes").use { cursor ->
                while (cursor.moveToNext()) {
                    if (cursor.isNull(0) || cursor.position >= limit) {
                        reload = true
                        break
                    }
                    ids.add(cursor.getLong(0))
                }
            }
            version = current
            sql.execSQL("DELETE FROM mb_changes")
            sql.execSQL("UPDATE mb_owner SET token=?", arrayOf(token))
            reload to when {
                reload -> dao.allRows(ledger)
                ids.isEmpty() -> emptyList()
                else -> dao.changedRows(ledger, ids.toList())
            }
        }
        // 排序、合并在释放写锁之后进行，不改动已经交给界面的列表。
        if (full || ids.isNotEmpty()) {
            val next = if (full) rows.sortedWith(order) else {
                val old = checkNotNull(before)
                val retained = ArrayList<TransactionRow>(old.size + rows.size)
                if (ids.size == 1) {
                    val changed = ids.first()
                    for (bill in old) if (bill.id != changed) retained.add(bill)
                } else {
                    old.filterNotTo(retained) { it.id in ids }
                }
                for (row in rows) retained.add(-retained.binarySearch(row, order) - 1, row)
                retained
            }
            val snapshot = SortedBills(next)
            previous = snapshot
            emit(snapshot)
        }
    }
}
