package com.personal.moneybook.data

import androidx.room.withTransaction

data class Removal(
    val before: Snapshot, val batches: Set<Long>, val bills: List<Long>,
    val wallets: List<Long>, val children: List<Long>, val parents: List<Long>,
    val protectedAccounts: Int, val protectedCategories: Int
) {
    fun report() = "导入账单 "+bills.size+" 笔，账户 "+wallets.size+" 个，一级分类 "+parents.size+
        " 个，二级分类 "+children.size+" 个。\n因余额或引用保留账户 $protectedAccounts 个，因账单或下级分类保留分类 $protectedCategories 个。"
}

fun Snapshot.removal(batch: Long?): Removal {
    val target = batches.filter { !it.closed && (batch == null || it.id == batch) }.map { it.id }.toSet()
    val ids = sources.filter { it.batchId in target }.map { it.id }.toSet()
    val remaining = bills.filterNot { it.id in ids }
    val usedAccounts = remaining.mapTo(hashSetOf()) { it.accountId }
    val usedCats = remaining.mapTo(hashSetOf()) { it.categoryId }
    recurring.forEach { usedAccounts.add(it.accountId); usedCats.add(it.categoryId) }
    val closed = batches.filter { it.closed }.map { it.id }.toSet()
    val candidates = wallets.filter { it.batchId in target || it.batchId in closed }.map { it.id }.toSet()
    val imported = labels.filter { it.batchId in target || it.batchId in closed }.map { it.id }.toSet()
    val empty = accounts.filter { it.id in candidates && it.id !in usedAccounts && it.openingBalanceMinor == 0L }.map { it.id }
    val free = categories.filter { it.id in imported && it.id !in usedCats }
    val children = free.filter { it.parentId != null }.map { it.id }.toSet()
    val keptParents = categories.filterNot { it.id in children }.mapNotNull { it.parentId }.toSet()
    val parents = free.filter { it.parentId == null && it.id !in keptParents }.map { it.id }
    return Removal(this,target,ids.toList(),empty,children.toList(),parents,
        candidates.size-empty.size,imported.size-children.size-parents.size)
}

suspend fun Exchange.remove(plan: Removal) = db.withTransaction {
    val current = snapshot()
    require(current == plan.before) { "数据已变化，请重新确认" }
    val checked = current.removal(plan.batches.singleOrNull())
    require(checked == plan) { "删除范围已变化，请重新确认" }
    val dao = db.exchangeDao()
    for (chunk in plan.bills.chunked(500)) check(dao.remove(chunk) == chunk.size)
    val removed = plan.bills.toHashSet()
    val affected = current.bills.asSequence().filter { it.id in removed }.map { it.accountId }.toSet()
    val repo = LedgerRepository(db)
    for (id in affected) repo.checkBalance(id)
    for (id in plan.children + plan.parents) {
        check(db.categoryDao().countTransactions(id) == 0 && db.categoryDao().countChildren(id) == 0)
        check(db.categoryDao().deleteById(id) == 1)
    }
    for (id in plan.wallets) {
        check(db.transactionDao().countByAccount(id) == 0 && db.accountDao().deleteEmpty(id) == 1)
    }
    for (chunk in plan.batches.chunked(500)) dao.close(chunk)
}
