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
        assertTrue(runCatching { BillCsv.amount("-1","JPY","收入") }.isFailure)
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
