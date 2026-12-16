package com.personal.moneybook.data

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class EntryQueryTest {
    private val day = LocalDate.of(2026, 12, 16)
    private val categories = listOf(
        CategoryEntity(1,"餐饮","expense"),CategoryEntity(2,"午餐","expense",1)
    ).associateBy { it.id }
    private val bill = TransactionRow(1,"expense",3210,"CNY",1,2,day.toEpochDay(),"工作日","现金","午餐",0)
    private val rows = listOf(bill,bill.copy(id=2,currencyCode="JPY"))

    @Test fun combineCategoryCurrencyDateAndAmount() {
        val query = EntryQuery(text="餐饮",category=1,max=33.toBigDecimal(),period=ScopeFilter.month(day))
        assertEquals(listOf(bill),query.filter(rows,categories))
        assertTrue(query.copy(kind="income").filter(rows,categories).isEmpty())
        assertTrue(query.copy(period=ScopeFilter.month(day.plusMonths(1))).filter(rows,categories).isEmpty())
        assertEquals(2,totals(EntryQuery(text="现金").filter(rows,categories)).size)
        assertEquals(rows,EntryQuery(text="工作日",account=1).filter(rows,categories))
    }
}
