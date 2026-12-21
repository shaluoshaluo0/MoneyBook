package com.personal.moneybook.data

import java.io.Reader
import java.io.Writer
import java.math.RoundingMode
import java.nio.ByteBuffer
import java.time.*
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

object BillCsv {
    private val westernPattern = Regex("""(\d{1,2})/(\d{1,2})/(\d{4})( .*)?""")
    private val compactDate = Regex("[0-9]{8}")
    private val localDate = Regex("""\d{4}(?:([-/.])\d{1,2}\1\d{1,2}|年\d{1,2}月\d{1,2}日)([ T]\d{1,2}:\d{2}(:\d{2})?)?""")
    private val separator = Regex("[/.年月]")
    val standard = listOf("日期时间","类型","一级分类","二级分类","账户","币种","金额","备注")
    val simple = listOf("日期时间","一级分类","金额","备注")
    val examples = listOf(
        listOf("2026-12-01 12:30:00","支出","餐饮","午餐","支付宝","CNY","-25.00","午餐"),
        listOf("2026-12-02 09:00:00","收入","工资","基本工资","银行卡","CNY","8000.00",""),
        listOf("2026-12-03 18:20:00","支出","交通","打车","微信","CNY","-32.50","打车")
    )

    fun template(out: Writer, short: Boolean) {
        out.write("\uFEFF")
        val header = if (short) simple else standard
        write(out, header)
        examples.forEach { row -> write(out, header.map { row[standard.indexOf(it)] }) }
    }

    fun write(out: Writer, fields: List<String>) {
        out.write(fields.joinToString(",") {
            if (it.any { c -> c in "\",\r\n" }) "\"" + it.replace("\"","\"\"") + "\"" else it
        })
        out.write("\r\n")
    }

    private fun risky(value: String) = value.trimStart().firstOrNull() in listOf('=','+','-','@','\'','＝','＋','－','＠') ||
        value.startsWith("\t") || value.startsWith("\r") || value.startsWith("\n")
    fun protect(value: String) = if (risky(value)) "'$value" else value
    fun restore(value: String) = if (value.startsWith("'") && risky(value.drop(1))) value.drop(1) else value

    fun decode(bytes: ByteArray, encoding: String): String {
        require(encoding in setOf("UTF-8","GB18030"))
        return charset(encoding).newDecoder().decode(ByteBuffer.wrap(bytes)).toString().removePrefix("\uFEFF")
    }

    data class Record(val line: Int, val fields: List<String>)

    fun read(input: Reader): Sequence<Record> = sequence {
        var line = 1
        var start = 1
        var quoted = false
        var closed = false
        var cr = false
        val field = StringBuilder()
        val row = mutableListOf<String>()
        fun finish() {
            require(row.size < 128) { "第 $start 行列数超限" }
            row.add(field.toString())
            field.clear()
            closed = false
        }
        var code = input.read()
        if (code == 0xfeff) code = input.read()
        while (code >= 0) {
            val c = code.toChar()
            code = input.read()
            if (c == '\n' && cr) {
                cr = false
                if (quoted) field.append(c)
                continue
            }
            cr = c == '\r'
            if (cr || c == '\n') line++
            when {
                quoted -> if (c == '"') {
                    quoted = false
                    closed = true
                } else field.append(c)
                c == ',' -> finish()
                cr || c == '\n' -> {
                    if (row.isNotEmpty() || field.isNotEmpty() || closed) {
                        finish()
                        yield(Record(start, row.toList()))
                        row.clear()
                    }
                    start = line
                }
                c == '"' -> {
                    require(closed || field.isEmpty()) { "第 $line 行引号位置错误" }
                    if (closed) field.append('"')
                    closed = false
                    quoted = true
                }
                else -> {
                    require(!closed) { "第 $line 行引号后存在多余字符" }
                    field.append(c)
                }
            }
            require(field.length <= 65536) { "第 $start 行字段过长" }
        }
        require(!quoted) { "第 $start 行引号未闭合" }
        if (row.isNotEmpty() || field.isNotEmpty() || closed) {
            finish()
            yield(Record(start, row.toList()))
        }
    }

    private val local = DateTimeFormatter.ofPattern("uuuu-M-d[ H:mm[:ss]]")
        .withResolverStyle(ResolverStyle.STRICT)

    private val serialPattern = Regex("""\d{1,7}(\.\d{1,16})?""")
    fun isSerial(raw: String) = serialPattern.matches(raw.trim())

    fun date(raw: String, monthFirst: Boolean? = null, excel1904: Boolean? = null): LocalDateTime {
        val s = raw.trim()
        val western = westernPattern.matchEntire(s)
        val result = when {
            s.matches(compactDate) -> LocalDate.parse(s, DateTimeFormatter.BASIC_ISO_DATE).atStartOfDay()
            isSerial(s) -> {
                require(excel1904 != null) { "请选择 Excel 日期系统" }
                val serial = s.toBigDecimal()
                val day = serial.toLong()
                require(excel1904 || day != 60L) { "Excel 虚构闰日" }
                val base = if (excel1904) LocalDate.of(1904,1,1) else LocalDate.of(1899,12,31)
                val seconds = serial.remainder(java.math.BigDecimal.ONE).multiply(86400.toBigDecimal())
                    .setScale(0,RoundingMode.HALF_UP).longValueExact()
                base.plusDays(if (!excel1904 && day > 60) day - 1 else day).atStartOfDay().plusSeconds(seconds)
            }
            western != null -> {
                val (a,b,y,t) = western.destructured
                val us = when {
                    a.toInt() > 12 -> false
                    b.toInt() > 12 || a == b -> true
                    else -> requireNotNull(monthFirst) { "请选择月/日或日/月" }
                }
                date(if (us) "$y-$a-$b$t" else "$y-$b-$a$t")
            }
            else -> {
                require(s.matches(localDate)) {
                    "日期格式无效"
                }
                val parsed = local.parse(s.replace(separator,"-").replace("日","").replace('T',' '))
                LocalDate.from(parsed).atTime(parsed.query(java.time.temporal.TemporalQueries.localTime()) ?: LocalTime.MIDNIGHT)
            }
        }
        require(result.year in 1..9999) { "年份超出范围" }
        return result
    }

    data class ImportAmount(val minor: Long, val corrected: Boolean)

    fun importAmount(text: String, currency: String, type: String?): ImportAmount {
        val original = MoneyAmount.parseBalanceMinor(text, currency)
        require(original != Long.MIN_VALUE) { "金额溢出" }
        val minor = when (type) {
            null -> original
            "收入" -> kotlin.math.abs(original)
            "支出" -> -kotlin.math.abs(original)
            else -> throw IllegalArgumentException("类型必须为收入或支出")
        }
        return ImportAmount(minor,minor != original)
    }

    fun amount(text: String, currency: String, type: String?) = importAmount(text,currency,type).minor
}
