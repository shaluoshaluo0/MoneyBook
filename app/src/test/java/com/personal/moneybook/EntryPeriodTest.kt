package com.personal.moneybook

import com.personal.moneybook.data.*
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.*
import org.junit.Test

class EntryPeriodTest {
    private fun row(day: String, kind: String = "income", amount: Long = 100, currency: String = "CNY") =
        TransactionRow(1, kind, amount, currency, 1, null, null, LocalDate.parse(day).toEpochDay(), "", "现金", null, null, 0)

    @Test fun leapMonthHalfOpenAndEmpty() {
        val feb = YearMonth.of(2024, 2)
        val rows = listOf(row("2024-01-31"), row("2024-02-01"), row("2024-02-29").copy(secondOfDay = 86399), row("2024-03-01"))
        assertEquals(rows.subList(1, 3), entriesFor(rows, feb))
        assertEquals(rows, entriesFor(rows, null))
        assertEquals("0.00", totals(entriesFor(rows, feb.plusMonths(2))).single().run { format(net) })
    }

    @Test fun yearChange() {
        val dec = YearMonth.of(2026, 12)
        val rows = listOf(row("2026-12-31"), row("2027-01-01"))
        assertEquals(rows.last(), entriesFor(rows, dec.plusMonths(1)).single())
        assertEquals(rows.first(), entriesFor(rows, YearMonth.of(2027, 1).minusMonths(1)).single())
    }

    @Test fun separateCurrenciesExcludeTransfers() {
        val day = "2026-12-13"
        val sums = totals(listOf(row(day), row(day, "expense", 75), row(day, "transfer", 300),
            row(day, "expense", 51, "JPY")))
        assertEquals(listOf("1.00", "0.75", "0.25"), sums.first().run { listOf(income, expense, net).map(::format) })
        assertEquals("-51", sums.last().run { format(net) })
    }

    @Test fun sumsDoNotWrap() {
        val row = row("2026-01-01", amount = Long.MAX_VALUE)
        assertEquals("184467440737095516.14", totals(listOf(row, row)).single().run { format(net) })
    }

    @Test fun iconKeysAndDefaults() {
        assertEquals(100, glyphs.distinctBy { it.key }.size)
        assertEquals(12, palette.distinct().size)
        assertEquals("tools-kitchen", resolvedGlyph("category", "餐饮").key)
        assertEquals("tag", resolvedGlyph("invalid", "自定义").key)
        assertEquals("coffee", resolvedGlyph("coffee", "自定义").key)
    }
}
