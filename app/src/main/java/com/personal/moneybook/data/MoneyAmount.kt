package com.personal.moneybook.data

import java.math.BigDecimal
import java.math.RoundingMode

object MoneyAmount {
    private val balancePattern = Regex("-?[0-9]+(?:\\.[0-9]+)?")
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
        require(value.matches(balancePattern)) { "请输入有效余额" }
        val places = scale(currencyCode)
        val decimal = BigDecimal(value).setScale(places, RoundingMode.UNNECESSARY)
        return decimal.movePointRight(places).longValueExact()
    }

    fun format(minor: Long, currencyCode: String): String =
        BigDecimal.valueOf(minor, scale(currencyCode)).setScale(scale(currencyCode)).toPlainString()
}


object MoneyCalculator {
    private val number = Regex("(?:[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+)")

    fun amountText(expression: String, currency: String): String {
        val text = evaluate(expression, currency).toPlainString()
        MoneyAmount.parseMinor(text, currency)
        return text
    }

    fun evaluate(expression: String, currency: String = "CNY"): BigDecimal {
        require(expression.length in 1..160) { "表达式过长或为空" }
        val tokens = tokenize(expression)
        val values = java.util.ArrayDeque<BigDecimal>()
        val operators = java.util.ArrayDeque<Char>()
        fun precedence(operator: Char) = if (operator == '*' || operator == '/') 2 else 1
        for (token in tokens) {
            when {
                token.firstOrNull()?.isDigit() == true || token.startsWith(".") -> {
                    require(number.matches(token)) { "金额格式无效" }
                    values.addLast(BigDecimal(token))
                }
                token.length == 1 && token[0] in "+-*/" -> {
                    val op = token[0]
                    while (operators.isNotEmpty() && precedence(operators.last()) >= precedence(op)) {
                        apply(operators.removeLast(), values)
                    }
                    operators.addLast(op)
                }
                else -> throw IllegalArgumentException("表达式无效")
            }
            require(values.size <= 80 && operators.size <= 80) { "表达式过长" }
        }
        while (operators.isNotEmpty()) apply(operators.removeLast(), values)
        require(values.size == 1) { "表达式无效" }
        val result = values.removeLast().setScale(MoneyAmount.scale(currency), RoundingMode.HALF_UP)
        require(result.precision() <= 18) { "金额超出范围" }
        return result
    }

    private fun tokenize(expression: String): List<String> {
        val result = mutableListOf<String>()
        var index = 0
        var expectsValue = true
        while (index < expression.length) {
            val char = expression[index]
            if (char.isWhitespace()) { index++; continue }
            if (char.isDigit() || char == '.') {
                val start = index
                var dots = 0
                while (index < expression.length && (expression[index].isDigit() || expression[index] == '.')) {
                    if (expression[index] == '.') dots++
                    index++
                }
                require(dots <= 1 && expectsValue) { "数字格式无效" }
                result += expression.substring(start, index)
                expectsValue = false
            } else {
                require(char in "+-*/" && !expectsValue) { "表达式无效" }
                result += char.toString()
                expectsValue = true
                index++
            }
        }
        require(result.isNotEmpty() && !expectsValue) { "表达式无效" }
        return result
    }

    private fun apply(operator: Char, values: java.util.ArrayDeque<BigDecimal>) {
        require(values.size >= 2) { "表达式无效" }
        val right = values.removeLast()
        val left = values.removeLast()
        val result = when (operator) {
            '+' -> left.add(right)
            '-' -> left.subtract(right)
            '*' -> left.multiply(right)
            '/' -> {
                require(right.compareTo(BigDecimal.ZERO) != 0) { "不能除以 0" }
                left.divide(right, 24, java.math.RoundingMode.HALF_UP)
            }
            else -> error("未知运算符")
        }
        require(result.precision() <= 36) { "金额超出范围" }
        values.addLast(result)
    }
}
