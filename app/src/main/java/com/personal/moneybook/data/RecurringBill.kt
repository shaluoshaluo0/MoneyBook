package com.personal.moneybook.data

import androidx.room.*
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "recurring")
data class RecurringBill(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val accountId: Long, val categoryId: Long, val amount: Long, val note: String,
    val firstDay: Long, val seconds: Int, val frequency: String,
    val nextIndex: Long = 0, val paused: Boolean = false
) {
    fun schedule() = BillSchedule(LocalDate.ofEpochDay(firstDay), BillFrequency.valueOf(frequency))
    fun nextDate() = schedule().dateAt(nextIndex)
    fun validate() {
        require(amount > 0 && seconds in 0..86399 && nextIndex in 0L..600000L)
        require(LocalDate.ofEpochDay(firstDay).year in 1..9999 && nextDate().year <= 10000)
    }
}

@Dao
interface RecurringDao {
    @Query("SELECT * FROM recurring ORDER BY id") fun observe(): Flow<List<RecurringBill>>
    @Query("SELECT * FROM recurring ORDER BY id") suspend fun all(): List<RecurringBill>
    @Query("SELECT * FROM recurring WHERE id=:id") suspend fun find(id: Long): RecurringBill?
    @Insert suspend fun insert(value: RecurringBill): Long
    @Update suspend fun update(value: RecurringBill)
    @Delete suspend fun delete(value: RecurringBill)
    @Query("SELECT COALESCE(SUM(CASE WHEN kind='income' THEN amountMinor ELSE -amountMinor END),0) FROM transactions WHERE accountId=:accountId")
    suspend fun net(accountId: Long): Long
    @Query("DELETE FROM recurring") suspend fun clear()
}

class RecurringStore(private val db: MoneyBookDatabase) {
    private val dao = db.recurringDao()
    val rules = dao.observe()
    suspend fun hasActiveRules() = dao.all().any { !it.paused }

    suspend fun change(old: RecurringBill?, value: RecurringBill?) = db.withTransaction {
        if (old != null) check(dao.find(old.id) == old) { "周期账单已变化，请重新操作" }
        if (value == null) {
            dao.delete(requireNotNull(old))
        } else {
            value.validate()
            require(db.accountDao().getById(value.accountId)?.isArchived == false) { "账户不可用" }
            require(db.categoryDao().getById(value.categoryId)?.isActive == true) { "分类不可用" }
            if (old == null) dao.insert(value) else {
                require(old.id == value.id)
                dao.update(value)
            }
        }
        Unit
    }

    // 每批在事务内重读进度，避免后台任务和前台同时补记同一期。
    suspend fun post(now: LocalDateTime): Int {
        val ledger = LedgerRepository(db)
        var count = 0
        for (rule in dao.all().filterNot { it.paused }) {
            while (true) {
                val added = db.withTransaction {
                    val current = dao.find(rule.id) ?: return@withTransaction 0
                    if (current.paused) return@withTransaction 0
                    val account = db.accountDao().getById(current.accountId) ?: return@withTransaction 0
                    val category = db.categoryDao().getById(current.categoryId) ?: return@withTransaction 0
                    if (account.isArchived || !category.isActive) return@withTransaction 0
                    val through = if (now.toLocalTime().toSecondOfDay() < current.seconds)
                        now.toLocalDate().minusDays(1) else now.toLocalDate()
                    val dates = current.schedule().dueDates(current.nextIndex, through).take(64).toList()
                    if (dates.isEmpty()) return@withTransaction 0
                    var net = dao.net(account.id)
                    for (day in dates) {
                        net = Math.addExact(net, if (category.kind == "income") current.amount else -current.amount)
                        Math.addExact(account.openingBalanceMinor, net)
                        ledger.saveTransaction(account.ledgerId, TransactionDraft(
                            kind = category.kind, amountMinor = current.amount, accountId = account.id,
                            categoryId = category.id, date = day, note = current.note, secondOfDay = current.seconds
                        ))
                    }
                    dao.update(current.copy(nextIndex = current.nextIndex + dates.size))
                    dates.size
                }
                count += added
                if (added < 64) break
            }
        }
        return count
    }
}
