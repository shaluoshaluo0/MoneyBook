package com.personal.moneybook.data

import androidx.room.*

@Dao
interface ExchangeDao {
    @Query("SELECT * FROM ledgers ORDER BY id") suspend fun ledgers(): List<LedgerEntity>
    @Query("SELECT * FROM accounts ORDER BY id") suspend fun accounts(): List<AccountEntity>
    @Query("SELECT * FROM transactions ORDER BY id") suspend fun bills(): List<TransactionEntity>
    @Query("SELECT * FROM import_batches ORDER BY id DESC") suspend fun batches(): List<ImportBatch>
    @Query("SELECT * FROM transactions_origin ORDER BY id") suspend fun sources(): List<TransactionOrigin>
    @Query("SELECT * FROM accounts_origin ORDER BY id") suspend fun wallets(): List<AccountOrigin>
    @Query("SELECT * FROM categories_origin ORDER BY id") suspend fun labels(): List<CategoryOrigin>
    @Insert suspend fun batch(value: ImportBatch): Long
    @Insert suspend fun bills(values: List<TransactionEntity>): List<Long>
    @Insert suspend fun sources(values: List<TransactionOrigin>)
    @Insert suspend fun wallet(value: AccountOrigin)
    @Insert suspend fun label(value: CategoryOrigin)
    @Query("DELETE FROM transactions WHERE id IN (:ids)") suspend fun remove(ids: List<Long>): Int
    @Query("UPDATE import_batches SET closed = 1 WHERE id IN (:ids)") suspend fun close(ids: List<Long>)

    @Query("SELECT * FROM preferences WHERE id=1") suspend fun settings(): Preferences?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun settings(value: Preferences)
    @Query("DELETE FROM preferences") suspend fun clearSettings()
    @Query("DELETE FROM transactions") suspend fun clearBills()
    @Query("DELETE FROM accounts") suspend fun clearAccounts()
    @Query("DELETE FROM categories") suspend fun clearCategories()
    @Query("DELETE FROM import_batches") suspend fun clearBatches()
    @Query("DELETE FROM ledgers") suspend fun clearLedgers()
    @Insert suspend fun restoreLedgers(values: List<LedgerEntity>)
    @Insert suspend fun restoreAccounts(values: List<AccountEntity>)
    @Insert suspend fun restoreCategories(values: List<CategoryEntity>)
    @Insert suspend fun restoreBatches(values: List<ImportBatch>)
}
