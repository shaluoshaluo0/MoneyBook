package com.personal.moneybook.data

import java.io.Writer
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

data class CsvFilter(
    val start: LocalDate = LocalDate.MIN,
    val end: LocalDate = LocalDate.MAX,
    val kind: String? = null,
    val accounts: Set<Long>? = null,
    val currencies: Set<String>? = null,
    val categories: Set<Long>? = null
) {
    fun accepts(row: TransactionRow) = row.occurredAtEpochDay in start.toEpochDay()..end.toEpochDay() &&
        (kind == null || row.kind == kind) && (accounts == null || row.accountId in accounts) &&
        (currencies == null || row.currencyCode in currencies) &&
        (categories == null || row.categoryId in categories)
}

object CsvExport {
    val formats = listOf("yyyy-MM-dd","yyyy/MM/dd","yyyy.MM.dd","yyyy年MM月dd日").flatMap {
        listOf("$it HH:mm:ss","$it HH:mm",it)
    } + "yyyyMMdd"

    fun formatter(pattern: String): DateTimeFormatter {
        require(pattern.length in 6..48 && pattern.matches(Regex("[yMdHms年月日时分秒 :./_-]+")) &&
            listOf("yyyy","M","d").all { it in pattern } &&
            pattern.count { it == 'y' } == 4 && listOf('M','d','H','m','s').all { token ->
                pattern.count { it == token } <= 2
            } && ('m' !in pattern || 'H' in pattern) && ('s' !in pattern || 'm' in pattern)) { "请填写含年月日的有效格式" }
        return DateTimeFormatter.ofPattern(pattern, Locale.ROOT)
    }

    fun write(out: Writer, rows: List<TransactionRow>, categories: List<CategoryEntity>, pattern: String, simple: Boolean = false) {
        val date = formatter(pattern)
        val byId = categories.associateBy { it.id }
        out.write("\uFEFF")
        BillCsv.write(out,if (simple) BillCsv.simple else BillCsv.standard)
        for (row in rows.sortedWith(compareBy<TransactionRow> { it.occurredAtEpochDay }
            .thenBy { it.secondOfDay ?: 0 }.thenBy { it.id })) {
            val cat = byId[row.categoryId] ?: error("找不到账单分类")
            val parent = cat.parentId?.let { byId.getValue(it) }
            val time = LocalDate.ofEpochDay(row.occurredAtEpochDay)
                .atTime(LocalTime.ofSecondOfDay((row.secondOfDay ?: 0).toLong()))
            val income = row.kind == TransactionKind.INCOME
            val primary = BillCsv.protect((parent ?: cat).name)
            val amount = MoneyAmount.format(if (income) row.amountMinor else -row.amountMinor,row.currencyCode)
            val note = BillCsv.protect(row.note)
            BillCsv.write(out,if (simple) listOf(time.format(date),primary,amount,note) else listOf(
                time.format(date), if (income) "收入" else "支出",
                primary, if (parent == null) "" else BillCsv.protect(cat.name),
                BillCsv.protect(row.accountName),row.currencyCode,
                amount,note
            ))
        }
    }
}
