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
}

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts WHERE ledgerId = :ledgerId AND isArchived = 0 ORDER BY id")
    fun observeByLedger(ledgerId: Long): Flow<List<AccountEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(account: AccountEntity): Long
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories WHERE kind = :kind AND isActive = 1 ORDER BY sortOrder, id")
    fun observeActiveByKind(kind: String): Flow<List<CategoryEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(category: CategoryEntity): Long
}

@Dao
interface TransactionDao {
    @Query("SELECT * FROM `transactions` WHERE ledgerId = :ledgerId ORDER BY occurredAtEpochDay DESC, id DESC")
    fun observeByLedger(ledgerId: Long): Flow<List<TransactionEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(transaction: TransactionEntity): Long
}
