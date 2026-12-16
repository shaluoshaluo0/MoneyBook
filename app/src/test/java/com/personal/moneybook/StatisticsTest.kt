package com.personal.moneybook

import com.personal.moneybook.data.*
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class StatisticsTest {
    @Test fun tinySharesStayVisible() {
        val total = 100000.toBigDecimal()
        assertEquals("0.00%", 0.toBigDecimal().share(total))
        assertEquals("<0.01%", 1.toBigDecimal().share(total))
        assertEquals("<0.01%", 9.toBigDecimal().share(total))
        assertEquals("0.01%", 10.toBigDecimal().share(total))
    }

    private val day = LocalDate.of(2024, 2, 29)
    private val cats = listOf(CategoryEntity(1,"餐","expense"), CategoryEntity(2,"早","expense",1,isActive=false),
        CategoryEntity(3,"晚","expense",1), CategoryEntity(4,"薪","income"))
    private fun row(date: LocalDate, id: Long, amount: Long, kind: String = "expense") =
        TransactionRow(1,kind,amount,"CNY",1,id,date.toEpochDay(),"","",null,86399)

    @Test fun parentMonthsIncludeDirectAndChildrenOnce() {
        val report = Statistics(ScopeFilter.year(day).copy(account=1),cats,listOf(
            row(day,1,100),row(day,2,300),row(day.withMonth(12),3,500),
            row(day,2,7).copy(currencyCode="USD"),row(day,2,8).copy(accountId=2),
            row(day.minusYears(1),1,99),row(day,4,90,"income")))
        val bars = report.parentMonths("expense",1)
        assertEquals((1..12).toList(),bars.map { it.period })
        assertEquals("4.00",bars[1].first.display("CNY"))
        assertEquals("5.00",bars.last().first.display("CNY"))
        assertEquals(10,bars.count { it.first.signum()==0 })
        assertEquals(report.ranks("expense").single().amount,bars.sumOf { it.first })
        assertEquals("0.90",report.parentMonths("income",4)[1].first.display("CNY"))
    }

    @Test fun calendar() {
        for (date in listOf(LocalDate.now(),day,day.minusYears(1),day.plusMonths(2),day.minusMonths(1))) {
            val bars = Statistics(ScopeFilter.month(date),cats,emptyList()).bars()
            assertEquals(date.lengthOfMonth(),bars.size)
            assertTrue(bars.all { it.first.signum()==0 })
        }
        assertEquals(2023,ScopeFilter.month(day.withMonth(1).minusMonths(1)).start.year)
        assertThrows(IllegalArgumentException::class.java) { ScopeFilter(PeriodMode.CUSTOM,day,day.minusDays(1)) }
    }

    @Test fun filtersAndRanks() {
        val rows = listOf(row(day,1,100),row(day,2,300),row(day,4,501,"income"),
            row(day,2,7).copy(currencyCode="USD"),row(day,2,8).copy(accountId=2),row(day.plusDays(1),2,9))
        val report = Statistics(ScopeFilter(PeriodMode.CUSTOM,day,day,account=1),cats,rows)
        assertEquals("1.01",report.balance.display("CNY"))
        assertEquals("4.00",report.ranks("expense").single().amount.display("CNY"))
        assertEquals(listOf("75.00%","25.00%","0.00%"),report.ranks("expense",1).map { it.amount.share(report.expense) })
        assertEquals("未细分",report.ranks("expense",1)[1].category.name)
        assertEquals(1,report.details("expense",1,1).size)
        assertEquals("0.00%",0.toBigDecimal().share(0.toBigDecimal()))
        assertTrue(report.bars().isEmpty())
    }

    @Test fun periodsAndPrecision() {
        val end = day.plusYears(2)
        val rows = listOf(row(day,2,120), row(end,2,1),row(day.minusDays(1),2,1),row(end.plusDays(1),2,1))
        val report = Statistics(ScopeFilter(PeriodMode.CUSTOM,day,end),cats,rows)
        assertEquals(listOf("120","0","1"),report.bars(2).map { it.first.toPlainString() })
        assertEquals("40",report.average(report.expense).toPlainString())
        val year = Statistics(ScopeFilter.year(day),cats,rows)
        assertEquals(12,year.bars().size)
        assertEquals("121",year.bars(2)[1].first.toPlainString())
        assertEquals("10",year.average(year.expense).toPlainString())
        assertEquals("184467440737095516.14",Statistics(ScopeFilter.month(day),cats,List(2){row(day,2,Long.MAX_VALUE)}).expense.display("CNY"))
    }
    @Test fun crossMonthAndLargeLedger() {
        val last = day.plusDays(1)
        val rows = List(50000) { row(if (it % 2 == 0) day else last,2,1).copy(id = it.toLong()) }
        val before = System.nanoTime()
        val stats = Statistics(ScopeFilter(PeriodMode.CUSTOM,day,last),cats,rows)
        assertEquals("500.00",stats.expense.display("CNY"))
        assertEquals(50000,stats.details("expense",1,2,2024).size)
        assertEquals(stats.expense,stats.bars(2).single().first)
        println("五万条合成账单统计耗时毫秒=" + (System.nanoTime()-before)/1000000)
        val february = Statistics(ScopeFilter.month(day),cats,rows)
        assertEquals("250.00",february.trend.last().second!!.display("CNY"))
        assertEquals(25000,february.details("expense",1,null).size)
    }
}
