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
            WHEN t.kind = 'income' AND t.accountId = a.id THEN t.amountMinor
            WHEN t.kind = 'expense' AND t.accountId = a.id THEN -t.amountMinor
            WHEN t.kind = 'transfer' AND t.accountId = a.id THEN -t.amountMinor
            WHEN t.kind = 'transfer' AND t.toAccountId = a.id THEN t.amountMinor
            ELSE 0 END), 0) AS balanceMinor
        FROM accounts a LEFT JOIN `transactions` t ON (t.accountId = a.id OR t.toAccountId = a.id)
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

    @Query("""SELECT t.id, t.kind, t.amountMinor, t.currencyCode, t.accountId, t.toAccountId,
        t.categoryId, t.occurredAtEpochDay, t.secondOfDay, t.note, a.name AS accountName,
        destination.name AS toAccountName, c.name AS categoryName
        FROM `transactions` t JOIN accounts a ON a.id = t.accountId
        LEFT JOIN accounts destination ON destination.id = t.toAccountId
        LEFT JOIN categories c ON c.id = t.categoryId
        WHERE t.ledgerId = :ledgerId
        ORDER BY t.occurredAtEpochDay DESC, t.secondOfDay DESC, t.id DESC""")
    fun observeRowsByLedger(ledgerId: Long): Flow<List<TransactionRow>>

    @Query("SELECT * FROM `transactions` WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): TransactionEntity?

    @androidx.room.Update
    suspend fun update(transaction: TransactionEntity)

    @androidx.room.Query("DELETE FROM `transactions` WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    @Query("SELECT COUNT(*) FROM `transactions` WHERE accountId = :accountId OR toAccountId = :accountId")
    suspend fun countByAccount(accountId: Long): Int
}
