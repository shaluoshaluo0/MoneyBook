package com.personal.moneybook.data

import java.math.BigDecimal

data class EntryQuery(
    val text: String = "", val kind: String? = null, val category: Long? = null,
    val account: Long? = null, val min: BigDecimal? = null, val max: BigDecimal? = null,
    val period: ScopeFilter? = null
) {
    fun filter(rows: List<TransactionRow>, categories: Map<Long, CategoryEntity>): List<TransactionRow> {
        val keyword = text.trim()
        return rows.filter { row ->
            val parent = categories[row.categoryId]?.parentId
            val amount = BigDecimal.valueOf(row.amountMinor, MoneyAmount.scale(row.currencyCode))
            (kind == null || kind == row.kind) &&
                (account == null || account == row.accountId) &&
                (category == null || category == row.categoryId || category == parent) &&
                (period == null || row.occurredAtEpochDay in period.start.toEpochDay()..period.end.toEpochDay()) &&
                (min == null || amount >= min) && (max == null || amount <= max) &&
                (keyword.isEmpty() || listOf(row.note,row.accountName,row.categoryName,categories[parent]?.name)
                    .any { it?.contains(keyword,ignoreCase = true) == true })
        }
    }
}
