package com.personal.moneybook

import com.personal.moneybook.data.BillFrequency
import com.personal.moneybook.data.BillSchedule
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BillScheduleTest {
    @Test fun shortMonthsDoNotShiftLaterBills() {
        val plan = BillSchedule(LocalDate.parse("2026-01-31"), BillFrequency.MONTHLY)
        assertEquals(
            listOf("2026-02-28", "2026-03-31", "2026-04-30", "2026-05-31"),
            plan.dueDates(1, LocalDate.parse("2026-05-31")).map { it.toString() }.toList()
        )
    }

    @Test fun leapDayReturnsInLeapYears() {
        val plan = BillSchedule(LocalDate.parse("2024-02-29"), BillFrequency.YEARLY)
        assertEquals(LocalDate.parse("2025-02-28"), plan.dateAt(1))
        assertEquals(LocalDate.parse("2028-02-29"), plan.dateAt(4))
    }

    @Test fun weeklyCatchUpResumesAtFirstUnpostedBill() {
        val start = LocalDate.parse("2026-12-26")
        val plan = BillSchedule(start, BillFrequency.WEEKLY)
        assertTrue(plan.dueDates(0, start.minusDays(1)).none())
        val today = start.plusWeeks(2)
        assertEquals(listOf(start, start.plusWeeks(1), today), plan.dueDates(0, today).toList())
        assertTrue(plan.dueDates(3, today).none())
    }
}
