package com.personal.moneybook.data

import java.math.BigDecimal
import java.math.BigInteger
import java.time.YearMonth

data class Totals(val currency: String, val income: BigInteger, val expense: BigInteger) {
    val net get() = income - expense
    fun format(value: BigInteger) = BigDecimal(value, MoneyAmount.scale(currency)).toPlainString()
}

fun totals(rows: List<TransactionRow>): List<Totals> {
    if (rows.isEmpty()) return listOf(Totals("CNY", BigInteger.ZERO, BigInteger.ZERO))
    val amounts = linkedMapOf<String, Array<BigInteger>>()
    for (row in rows) {
        val pair = amounts.getOrPut(row.currencyCode) { arrayOf(BigInteger.ZERO, BigInteger.ZERO) }
        when (row.kind) {
            TransactionKind.INCOME -> pair[0] += row.amountMinor.toBigInteger()
            TransactionKind.EXPENSE -> pair[1] += row.amountMinor.toBigInteger()
        }
    }
    return amounts.map { (code, pair) -> Totals(code, pair[0], pair[1]) }
}

// 账务日期按本地日历保存，不随时区变化重新解释历史日期。null 表示全部。
fun entriesFor(rows: List<TransactionRow>, month: YearMonth?): List<TransactionRow> {
    if (month == null) return rows
    val start = month.atDay(1).toEpochDay()
    val end = month.plusMonths(1).atDay(1).toEpochDay()
    return rows.filter { it.occurredAtEpochDay in start until end }
}
