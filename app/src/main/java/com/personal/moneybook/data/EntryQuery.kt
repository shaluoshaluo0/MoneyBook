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
        val scope = if (days == null) rows else rows.within(days)
        // 汉字和数字没有大小写变体。其他字符继续沿用原有的 Unicode 忽略大小写匹配。
        val ignoreCase = keyword.any { it !in '一'..'鿿' && it !in '0'..'9' }
        fun matches(value: String) = value.contains(keyword, ignoreCase)
        return scope.filter { row ->
            (kind == null || kind == row.kind) &&
                (account == null || account == row.accountId) &&
                (category == null || category == row.categoryId || category == categories[row.categoryId]?.parentId) &&
                ((min == null && max == null) || run {
                    val amount = BigDecimal.valueOf(row.amountMinor, MoneyAmount.scale(row.currencyCode))
                    (min == null || amount >= min) && (max == null || amount <= max)
                }) &&
                (keyword.isEmpty() || matches(row.note) || matches(row.accountName) ||
                    row.categoryName?.let(::matches) == true ||
                    categories[categories[row.categoryId]?.parentId]?.name?.let(::matches) == true)
        }
    }
}
