package com.personal.moneybook.data

import java.math.BigDecimal
import java.math.BigInteger
import java.time.YearMonth

data class Totals(val currency: String, val income: BigInteger, val expense: BigInteger) {
    val net get() = income - expense
    fun format(value: BigInteger) = BigDecimal(value, MoneyAmount.scale(currency)).toPlainString()
}

fun totals(rows: List<TransactionRow>): List<Totals> {
    val groups = rows.groupBy { it.currencyCode }
    if (groups.isEmpty()) return listOf(Totals("CNY", BigInteger.ZERO, BigInteger.ZERO))
    return groups.map { (code, entries) ->
        fun sum(kind: String) = entries.sumOf {
            if (it.kind == kind) it.amountMinor.toBigInteger() else BigInteger.ZERO
        }
        Totals(code, sum(TransactionKind.INCOME), sum(TransactionKind.EXPENSE))
    }
}

// 账务日期按本地日历保存，不随时区变化重新解释历史日期。null 表示全部。
fun entriesFor(rows: List<TransactionRow>, month: YearMonth?): List<TransactionRow> {
    if (month == null) return rows
    val start = month.atDay(1).toEpochDay()
    val end = month.plusMonths(1).atDay(1).toEpochDay()
    return rows.filter { it.occurredAtEpochDay in start until end }
}
