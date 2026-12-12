package com.personal.moneybook.data

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities = [LedgerEntity::class, AccountEntity::class, CategoryEntity::class, TransactionEntity::class], version = 1, exportSchema = true)
abstract class MoneyBookDatabase : RoomDatabase() {
    abstract fun ledgerDao(): LedgerDao
    abstract fun accountDao(): AccountDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
}
