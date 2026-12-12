package com.personal.moneybook

import com.personal.moneybook.data.MoneyAmount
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
}
