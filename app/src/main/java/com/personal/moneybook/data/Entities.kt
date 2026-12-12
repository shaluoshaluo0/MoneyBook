package com.personal.moneybook.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "ledgers")
data class LedgerEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String, val currencyCode: String = "CNY", val isArchived: Boolean = false)

@Entity(tableName = "accounts", indices = [Index("ledgerId")])
data class AccountEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val ledgerId: Long, val name: String, val currencyCode: String = "CNY", val openingBalanceMinor: Long = 0, val isArchived: Boolean = false)

@Entity(tableName = "categories", indices = [Index("parentId"), Index("kind"), Index("isActive")])
data class CategoryEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String, val kind: String, val parentId: Long? = null, val icon: String = "category", val colorArgb: Long = 0xFF607D8B, val sortOrder: Int = 0, val isActive: Boolean = true)

@Entity(tableName = "transactions", indices = [Index("occurredAtEpochDay"), Index("ledgerId"), Index("accountId"), Index("categoryId")])
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ledgerId: Long,
    val kind: String,
    val amountMinor: Long,
    val currencyCode: String = "CNY",
    val accountId: Long,
    val toAccountId: Long? = null,
    val categoryId: Long? = null,
    val occurredAtEpochDay: Long,
    val note: String = "",
    val secondOfDay: Int? = null
)

object TransactionKind {
    const val INCOME = "income"
    const val EXPENSE = "expense"
    const val TRANSFER = "transfer"
}

object CategoryKind {
    const val INCOME = TransactionKind.INCOME
    const val EXPENSE = TransactionKind.EXPENSE
}

data class AccountBalance(
    val id: Long,
    val ledgerId: Long,
    val name: String,
    val currencyCode: String,
    val openingBalanceMinor: Long,
    val balanceMinor: Long,
    val isArchived: Boolean
)

data class TransactionRow(
    val id: Long,
    val kind: String,
    val amountMinor: Long,
    val currencyCode: String,
    val accountId: Long,
    val toAccountId: Long?,
    val categoryId: Long?,
    val occurredAtEpochDay: Long,
    val note: String,
    val accountName: String,
    val toAccountName: String?,
    val categoryName: String?,
    val secondOfDay: Int?
)
