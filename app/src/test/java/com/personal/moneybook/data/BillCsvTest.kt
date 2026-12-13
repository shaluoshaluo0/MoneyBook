package com.personal.moneybook.data

import java.io.StringWriter
import org.junit.Assert.*
import org.junit.Test

class BillCsvTest {
    @Test fun templatesAndEscaping() {
        for (short in listOf(true,false)) {
            val out = StringWriter()
            BillCsv.template(out,short)
            assertTrue(out.toString().startsWith("\uFEFF"))
            val rows = BillCsv.read(out.toString().reader()).toList()
            assertEquals(4, rows.size)
            assertEquals(if (short) BillCsv.simple else BillCsv.standard, rows.first().fields)
        }
        val fields = listOf("中,文","\"","换\r\n行","","=公式","'-原文","-25")
        val writer = StringWriter()
        BillCsv.write(writer, fields.map(BillCsv::protect))
        for (code in listOf("UTF-8","GB18030")) {
            val text = BillCsv.decode(writer.toString().toByteArray(charset(code)),code)
            assertEquals(fields,BillCsv.read(text.reader()).single().fields.map(BillCsv::restore))
        }
        assertTrue(runCatching { BillCsv.read("\"错误".reader()).toList() }.isFailure)
    }

    @Test fun acceptanceDatesAndNames() {
        for (v in listOf("2025/10/12 7:58","2025/10/13 7:49","2025/10/15 7:54","2025/1/2 7:01:02")) {
            assertEquals(BillCsv.date(v.replace(" 7:", " 07:")),BillCsv.date(v))
        }
        assertFalse(BillCsv.isSerial("20251012"))
        assertTrue(BillCsv.isSerial("45000.5"))
        assertEquals(1462L,java.time.temporal.ChronoUnit.DAYS.between(
            BillCsv.date("45000.5",excel1904=false),BillCsv.date("45000.5",excel1904=true)))
        for (kind in listOf("账单","自动备份","完整备份","恢复数据前备份","清除数据前备份")) {
            val ext = if (kind=="账单") "csv" else "zip"
            assertEquals("新_名_"+kind+"_20261213_180000."+ext,
                com.personal.moneybook.outputName("新/名",kind,"20261213_180000"))
        }
        for (v in listOf("'文本","''文本","=A1","@公式","普通")) assertEquals(v,BillCsv.restore(BillCsv.protect(v)))
        assertEquals("'普通",BillCsv.restore("'普通"))
    }

    @Test fun dates() {
        for (date in listOf("2026-12-1","2026/12/1","2026.12.1","2026年12月1日","20261201")) {
            assertEquals("2026-12-01T00:00", BillCsv.date(date).toString())
        }
        assertEquals(BillCsv.date("2026-12-01T12:30:00"),BillCsv.date("2026年12月1日 12:30"))
        assertEquals("1900-03-01T12:00",BillCsv.date("61.5",excel1904=false).toString())
        assertEquals("1904-01-01T00:00",BillCsv.date("0",excel1904=true).toString())
        assertNotEquals(BillCsv.date("03/05/2026",true), BillCsv.date("03/05/2026",false))
        for (invalid in listOf("03/05/2026","2026-02-29","60","2026-12-01T12:30Z","2026-01-01 24:00")) {
            assertTrue(runCatching { BillCsv.date(invalid,excel1904=false) }.isFailure)
        }
    }

    @Test fun amounts() {
        assertEquals(-2500L,BillCsv.amount("-25.00","CNY","支出"))
        assertEquals(0L,BillCsv.amount("-0.00","CNY",null))
        assertEquals(Long.MAX_VALUE,BillCsv.amount("92233720368547758.07","CNY","收入"))
        assertEquals(1L,BillCsv.amount("-1","JPY","收入"))
        assertEquals(-1001L,BillCsv.amount("1.001","KWD","支出"))
        for ((type,expected) in listOf("收入" to 10000L,"支出" to -10000L)) {
            for (raw in listOf("100.00","-100.00")) {
                val result = BillCsv.importAmount(raw,"CNY",type)
                assertEquals(expected,result.minor)
                assertEquals(raw.startsWith("-") != (expected < 0),result.corrected)
                assertEquals(MoneyAmount.parseBalanceMinor(raw,"CNY"),BillCsv.amount(raw,"CNY",null))
            }
            assertEquals(BillCsv.ImportAmount(0,false),BillCsv.importAmount("-0","CNY",type))
            for (raw in listOf("非法","1.001","92233720368547758.08","-92233720368547758.08"))
                assertTrue(runCatching { BillCsv.amount(raw,"CNY",type) }.isFailure)
        }
        for (invalid in listOf("","未知")) assertTrue(runCatching { BillCsv.amount("0","CNY",invalid) }.isFailure)
        assertTrue(runCatching { BillCsv.amount("1.01","JPY",null) }.isFailure)
        assertTrue(runCatching { BillCsv.amount("-92233720368547758.08","CNY",null) }.isFailure)
    }

    @Test fun largeFiles() {
        for (size in listOf(10000,50000)) {
            val source = "20261201,交通,-12.00,公交\r\n".repeat(size)
            val start = System.nanoTime()
            assertEquals(size,BillCsv.read(source.reader()).count())
            println("解析 $size 行，字节数 "+source.toByteArray().size+"，耗时纳秒 "+(System.nanoTime()-start))
        }
    }
}
