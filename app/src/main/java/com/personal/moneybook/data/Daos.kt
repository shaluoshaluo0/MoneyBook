package com.personal.moneybook.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LedgerDao {
    @Query("SELECT * FROM ledgers WHERE isArchived = 0 ORDER BY id")
    fun observeActive(): Flow<List<LedgerEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(ledger: LedgerEntity): Long

    @Query("SELECT * FROM ledgers WHERE isArchived = 0 ORDER BY id LIMIT 1")
    suspend fun firstActive(): LedgerEntity?
}

@Dao
interface AccountDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(account: AccountEntity): Long

    @Query("SELECT * FROM accounts WHERE ledgerId = :ledgerId ORDER BY id")
    fun observeAllByLedger(ledgerId: Long): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): AccountEntity?

    @androidx.room.Update
    suspend fun update(account: AccountEntity)

    @Query("DELETE FROM accounts WHERE id = :id AND openingBalanceMinor = 0")
    suspend fun deleteEmpty(id: Long): Int

    @Query("""SELECT a.id, a.ledgerId, a.name, a.currencyCode, a.openingBalanceMinor,
        a.openingBalanceMinor + COALESCE(SUM(CASE
            WHEN t.kind = 'income' THEN t.amountMinor
            WHEN t.kind = 'expense' THEN -t.amountMinor
            ELSE 0 END), 0) AS balanceMinor
        FROM accounts a LEFT JOIN `transactions` t ON t.accountId = a.id AND t.currencyCode = a.currencyCode AND t.ledgerId = a.ledgerId
        WHERE a.ledgerId = :ledgerId GROUP BY a.id ORDER BY a.id""")
    fun observeBalances(ledgerId: Long): Flow<List<AccountBalance>>
}

@Dao
interface CategoryDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(category: CategoryEntity): Long

    @Query("SELECT * FROM categories ORDER BY kind, sortOrder, id")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY kind, sortOrder, id")
    suspend fun getAll(): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): CategoryEntity?

    @Query("SELECT COUNT(*) FROM categories WHERE parentId = :id")
    suspend fun countChildren(id: Long): Int

    @Query("SELECT COUNT(*) FROM `transactions` WHERE categoryId = :id")
    suspend fun countTransactions(id: Long): Int

    @Query("SELECT COUNT(*) FROM categories WHERE kind = :kind AND parentId IS :parent AND name = :name AND id != :exceptId")
    suspend fun countSiblings(kind: String, parent: Long?, name: String, exceptId: Long): Int

    @Query("UPDATE `transactions` SET categoryId = :target WHERE categoryId = :source AND kind = :kind")
    suspend fun reassign(source: Long, target: Long, kind: String): Int

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    @androidx.room.Update
    suspend fun update(category: CategoryEntity)
}

@Dao
interface TransactionDao {
    @Query("SELECT * FROM `transactions` WHERE ledgerId = :ledgerId ORDER BY occurredAtEpochDay DESC, secondOfDay DESC, id DESC")
    fun observeByLedger(ledgerId: Long): Flow<List<TransactionEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(transaction: TransactionEntity): Long

    @Query("""SELECT t.id, t.kind, t.amountMinor, t.currencyCode, t.accountId,
        t.categoryId, t.occurredAtEpochDay, t.secondOfDay, t.note, a.name AS accountName,
        c.name AS categoryName
        FROM `transactions` t JOIN accounts a ON a.id = t.accountId
        LEFT JOIN categories c ON c.id = t.categoryId
        WHERE t.ledgerId = :ledgerId""")
    suspend fun allRows(ledgerId: Long): List<TransactionRow>

    @Query("""SELECT t.id, t.kind, t.amountMinor, t.currencyCode, t.accountId,
        t.categoryId, t.occurredAtEpochDay, t.secondOfDay, t.note, a.name AS accountName,
        c.name AS categoryName
        FROM `transactions` t JOIN accounts a ON a.id = t.accountId
        LEFT JOIN categories c ON c.id = t.categoryId
        WHERE t.ledgerId = :ledgerId AND t.id IN (:ids)""")
    suspend fun changedRows(ledgerId: Long, ids: List<Long>): List<TransactionRow>

    @Query("SELECT * FROM `transactions` WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): TransactionEntity?

    @androidx.room.Update
    suspend fun update(transaction: TransactionEntity)

    @Query("SELECT DISTINCT accountId FROM transactions WHERE ledgerId=:ledger AND id IN (:ids)")
    suspend fun affectedAccounts(ledger: Long, ids: List<Long>): List<Long>

    @Query("DELETE FROM transactions WHERE ledgerId=:ledger AND id IN (:ids)")
    suspend fun deleteBatch(ledger: Long, ids: List<Long>): Int

    @androidx.room.Query("DELETE FROM `transactions` WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    @Query("SELECT COUNT(*) FROM `transactions` WHERE accountId = :accountId")
    suspend fun countByAccount(accountId: Long): Int
}
