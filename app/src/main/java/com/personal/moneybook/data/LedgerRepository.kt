package com.personal.moneybook.data

import androidx.room.withTransaction
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.Dispatchers

data class TransactionDraft(
    val id: Long? = null,
    val kind: String,
    val amountMinor: Long,
    val accountId: Long,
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
    fun observeTransactions(ledgerId: Long): Flow<List<TransactionRow>> =
        // 避免大结果集跨 CursorWindow 时多次执行联表排序。空时间排在当天最后。
        transactions.observeUnsortedRows(ledgerId).map { rows ->
            rows.sortedWith(compareByDescending<TransactionRow> { it.occurredAtEpochDay }
                .thenByDescending { it.secondOfDay }.thenByDescending { it.id })
        }.flowOn(Dispatchers.Default)

    // SQLite 的整数加法越界会提升为 REAL，必须在事务提交前检查整数净额和余额。
    internal suspend fun checkBalance(accountId: Long) {
        val account = accounts.getById(accountId) ?: error("账户不存在")
        try {
            Math.addExact(account.openingBalanceMinor, database.recurringDao().net(accountId))
        } catch (_: ArithmeticException) {
            error("账户余额超出可表示范围")
        } catch (e: android.database.sqlite.SQLiteException) {
            if (e.message?.contains("integer overflow", ignoreCase = true) != true) throw e
            error("账户收支净额超出可表示范围")
        }
    }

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
            require(existing.currencyCode == currency || (transactions.countByAccount(id) == 0 && database.recurringDao().all().none { it.accountId == id })) { "已有账单的账户不能修改币种" }
            accounts.update(existing.copy(name = normalizedName, currencyCode = currency, openingBalanceMinor = openingBalanceMinor))
            checkBalance(id)
        }
        Unit
    }

    suspend fun deleteAccount(id: Long) = database.withTransaction {
        val account = accounts.getById(id) ?: error("账户不存在")
        require(database.recurringDao().all().none { it.accountId == id }) { "请先处理关联的周期账单" }
        require(transactions.countByAccount(id) == 0) { "请先处理该账户的全部收支记录" }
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
        require(parent == null || parent.isActive || existing?.parentId == parent.id) { "所属一级分类已停用" }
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
        require(database.recurringDao().all().none { it.categoryId == id }) { "请先处理关联的周期账单" }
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
        require(draft.kind == TransactionKind.INCOME || draft.kind == TransactionKind.EXPENSE) { "账单类型无效" }
        val categoryId = draft.categoryId ?: error("请选择分类")
        val category = categories.getById(categoryId) ?: error("分类不存在")
        require(category.kind == draft.kind) { "所选分类不可用" }
        val entity = TransactionEntity(
            id = draft.id ?: 0,
            ledgerId = ledgerId,
            kind = draft.kind,
            amountMinor = draft.amountMinor,
            currencyCode = source.currencyCode,
            accountId = source.id,
            categoryId = categoryId,
            occurredAtEpochDay = draft.date.toEpochDay(),
            note = draft.note.trim(),
            secondOfDay = draft.secondOfDay ?: previous?.secondOfDay
        )
        val savedId = if (draft.id == null) transactions.insert(entity) else {
            transactions.update(entity)
            draft.id
        }
        checkBalance(source.id)
        if (previous != null && previous.accountId != source.id) checkBalance(previous.accountId)
        savedId
    }

    suspend fun deleteTransaction(id: Long) = database.withTransaction {
        val row = requireNotNull(transactions.getById(id)) { "账单不存在或已删除" }
        require(transactions.deleteById(id) == 1) { "账单不存在或已删除" }
        checkBalance(row.accountId)
    }

    suspend fun deleteSelected(ledger: Long, ids: Set<Long>) = database.withTransaction {
        require(ids.isNotEmpty())
        val affected = mutableSetOf<Long>()
        // 为旧版 SQLite 的绑定参数上限留出余量，任一批次不匹配即回滚整笔事务。
        for (chunk in ids.chunked(800)) {
            affected.addAll(transactions.affectedAccounts(ledger, chunk))
            require(transactions.deleteBatch(ledger, chunk) == chunk.size) { "账单已变化，请重新选择" }
        }
        for (account in affected) checkBalance(account)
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
