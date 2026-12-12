package com.personal.moneybook.data

import java.math.BigDecimal
import java.math.RoundingMode

object MoneyAmount {
    fun scale(currencyCode: String): Int = when (currencyCode.uppercase()) {
        "JPY", "KRW" -> 0
        "KWD", "BHD" -> 3
        "CNY", "USD", "EUR", "GBP", "CAD", "AUD" -> 2
        else -> throw IllegalArgumentException("暂不支持 ${currencyCode.uppercase()} 的金额精度")
    }

    fun parseMinor(input: String, currencyCode: String): Long {
        val minor = parseBalanceMinor(input, currencyCode)
        require(minor > 0L) { "金额必须大于 0" }
        return minor
    }

    fun parseBalanceMinor(input: String, currencyCode: String): Long {
        val value = input.trim()
        require(value.matches(Regex("-?[0-9]+(?:\\.[0-9]+)?"))) { "请输入有效余额" }
        val places = scale(currencyCode)
        val decimal = BigDecimal(value).setScale(places, RoundingMode.UNNECESSARY)
        return decimal.movePointRight(places).longValueExact()
    }

    fun format(minor: Long, currencyCode: String): String =
        BigDecimal.valueOf(minor, scale(currencyCode)).setScale(scale(currencyCode)).toPlainString()
}
