package com.personal.moneybook

import org.junit.Assert.assertEquals
import org.junit.Test

class MoneyBookFoundationTest {
    @Test fun currencyMinorUnitsUseWholeIntegers() {
        val cents = 12345L
        assertEquals("123.45", "%.2f".format(cents / 100.0))
    }
}
