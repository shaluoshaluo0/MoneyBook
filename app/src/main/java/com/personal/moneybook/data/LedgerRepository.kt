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
        val existing = ledgers.firstActive()
        val ledger = existing ?: LedgerEntity(name = "我的账本").let { it.copy(id = ledgers.insert(it)) }
        if (existing == null && categories.getAll().isEmpty()) {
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

    suspend fun deleteAccount(id: Long) = database.withTransaction {
        val account = accounts.getById(id) ?: error("账户不存在")
        require(transactions.countByAccount(id) == 0) { "请先处理该账户的全部收支和转账记录" }
        // 没有任何流入或流出时，实际余额等于期初余额。
        require(account.openingBalanceMinor == 0L) { "请先处理账户余额" }
        check(accounts.deleteEmpty(id) == 1) { "账户已变化，请重试" }
    }

    suspend fun saveCategory(id: Long?, name: String, kind: String, parentId: Long? = null,
                             icon: String? = null, color: Long? = null, confirmedRows: Int = 0): Unit = database.withTransaction {
        require(kind == CategoryKind.INCOME || kind == CategoryKind.EXPENSE) { "分类类型无效" }
        val normalizedName = name.trim()
        require(normalizedName.isNotEmpty()) { "请输入分类名称" }
        val existing = id?.let { categories.getById(it) ?: error("分类不存在") }
        val parent = parentId?.let { categories.getById(it) ?: error("父分类不存在") }
        require(parent == null || (parent.kind == kind && parent.parentId == null)) {
            "请选择同类型的一级分类"
        }
        require(categories.countSiblings(kind, parentId, normalizedName, id ?: 0) == 0) {
            "同一层级已有同名分类，请修改名称"
        }
        if (id == null) {
            categories.insert(CategoryEntity(name = normalizedName, kind = kind, parentId = parentId,
                icon = icon ?: "category", colorArgb = color ?: 0xFF607D8B))
        } else {
            checkNotNull(existing)
            require(existing.kind == kind) { "分类类型不可更改" }
            require(parentId != id) { "分类不能作为自己的父分类" }
            if (parentId != existing.parentId) {
                require(categories.countTransactions(id) == confirmedRows) { "关联账单已变化，请重新确认移动" }
            }
            require(parentId == null || categories.countChildren(id) == 0) { "已有子分类的分类不能成为子分类" }
            categories.update(existing.copy(name = normalizedName, parentId = parentId,
                icon = icon ?: existing.icon, colorArgb = color ?: existing.colorArgb))
        }
        Unit
    }

    suspend fun deleteCategory(id: Long, targetId: Long? = null, confirmedRows: Int = 0) = database.withTransaction {
        val category = categories.getById(id) ?: error("分类不存在")
        require(categories.countChildren(id) == 0) { "请先移动或删除下属二级分类" }
        val count = categories.countTransactions(id)
        require(count == confirmedRows) { "关联账单已变化，请重新确认删除" }
        if (count > 0) {
            require(targetId != null && targetId != id) { "请选择其他目标分类" }
            val target = categories.getById(targetId) ?: error("目标分类不存在")
            require(target.kind == category.kind) { "只能迁移至同类型分类" }
            check(categories.reassign(id, targetId, category.kind) == count) { "账单迁移不完整" }
        }
        check(categories.countTransactions(id) == 0) { "仍有关联账单" }
        check(categories.deleteById(id) == 1) { "分类删除失败" }
    }

    suspend fun saveTransaction(ledgerId: Long, draft: TransactionDraft): Long = database.withTransaction {
        require(draft.amountMinor > 0) { "金额必须大于 0" }
        require(draft.secondOfDay == null || draft.secondOfDay in 0..86399) { "时间无效" }
        val previous = draft.id?.let { transactions.getById(it) ?: error("账单不存在") }
        require(previous == null || previous.ledgerId == ledgerId) { "账单不属于当前账本" }
        val source = accounts.getById(draft.accountId) ?: error("请选择有效账户")
        require(source.ledgerId == ledgerId) { "所选账户不可用" }
        val destination = if (draft.kind == TransactionKind.TRANSFER) {
            val targetId = draft.toAccountId ?: error("请选择转入账户")
            require(targetId != source.id) { "转出和转入账户不能相同" }
            val target = accounts.getById(targetId) ?: error("转入账户不存在")
            require(target.ledgerId == ledgerId) { "转入账户不可用" }
            require(target.currencyCode == source.currencyCode) { "转账双方币种必须一致" }
            target
        } else {
            null
        }
        val categoryId = if (draft.kind == TransactionKind.INCOME || draft.kind == TransactionKind.EXPENSE) {
            val categoryId = draft.categoryId ?: error("请选择分类")
            val category = categories.getById(categoryId) ?: error("分类不存在")
            require(category.kind == draft.kind) { "所选分类不可用" }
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
