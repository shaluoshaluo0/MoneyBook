package com.personal.moneybook

import android.app.job.*
import android.content.*
import android.net.Uri
import android.provider.DocumentsContract
import androidx.room.Room
import com.personal.moneybook.data.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.time.*

internal class LocalBackup(val context: Context, val exchange: Exchange) {
    val local = context.getSharedPreferences("local_backup",Context.MODE_PRIVATE)
    private val resolver = context.contentResolver
    private val scheduler = checkNotNull(context.getSystemService(JobScheduler::class.java))
    private val version get() = requireNotNull(context.packageManager.getPackageInfo(context.packageName,0).versionName)

    fun schedule(enabled: Boolean) {
        if (!enabled) scheduler.cancel(512)
        else check(scheduler.schedule(JobInfo.Builder(512,ComponentName(context,BackupService::class.java))
            .setPeriodic(12*3600000L).setPersisted(true).build()) == JobScheduler.RESULT_SUCCESS)
    }

    fun load(uri: Uri): Archive {
        val file = File.createTempFile("read",".zip",context.cacheDir)
        try {
            checkNotNull(resolver.openInputStream(uri)).use { input ->
                file.outputStream().use { output ->
                    val bytes = ByteArray(32768)
                    while (true) {
                        val n = input.read(bytes)
                        if (n < 0) break
                        require(file.length()+n <= 48L*1024*1024)
                        output.write(bytes,0,n)
                    }
                }
            }
            return Backup.read(file)
        } finally { file.delete() }
    }

    private fun hash(input: java.io.InputStream): String = input.use {
        val md = java.security.MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(32768)
        var remaining = 48L*1024*1024
        while (true) {
            val n = it.read(buffer)
            if (n < 0) break
            remaining -= n
            require(remaining >= 0)
            md.update(buffer,0,n)
        }
        android.util.Base64.encodeToString(md.digest(),android.util.Base64.NO_WRAP)
    }

    private fun write(uri: Uri, data: Snapshot): String {
        val file = File.createTempFile("backup",".zip",context.cacheDir)
        try {
            val archive = Archive(System.currentTimeMillis(),version,data)
            Backup.write(file,archive)
            checkNotNull(resolver.openOutputStream(uri,"wt")).use { output -> file.inputStream().use { it.copyTo(output) } }
            check(load(uri) == archive)
            return hash(file.inputStream())
        } finally { file.delete() }
    }

    suspend fun manual(uri: Uri) = lock.withLock { write(uri,exchange.snapshot()) }

    suspend fun replace(archive: Archive?, safety: Uri?) = lock.withLock {
        val before = exchange.snapshot()
        if (archive != null) write(requireNotNull(safety),before)
        exchange.replace(before,archive?.data)
        schedule(false)
        local.edit().clear().apply()
    }

    suspend fun auto(force: Boolean) = lock.withLock {
        val prefs = exchange.db.exchangeDao().settings() ?: Preferences()
        if (!force) {
            val last = Instant.ofEpochMilli(local.getLong("last",0)).atZone(ZoneId.systemDefault())
            val due = when (prefs.frequency) {
                "每天" -> last.plusDays(1)
                "每周" -> last.plusWeeks(1)
                "每月" -> last.plusMonths(1)
                else -> return@withLock
            }
            if (ZonedDateTime.now() < due) return@withLock
        }
        try {
            val tree = Uri.parse(requireNotNull(local.getString("tree",null)))
            require(resolver.persistedUriPermissions.any { it.uri == tree && it.isWritePermission && it.isReadPermission })
            val root = DocumentsContract.buildDocumentUriUsingTree(tree,DocumentsContract.getTreeDocumentId(tree))
            val name = "MoneyBook_Auto_"+stamp()+"_"+java.util.UUID.randomUUID()+".zip"
            val file = checkNotNull(DocumentsContract.createDocument(resolver,root,"application/zip",name))
            val digest = write(file,exchange.snapshot())
            val history = local.getString("history","").orEmpty().lines().filter { it.isNotBlank() }.toMutableList()
            history.add(0,"$name|$digest|$file")
            for (entry in history.drop(prefs.retention)) {
                val old = Uri.parse(entry.substringAfterLast('|'))
                if (old.authority != tree.authority || DocumentsContract.getTreeDocumentId(old) != DocumentsContract.getTreeDocumentId(tree)) continue
                runCatching {
                    val same = resolver.query(old,arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),null,null,null)?.use {
                        it.moveToFirst() && it.getString(0) == entry.substringBefore('|')
                    }
                    if (same == true) {
                        val current = hash(checkNotNull(resolver.openInputStream(old)))
                        if (current == entry.substringAfter('|').substringBefore('|') &&
                            DocumentsContract.deleteDocument(resolver,old)) history.remove(entry)
                    }
                }
            }
            local.edit().putString("history",history.joinToString("\n")).putLong("last",System.currentTimeMillis()).remove("error").apply()
        } catch (e: Exception) {
            local.edit().putString("error","自动备份失败，请重新授权目录并检查可用空间").apply()
            throw e
        }
    }

    companion object { private val lock = Mutex() }
}

class BackupService : JobService() {
    private var job: Job? = null
    override fun onStartJob(params: JobParameters): Boolean {
        job = CoroutineScope(Dispatchers.IO).launch {
            val db = Room.databaseBuilder(applicationContext,MoneyBookDatabase::class.java,"moneybook.db")
                .addMigrations(MoneyBookDatabase.MIGRATION_4_5).build()
            try {
                LocalBackup(applicationContext,Exchange(db)).auto(false)
            } catch (_: Exception) {
                // 失败原因由自动备份设置页展示，不记录账务数据。
            } finally {
                db.close()
                if (isActive) jobFinished(params,false)
            }
        }
        return true
    }
    override fun onStopJob(params: JobParameters): Boolean { job?.cancel(); return true }
}
