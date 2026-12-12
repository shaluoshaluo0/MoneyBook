package com.personal.moneybook

import com.personal.moneybook.data.MoneyAmount
import com.personal.moneybook.data.MoneyCalculator
import com.personal.moneybook.data.DatePickerDate
import java.time.LocalDate
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class MoneyBookFoundationTest {
    @Test fun currencyMinorUnitsUseWholeIntegers() {
        assertEquals(12345L, MoneyAmount.parseMinor("123.45", "CNY"))
        assertEquals("123.45", MoneyAmount.format(12345L, "CNY"))
    }

    @Test fun rejectsExcessPrecisionAndInvalidAmounts() {
        assertThrows(ArithmeticException::class.java) { MoneyAmount.parseMinor("1.001", "CNY") }
        assertThrows(IllegalArgumentException::class.java) { MoneyAmount.parseMinor("-1", "CNY") }
        assertThrows(IllegalArgumentException::class.java) { MoneyAmount.parseMinor("0", "CNY") }
        assertEquals(123L, MoneyAmount.parseMinor("123", "JPY"))
        assertEquals(1234L, MoneyAmount.parseMinor("1.234", "KWD"))
        assertEquals(-125L, MoneyAmount.parseBalanceMinor("-1.25", "CNY"))
    }

    @Test fun calculatorUsesPrecedenceAndRoundsOnlyFinalCnyAmount() {
        assertEquals("7.00", MoneyCalculator.evaluate("1+2*3").toPlainString())
        assertEquals("0.67", MoneyCalculator.evaluate("2/3").toPlainString())
        assertEquals("0.02", MoneyCalculator.evaluate("0.1*0.2").toPlainString())
        assertThrows(IllegalArgumentException::class.java) { MoneyCalculator.evaluate("1/0") }
        assertThrows(IllegalArgumentException::class.java) { MoneyCalculator.evaluate("1..2+3") }
        assertThrows(IllegalArgumentException::class.java) { MoneyCalculator.evaluate("1+") }
    }

    @Test fun calculatorFormatsAndValidatesBeforeReturningToForm() {
        assertEquals("50.00", MoneyCalculator.amountText("50", "CNY"))
        assertEquals("5.00", MoneyCalculator.amountText("10/2", "CNY"))
        assertEquals("20.00", MoneyCalculator.amountText("10+5*2", "CNY"))
        assertEquals("0.30", MoneyCalculator.amountText("0.1+0.2", "CNY"))
        assertEquals("1.234", MoneyCalculator.amountText("1.234", "KWD"))
        assertEquals("50", MoneyCalculator.amountText("50", "JPY"))
        for (invalid in listOf("1/0", "1+", "1..2", "0", "1-2", "99999999999999999999")) {
            assertThrows(IllegalArgumentException::class.java) { MoneyCalculator.amountText(invalid, "CNY") }
        }
    }

    @Test fun datePickerRoundTripUsesCalendarDateInUtc() {
        val date = LocalDate.of(2026, 12, 13)
        assertEquals(date, DatePickerDate.fromMillis(DatePickerDate.toMillis(date)))
    }

    @Test fun pickerAndRoomAgreeAcrossTimeZonesAndCalendarBoundaries() {
        val original = TimeZone.getDefault()
        try {
            for (zone in listOf("America/Los_Angeles", "Asia/Shanghai", "Pacific/Kiritimati")) {
                TimeZone.setDefault(TimeZone.getTimeZone(zone))
                for (day in listOf(
                    LocalDate.ofEpochDay(-1), LocalDate.of(2024, 2, 29),
                    LocalDate.of(2024, 3, 10), LocalDate.of(2026, 12, 31)
                )) {
                    val utcMidnight = day.toEpochDay() * 86_400_000L
                    assertEquals(zone, utcMidnight, DatePickerDate.toMillis(day))
                    assertEquals(zone, day.toEpochDay(), DatePickerDate.fromMillis(utcMidnight).toEpochDay())
                }
            }
        } finally {
            TimeZone.setDefault(original)
        }
    }
}
