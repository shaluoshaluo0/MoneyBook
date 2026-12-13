package com.personal.moneybook.data

import androidx.room.*

@Entity(tableName = "import_batches")
data class ImportBatch(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val createdAt: Long,
    val fileName: String,
    val template: String,
    val ledgerId: Long,
    val total: Int,
    val imported: Int,
    val income: Int,
    val expense: Int,
    val zeros: Int,
    val duplicates: Int,
    val errors: Int,
    val accounts: Int,
    val parents: Int,
    val children: Int,
    val closed: Boolean
)

@Entity(
    tableName = "transactions_origin",
    indices = [Index("batchId")],
    foreignKeys = [
        ForeignKey(entity = TransactionEntity::class, parentColumns = ["id"], childColumns = ["id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = ImportBatch::class, parentColumns = ["id"], childColumns = ["batchId"])
    ]
)
data class TransactionOrigin(@PrimaryKey val id: Long, val batchId: Long)

@Entity(
    tableName = "accounts_origin",
    indices = [Index("batchId")],
    foreignKeys = [
        ForeignKey(entity = AccountEntity::class, parentColumns = ["id"], childColumns = ["id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = ImportBatch::class, parentColumns = ["id"], childColumns = ["batchId"])
    ]
)
data class AccountOrigin(@PrimaryKey val id: Long, val batchId: Long)

@Entity(
    tableName = "categories_origin",
    indices = [Index("batchId")],
    foreignKeys = [
        ForeignKey(entity = CategoryEntity::class, parentColumns = ["id"], childColumns = ["id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = ImportBatch::class, parentColumns = ["id"], childColumns = ["batchId"])
    ]
)
data class CategoryOrigin(@PrimaryKey val id: Long, val batchId: Long)

@Entity(tableName = "preferences")
data class Preferences(
    @PrimaryKey val id: Int = 1,
    val pattern: String = "yyyy-MM-dd HH:mm:ss",
    val frequency: String = "关闭",
    val retention: Int = 5
)
