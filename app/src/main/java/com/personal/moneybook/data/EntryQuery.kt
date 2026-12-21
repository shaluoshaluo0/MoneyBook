package com.personal.moneybook.data

import java.math.BigDecimal

data class EntryQuery(
    val text: String = "", val kind: String? = null, val category: Long? = null,
    val account: Long? = null, val min: BigDecimal? = null, val max: BigDecimal? = null,
    val period: ScopeFilter? = null
) {
    fun filter(rows: List<TransactionRow>, categories: Map<Long, CategoryEntity>): List<TransactionRow> {
        val keyword = text.trim()
        val days = period?.let { it.start.toEpochDay()..it.end.toEpochDay() }
        return rows.filter { row ->
            val parent = categories[row.categoryId]?.parentId
            (kind == null || kind == row.kind) &&
                (account == null || account == row.accountId) &&
                (category == null || category == row.categoryId || category == parent) &&
                (days == null || row.occurredAtEpochDay in days) &&
                ((min == null && max == null) || run {
                    val amount = BigDecimal.valueOf(row.amountMinor, MoneyAmount.scale(row.currencyCode))
                    (min == null || amount >= min) && (max == null || amount <= max)
                }) &&
                (keyword.isEmpty() || row.note.contains(keyword,true) || row.accountName.contains(keyword,true) ||
                    row.categoryName?.contains(keyword,true) == true || categories[parent]?.name?.contains(keyword,true) == true)
        }
    }
}
