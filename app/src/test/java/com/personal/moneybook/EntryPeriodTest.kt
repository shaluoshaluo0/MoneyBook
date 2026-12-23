package com.personal.moneybook

import com.personal.moneybook.data.*
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.*
import org.junit.Test

class EntryPeriodTest {
    private fun row(day: String, kind: String = "income", amount: Long = 100, currency: String = "CNY") =
        TransactionRow(1, kind, amount, currency, 1, null, LocalDate.parse(day).toEpochDay(), "", "现金", null, 0)

    @Test fun leapMonthHalfOpenAndEmpty() {
        val feb = YearMonth.of(2024, 2)
        val rows = listOf(row("2024-01-31"), row("2024-02-01"), row("2024-02-29").copy(secondOfDay = 86399), row("2024-03-01"))
        assertEquals(rows.subList(1, 3), entriesFor(rows, feb))
        assertEquals(rows, entriesFor(rows, null))
        assertEquals("0.00", totals(entriesFor(rows, feb.plusMonths(2))).single().run { format(net) })
    }

    @Test fun labelsKeepSignCurrencyAndPrecision() {
        assertEquals("-¥1,000.00", moneyLabel("-1000.00", "CNY"))
        assertEquals("JPY 123,456", moneyLabel("123456", "JPY"))
        assertEquals("KWD 0.001", moneyLabel("0.001", "KWD"))
        assertEquals("¥18,446,744,073,709,551,614.00", moneyLabel("18446744073709551614.00", "CNY"))
    }

    @Test fun combinedSearchKeepsParentAndPrecision() {
        val categories = listOf(CategoryEntity(1,"餐饮","expense"), CategoryEntity(2,"早餐","expense",1))
        val bill = row("2026-06-30", "expense", 1234, "KWD").copy(categoryId = 2)
        val query = EntryQuery(text = "餐饮", category = 1, min = "1.234".toBigDecimal(),
            max = "1.234".toBigDecimal(), period = ScopeFilter.month(LocalDate.of(2026,6,1)))
        assertEquals(listOf(bill), query.filter(listOf(bill, bill.copy(amountMinor = 1235),
            bill.copy(occurredAtEpochDay = bill.occurredAtEpochDay + 1)), categories.associateBy { it.id }))
    }

    @Test fun groupedTotalsAndOverflowRemainExact() {
        val a = row("2026-12-31", amount = Long.MAX_VALUE)
        val b = row("2026-12-30", "expense", Long.MAX_VALUE, "JPY")
        val rows = listOf(a,a,a,b,b,b)
        assertEquals(rows.groupBy { it.occurredAtEpochDay }, dayGroups(SortedBills(rows)))
        assertEquals(listOf(a,b,a).groupBy { it.occurredAtEpochDay }, dayGroups(listOf(a,b,a)))
        val values = totals(rows)
        val exact = Long.MAX_VALUE.toBigInteger() * 3.toBigInteger()
        assertEquals(exact, values[0].income)
        assertEquals(exact, values[1].expense)
        assertEquals(exact.toBigDecimal(), Statistics(ScopeFilter.year(LocalDate.of(2026,1,1)),emptyList(),rows).income)
    }

    @Test fun searchMatchesOriginalUnicodeRules() {
        val rows = listOf(row("2026-01-01").copy(note = "午饭A1"),row("2026-02-01").copy(note = "桔子Ｋ"))
        for (text in listOf("午饭", "饭a1", "现金", "ｋ", "1", "🍎", "")) {
            val expected = rows.filter { it.note.contains(text,true) || it.accountName.contains(text,true) }
            assertEquals(expected,EntryQuery(text).filter(rows,emptyMap()))
        }
    }

    @Test fun yearChange() {
        val dec = YearMonth.of(2026, 12)
        val rows = listOf(row("2026-12-31"), row("2027-01-01"))
        assertEquals(rows.last(), entriesFor(rows, dec.plusMonths(1)).single())
        assertEquals(rows.first(), entriesFor(rows, YearMonth.of(2027, 1).minusMonths(1)).single())
    }

    @Test fun separateCurrencies() {
        val day = "2026-12-13"
        val sums = totals(listOf(row(day), row(day, "expense", 75),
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
