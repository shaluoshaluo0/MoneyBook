package com.personal.moneybook.data

import java.math.BigDecimal
import java.math.BigInteger
import java.time.YearMonth

data class Totals(val currency: String, val income: BigInteger, val expense: BigInteger) {
    val net get() = income - expense
    fun format(value: BigInteger) = BigDecimal(value, MoneyAmount.scale(currency)).toPlainString()
}

// 常见金额用 Long 精确累加，任何一次加法溢出即切换至任意精度。
private class ExactTotal {
    private var minor = 0L
    private var large: BigInteger? = null

    fun add(value: Long) {
        val previous = large
        if (previous != null) {
            large = previous + value.toBigInteger()
            return
        }
        try {
            minor = Math.addExact(minor, value)
        } catch (_: ArithmeticException) {
            large = minor.toBigInteger() + value.toBigInteger()
        }
    }

    fun value(): BigInteger = large ?: minor.toBigInteger()
}

// 仅对仓库提供的有序不可变快照复用连续区间。普通列表仍保留首次出现顺序。
internal fun dayGroups(rows: List<TransactionRow>): Map<Long, List<TransactionRow>> {
    if (rows !is SortedBills) return rows.groupBy { it.occurredAtEpochDay }
    val result = linkedMapOf<Long, List<TransactionRow>>()
    var start = 0
    while (start < rows.size) {
        val day = rows[start].occurredAtEpochDay
        var end = start + 1
        while (end < rows.size && rows[end].occurredAtEpochDay == day) end++
        result[day] = rows.subList(start, end)
        start = end
    }
    return result
}

fun totals(rows: List<TransactionRow>): List<Totals> {
    if (rows.isEmpty()) return listOf(Totals("CNY", BigInteger.ZERO, BigInteger.ZERO))
    val amounts = linkedMapOf<String, Array<ExactTotal>>()
    for (row in rows) {
        val pair = amounts.getOrPut(row.currencyCode) { arrayOf(ExactTotal(), ExactTotal()) }
        when (row.kind) {
            TransactionKind.INCOME -> pair[0].add(row.amountMinor)
            TransactionKind.EXPENSE -> pair[1].add(row.amountMinor)
        }
    }
    return amounts.map { (code, pair) -> Totals(code, pair[0].value(), pair[1].value()) }
}

// 账务日期按本地日历保存，不随时区变化重新解释历史日期。null 表示全部。
fun entriesFor(rows: List<TransactionRow>, month: YearMonth?): List<TransactionRow> {
    if (month == null) return rows
    val start = month.atDay(1).toEpochDay()
    val end = month.plusMonths(1).atDay(1).toEpochDay()
    return rows.within(start until end)
}
