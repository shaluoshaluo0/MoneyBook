package com.personal.moneybook.data

import java.io.StringWriter
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class CsvExportTest {
    private fun simple(rows: List<TransactionRow>, pattern: String = CsvExport.formats.first()): String {
        val out = StringWriter()
        CsvExport.write(out,rows,cats + CategoryEntity(3,"工资","income"),pattern,true)
        return out.toString()
    }

    @Test fun simpleSignedParentAndEscaping() {
        val note = "=原文,\"引号\"\n下一行"
        val csv = simple(listOf(row.copy(categoryId=2,note=note),
            row.copy(id=2,kind="income",categoryId=3,note="")))
        assertTrue(csv.contains("\"\"引号\"\""))
        val lines = BillCsv.read(csv.reader()).map { it.fields }.toList()
        assertEquals(BillCsv.simple,lines.first())
        assertEquals(listOf("2026-12-01 12:30:45","餐饮","-25.00","'$note"),lines[1])
        assertEquals(note,BillCsv.restore(lines[1].last()))
        assertEquals(listOf("2026-12-01 12:30:45","工资","25.00",""),lines[2])
    }

    @Test fun simpleDatesReadBack() {
        for (pattern in CsvExport.formats + "yyyy-M-d H:mm:ss") {
            val fields = BillCsv.read(simple(listOf(row),pattern).reader()).last().fields
            val time = BillCsv.date(fields.first())
            assertEquals(date,time.toLocalDate())
            assertEquals(if ("ss" in pattern) 45045 else if ("mm" in pattern) 45000 else 0,time.toLocalTime().toSecondOfDay())
            assertEquals(-2500L,BillCsv.importAmount(fields[2],"CNY",null).minor)
        }
    }

    @Test fun simpleDoesNotConvertOrIncludeForeignCurrency() {
        val fields = BillCsv.read(simple(listOf(row.copy(currencyCode="JPY",note=""))).reader()).last().fields
        assertEquals(listOf("2026-12-01 12:30:45","餐饮","-2500",""),fields)
    }

    @Test fun simpleBulk() {
        val csv = simple(List(20000) { row.copy(id=20000L-it,note=it.toString()) })
        var count = 0
        for (line in BillCsv.read(csv.reader()).drop(1)) {
            assertEquals(4,line.fields.size)
            assertEquals((19999-count++).toString(),line.fields.last())
        }
        assertEquals(20000,count)
    }
    private val date = LocalDate.of(2026,12,1)
    private val row = TransactionRow(1,"expense",2500,"CNY",1,1,date.toEpochDay(),"=1+2\n原文","+账户","餐饮",45045)
    private val cats = listOf(CategoryEntity(1,"餐饮","expense"),CategoryEntity(2,"午餐","expense",1))

    @Test fun exactExportAndFiltering() {
        val child = row.copy(id=2,categoryId=2)
        val filter = CsvFilter(date,date,"expense",setOf(1L,2L),setOf("CNY","USD"),setOf(1L))
        assertTrue(filter.accepts(row))
        assertFalse(filter.accepts(child))
        assertFalse(filter.accepts(row.copy(currencyCode="JPY")))
        assertFalse(filter.accepts(row.copy(accountId=3)))
        assertFalse(filter.accepts(row.copy(kind="income")))
        assertFalse(filter.accepts(row.copy(occurredAtEpochDay=date.plusDays(1).toEpochDay())))
        val both = listOf(child,row).filter(filter.copy(categories=setOf(1L,2L))::accepts)
        val out = StringWriter()
        CsvExport.write(out,both,cats,CsvExport.formats.first())
        val lines = BillCsv.read(out.toString().reader()).toList()
        assertEquals(3,lines.size)
        assertEquals(BillCsv.standard,lines.first().fields)
        assertEquals(listOf("2026-12-01 12:30:45","支出","餐饮","","'+账户","CNY","-25.00","'=1+2\n原文"),lines[1].fields)
        assertEquals("午餐",lines.last().fields[3])
        assertEquals(row.note,BillCsv.restore(lines.last().fields.last()))
    }

    @Test fun dateFormats() {
        for (pattern in CsvExport.formats+"yyyy年M月d日 H时m分s秒") {
            val out = StringWriter()
            CsvExport.write(out,listOf(row),cats,pattern)
            assertTrue(out.toString().contains("2026"))
            assertEquals(45045,row.secondOfDay)
        }
        for (invalid in listOf("YYYY-MM-DD","yyyy","yyyy-MMM-dd","=yyyy-MM-dd","yyyyMMdd ss"))
            assertTrue(runCatching { CsvExport.formatter(invalid) }.isFailure)
    }
}
