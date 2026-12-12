package com.personal.moneybook.data

import androidx.room.withTransaction
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

data class TransactionDraft(
    val id: Long? = null,
    val kind: String,
    val amountMinor: Long,
    val accountId: Long,
    val toAccountId: Long? = null,
    val categoryId: Long? = null,
    val date: LocalDate,
    val note: String = "",
    val secondOfDay: Int? = null
)

class LedgerRepository(private val database: MoneyBookDatabase) {
    private val ledgers = database.ledgerDao()
    private val accounts = database.accountDao()
    private val categories = database.categoryDao()
    private val transactions = database.transactionDao()

    suspend fun initialize(): Long = database.withTransaction {
        val ledger = ledgers.firstActive() ?: LedgerEntity(name = "我的账本").let { it.copy(id = ledgers.insert(it)) }
        if (categories.getAll().isEmpty()) {
            defaultCategories.forEachIndexed { index, (kind, name) ->
                categories.insert(CategoryEntity(name = name, kind = kind, sortOrder = index))
            }
        }
        ledger.id
    }

    fun observeAccounts(ledgerId: Long): Flow<List<AccountEntity>> = accounts.observeAllByLedger(ledgerId)
    fun observeBalances(ledgerId: Long): Flow<List<AccountBalance>> = accounts.observeBalances(ledgerId)
    fun observeCategories(): Flow<List<CategoryEntity>> = categories.observeAll()
    fun observeTransactions(ledgerId: Long): Flow<List<TransactionRow>> = transactions.observeRowsByLedger(ledgerId)

    suspend fun saveAccount(id: Long?, name: String, currencyCode: String, openingBalanceMinor: Long): Unit = database.withTransaction {
        val normalizedName = name.trim()
        require(normalizedName.isNotEmpty()) { "请输入账户名称" }
        val currency = currencyCode.trim().uppercase()
        MoneyAmount.scale(currency)
        if (id == null) {
            val ledgerId = ledgers.firstActive()?.id ?: error("账本尚未初始化")
            accounts.insert(AccountEntity(ledgerId = ledgerId, name = normalizedName, currencyCode = currency, openingBalanceMinor = openingBalanceMinor))
        } else {
            val existing = accounts.getById(id) ?: error("账户不存在")
            require(existing.currencyCode == currency || transactions.countByAccount(id) == 0) { "已有账单的账户不能修改币种" }
            accounts.update(existing.copy(name = normalizedName, currencyCode = currency, openingBalanceMinor = openingBalanceMinor))
        }
        Unit
    }

    suspend fun archiveAccount(id: Long) = database.withTransaction {
        val account = accounts.getById(id) ?: error("账户不存在")
        accounts.setArchived(account.id, true)
    }

    suspend fun saveCategory(id: Long?, name: String, kind: String, parentId: Long? = null,
                             icon: String? = null, color: Long? = null): Unit = database.withTransaction {
        require(kind == CategoryKind.INCOME || kind == CategoryKind.EXPENSE) { "分类类型无效" }
        val normalizedName = name.trim()
        require(normalizedName.isNotEmpty()) { "请输入分类名称" }
        val existing = id?.let { categories.getById(it) ?: error("分类不存在") }
        val parent = parentId?.let { categories.getById(it) ?: error("父分类不存在") }
        require(parent == null || (parent.kind == kind && parent.parentId == null && (parent.isActive || existing?.parentId == parent.id))) {
            "二级分类必须属于同类型的启用一级分类"
        }
        if (id == null) {
            categories.insert(CategoryEntity(name = normalizedName, kind = kind, parentId = parentId,
                icon = icon ?: "category", colorArgb = color ?: 0xFF607D8B))
        } else {
            checkNotNull(existing)
            require(existing.kind == kind) { "分类类型不可更改" }
            require(parentId != id) { "分类不能作为自己的父分类" }
            require(existing.parentId == null || parentId == null || existing.parentId == parentId) { "分类最多两级" }
            require(parentId == null || categories.countChildren(id) == 0) { "已有子分类的分类不能成为子分类" }
            categories.update(existing.copy(name = normalizedName, parentId = parentId,
                icon = icon ?: existing.icon, colorArgb = color ?: existing.colorArgb))
        }
        Unit
    }

    suspend fun setCategoryActive(id: Long, active: Boolean) = database.withTransaction {
        val category = categories.getById(id) ?: error("分类不存在")
        if (active && category.parentId != null) {
            val parent = categories.getById(category.parentId) ?: error("父分类不存在")
            require(parent.isActive) { "请先启用一级分类" }
        }
        categories.update(category.copy(isActive = active))
        if (!active && category.parentId == null) {
            categories.getAll().filter { it.parentId == id && it.isActive }.forEach {
                categories.update(it.copy(isActive = false))
            }
        }
    }

    suspend fun deleteCategory(id: Long) = database.withTransaction {
        val category = categories.getById(id) ?: error("分类不存在")
        require(categories.countTransactions(id) == 0) { "已有账单引用此分类，不能删除" }
        require(categories.countChildren(id) == 0) { "请先删除或移动子分类" }
        require(categories.deleteById(id) == 1) { "分类不存在" }
    }

    suspend fun saveTransaction(ledgerId: Long, draft: TransactionDraft): Long = database.withTransaction {
        require(draft.amountMinor > 0) { "金额必须大于 0" }
        require(draft.secondOfDay == null || draft.secondOfDay in 0..86399) { "时间无效" }
        val previous = draft.id?.let { transactions.getById(it) ?: error("账单不存在") }
        require(previous == null || previous.ledgerId == ledgerId) { "账单不属于当前账本" }
        val source = accounts.getById(draft.accountId) ?: error("请选择有效账户")
        require((!source.isArchived || previous?.accountId == source.id) && source.ledgerId == ledgerId) { "所选账户不可用" }
        val destination = if (draft.kind == TransactionKind.TRANSFER) {
            val targetId = draft.toAccountId ?: error("请选择转入账户")
            require(targetId != source.id) { "转出和转入账户不能相同" }
            val target = accounts.getById(targetId) ?: error("转入账户不存在")
            require((!target.isArchived || previous?.toAccountId == target.id) && target.ledgerId == ledgerId) { "转入账户不可用" }
            require(target.currencyCode == source.currencyCode) { "转账双方币种必须一致" }
            target
        } else {
            null
        }
        val categoryId = if (draft.kind == TransactionKind.INCOME || draft.kind == TransactionKind.EXPENSE) {
            val categoryId = draft.categoryId ?: error("请选择分类")
            val category = categories.getById(categoryId) ?: error("分类不存在")
            if (category.parentId == null && previous?.categoryId != category.id) {
                require(categories.getAll().none { it.parentId == category.id && it.isActive }) { "请选择二级分类" }
            }
            val parentActive = category.parentId?.let { categories.getById(it)?.isActive == true } ?: true
            require(category.kind == draft.kind && ((category.isActive && parentActive) || previous?.categoryId == category.id)) { "所选分类不可用" }
            category.id
        } else {
            require(draft.kind == TransactionKind.TRANSFER) { "账单类型无效" }
            require(draft.categoryId == null) { "转账不能关联收支分类" }
            null
        }
        require(draft.kind != TransactionKind.TRANSFER || destination != null) { "转账账户无效" }
        val entity = TransactionEntity(
            id = draft.id ?: 0,
            ledgerId = ledgerId,
            kind = draft.kind,
            amountMinor = draft.amountMinor,
            currencyCode = source.currencyCode,
            accountId = source.id,
            toAccountId = destination?.id,
            categoryId = categoryId,
            occurredAtEpochDay = draft.date.toEpochDay(),
            note = draft.note.trim(),
            secondOfDay = draft.secondOfDay ?: previous?.secondOfDay
        )
        if (draft.id == null) transactions.insert(entity) else {
            transactions.update(entity)
            draft.id
        }
    }

    suspend fun deleteTransaction(id: Long) = database.withTransaction {
        require(transactions.deleteById(id) == 1) { "账单不存在或已删除" }
    }

    companion object {
        private val defaultCategories = listOf(
            CategoryKind.EXPENSE to "餐饮",
            CategoryKind.EXPENSE to "交通",
            CategoryKind.EXPENSE to "购物",
            CategoryKind.EXPENSE to "居家",
            CategoryKind.EXPENSE to "医疗",
            CategoryKind.EXPENSE to "娱乐",
            CategoryKind.EXPENSE to "其他支出",
            CategoryKind.INCOME to "工资",
            CategoryKind.INCOME to "奖金",
            CategoryKind.INCOME to "兼职",
            CategoryKind.INCOME to "其他收入"
        )
    }
}
