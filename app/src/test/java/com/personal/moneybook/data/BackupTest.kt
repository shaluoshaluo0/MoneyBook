package com.personal.moneybook.data

import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import org.junit.Assert.*
import org.junit.Test

class BackupTest {
    private val ledger = LedgerEntity(1,"账本")
    private val account = AccountEntity(1,1,"钱包","CNY",-120)
    private val category = CategoryEntity(1,"餐饮","expense",icon="coffee",sortOrder=7)
    private val bill = TransactionEntity(1,1,"expense",2900,"CNY",1,1,20000,"\uFEFF中文,\n备注",null)
    private val data = Snapshot(listOf(ledger),listOf(account),listOf(category),listOf(bill),
        emptyList(),emptyList(),emptyList(),emptyList(),Preferences(1,"yyyyMMdd","每月",12))

    @Test fun validArchiveAndInvalidContainers() {
        val file = File.createTempFile("archive",".zip")
        try {
            val archive = Archive(123,"0.1.0-test.12",data)
            Backup.write(file,archive)
            assertEquals(archive,Backup.read(file))
            val entries = ZipFile(file).use { zip ->
                listOf("manifest","data.bin").associateWith { zip.getInputStream(zip.getEntry(it)).readBytes() }
            }
            fun reject(values: Map<String,ByteArray>) {
                ZipOutputStream(file.outputStream()).use { zip ->
                    for ((name,bytes) in values) {
                        zip.putNextEntry(ZipEntry(name))
                        zip.write(bytes)
                        zip.closeEntry()
                    }
                }
                assertTrue(runCatching { Backup.read(file) }.isFailure)
            }
            reject(entries-"manifest")
            reject(entries+("../other" to byteArrayOf()))
            reject(entries+("manifest" to entries.getValue("manifest").clone().apply { this[3]=2 }))
            reject(entries+("manifest" to entries.getValue("manifest").clone().apply { this[7]=7 }))
            reject(entries+("data.bin" to entries.getValue("data.bin").clone().apply { this[lastIndex]=1 }))
        } finally { file.delete() }
    }

    @Test fun readLegacyArchiveWithoutRules() {
        val file = File.createTempFile("legacy",".zip")
        try {
            val expected = Archive(123,"0.1.0-test.16",data)
            Backup.write(file,expected)
            val payload = ZipFile(file).use { zip ->
                zip.getInputStream(zip.getEntry("data.bin")).readBytes().dropLast(4).toByteArray()
            }
            ZipOutputStream(file.outputStream()).use { zip ->
                zip.putNextEntry(ZipEntry("data.bin"))
                zip.write(payload)
                zip.closeEntry()
                zip.putNextEntry(ZipEntry("manifest"))
                java.io.DataOutputStream(zip).apply {
                    writeInt(1)
                    writeInt(5)
                    fun field(text: String) {
                        val bytes = text.toByteArray()
                        writeInt(bytes.size)
                        write(bytes)
                    }
                    field(expected.version)
                    writeLong(expected.time)
                    field("data.bin")
                    writeInt(payload.size)
                    field("SHA-256")
                    write(java.security.MessageDigest.getInstance("SHA-256").digest(payload))
                    flush()
                }
                zip.closeEntry()
            }
            assertEquals(expected,Backup.read(file))
        } finally { file.delete() }
    }

    @Test fun invalidRelationshipsAndPreferences() {
        for (bad in listOf(
            data.copy(accounts=emptyList()),data.copy(categories=emptyList()),
            data.copy(categories=listOf(category.copy(parentId=1))),
            data.copy(accounts=listOf(account.copy(currencyCode="JPY"))),
            data.copy(bills=listOf(bill.copy(amountMinor=0))),
            data.copy(bills=listOf(bill.copy(secondOfDay=86400))),
            data.copy(sources=listOf(TransactionOrigin(1,1))),
            data.copy(prefs=Preferences(retention=0))
        )) assertTrue(runCatching { Backup.validate(bad) }.isFailure)
    }
}
