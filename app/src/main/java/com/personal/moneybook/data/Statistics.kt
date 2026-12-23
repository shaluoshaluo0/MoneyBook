package com.personal.moneybook.data

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

enum class PeriodMode(val title: String) { MONTH("月度"), YEAR("年度"), CUSTOM("自定义") }

data class ScopeFilter(
    val mode: PeriodMode, val start: LocalDate, val end: LocalDate,
    val currency: String = "CNY", val account: Long? = null
) {
    init { require(start <= end) }
    companion object {
        fun month(day: LocalDate) = ScopeFilter(PeriodMode.MONTH, day.withDayOfMonth(1), day.withDayOfMonth(day.lengthOfMonth()))
        fun year(day: LocalDate) = ScopeFilter(PeriodMode.YEAR, day.withDayOfYear(1), day.withDayOfYear(day.lengthOfYear()))
    }
    val periods get() = when (mode) {
        PeriodMode.MONTH -> 1..start.lengthOfMonth()
        PeriodMode.YEAR -> 1..12
        PeriodMode.CUSTOM -> start.year..end.year
    }
    fun index(row: TransactionRow): Int {
        val day = LocalDate.ofEpochDay(row.occurredAtEpochDay)
        return when (mode) {
            PeriodMode.MONTH -> day.dayOfMonth
            PeriodMode.YEAR -> day.monthValue
            PeriodMode.CUSTOM -> day.year
        }
    }
}

fun BigDecimal.display(code: String) = movePointLeft(MoneyAmount.scale(code)).toPlainString()
fun BigDecimal.share(total: BigDecimal): String {
    if (total.signum() == 0) return "0.00%"
    if (signum() > 0 && movePointRight(4) < total) return "<0.01%"
    return movePointRight(2).divide(total, 2, RoundingMode.HALF_UP).toPlainString() + "%"
}

data class Rank(val category: CategoryEntity, val amount: BigDecimal)
data class Bar(val period: Int, val first: BigDecimal, val second: BigDecimal? = null)

class Statistics(val filter: ScopeFilter, categories: List<CategoryEntity>, source: List<TransactionRow>) {
    val byId = categories.associateBy { it.id }
    private val days = filter.start.toEpochDay()..filter.end.toEpochDay()
    private val rows = (if (source is SortedBills) source.range(days) else source).filter {
        it.occurredAtEpochDay in days && it.currencyCode == filter.currency &&
            (filter.account == null || filter.account == it.accountId)
    }
    private fun List<TransactionRow>.total() = sumOf { it.amountMinor.toBigDecimal() }
    private val kinds = rows.groupBy { it.kind }
    private val summary = totals(rows).single()
    val income = summary.income.toBigDecimal()
    val expense = summary.expense.toBigDecimal()
    val balance = income - expense
    private val amounts = rows.groupingBy { it.categoryId }.fold(BigDecimal.ZERO) { sum, row ->
        sum + row.amountMinor.toBigDecimal()
    }
    private val groups = categories.groupBy { it.parentId }
    // 随报表在后台生成，切换收支或返回根列表不再排序。
    private val rootRanks = listOf(TransactionKind.INCOME, TransactionKind.EXPENSE)
        .associateWith { buildRanks(it, null) }

    fun ranks(kind: String, parent: Long? = null): List<Rank> =
        if (parent == null) rootRanks[kind] ?: buildRanks(kind, null) else buildRanks(kind, parent)

    private fun buildRanks(kind: String, parent: Long?): List<Rank> {
        val list = groups[parent].orEmpty().filter { it.kind == kind }.toMutableList()
        if (parent != null && (parent in amounts || list.isEmpty())) {
            byId[parent]?.let { list.add(it.copy(name = "未细分")) }
        }
        return list.map { category ->
            val direct = amounts[category.id] ?: BigDecimal.ZERO
            Rank(category, if (parent != null) direct else direct + groups[category.id].orEmpty()
                .sumOf { amounts[it.id] ?: BigDecimal.ZERO })
        }.sortedWith(compareByDescending<Rank> { it.amount }.thenBy { it.category.sortOrder }.thenBy { it.category.id })
    }
    fun details(kind: String, parent: Long, leaf: Long?, period: Int? = null) =
        kinds[kind].orEmpty().filter {
            (if (leaf != null) it.categoryId == leaf else it.categoryId == parent || byId[it.categoryId]?.parentId == parent) &&
                (period == null || filter.index(it) == period)
        }
    fun parentMonths(kind: String, parent: Long): List<Bar> {
        require(filter.mode == PeriodMode.YEAR)
        val months = details(kind,parent,null).groupBy(filter::index)
        return filter.periods.map { Bar(it,months[it].orEmpty().total()) }
    }

    fun bars(leaf: Long? = null): List<Bar> {
        if (leaf == null && filter.mode == PeriodMode.CUSTOM) return emptyList()
        val periods = filter.periods
        val first = Array(periods.count()) { BigDecimal.ZERO }
        val second = Array(first.size) { BigDecimal.ZERO }
        var lastDay = Long.MIN_VALUE
        var slot = -1
        for (row in rows) {
            if (leaf != null && row.categoryId != leaf) continue
            if (row.occurredAtEpochDay != lastDay) {
                slot = filter.index(row) - periods.first
                lastDay = row.occurredAtEpochDay
            }
            if (slot !in first.indices) continue
            val column = when {
                leaf != null || row.kind == TransactionKind.INCOME -> first
                row.kind == TransactionKind.EXPENSE -> second
                else -> continue
            }
            column[slot] += row.amountMinor.toBigDecimal()
        }
        return periods.map { index ->
            val i = index - periods.first
            Bar(index, first[i], if (leaf == null) second[i] else null)
        }
    }
    val trend = bars()
    fun average(amount: BigDecimal) = amount.divide(filter.periods.count().toBigDecimal(), 0, RoundingMode.HALF_UP)
}
