package com.personal.moneybook

import android.app.job.*
import android.content.*
import android.net.Uri
import android.provider.DocumentsContract
import androidx.room.Room
import androidx.room.withTransaction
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

    fun validateTree(tree: Uri): String {
        require(resolver.persistedUriPermissions.any { it.uri == tree && it.isWritePermission && it.isReadPermission })
        val root = treeRoot(tree)
        val flags = resolver.query(root,arrayOf(DocumentsContract.Document.COLUMN_FLAGS),null,null,null)?.use {
            check(it.moveToFirst())
            it.getInt(0)
        } ?: error("无法读取目录")
        require(flags and DocumentsContract.Document.FLAG_DIR_SUPPORTS_CREATE != 0)
        return context.savedFile(root,true).location
    }

    suspend fun saveSettings(tree: String?, frequency: String, count: Int) = lock.withLock {
        val previous = local.getString("tree",null)
        val scheduled = scheduler.getPendingJob(512) != null
        require(frequency == "关闭" || tree != null)
        if (tree != null && (tree != previous || frequency != "关闭")) validateTree(Uri.parse(tree))
        try {
            exchange.db.withTransaction {
                exchange.configure { it.copy(frequency=frequency,retention=count) }
                schedule(frequency != "关闭")
                check(local.edit().putString("tree",tree).commit())
            }
        } catch (e: Exception) {
            local.edit().putString("tree",previous).commit()
            schedule(scheduled)
            throw e
        }
    }

    suspend fun replace(archive: Archive?, safety: Uri?, saved: (String) -> Unit = {}) = lock.withLock {
        val before = exchange.snapshot()
        if (safety != null) {
            write(safety,before)
            saved(context.savedFile(safety).description())
        }
        exchange.replace(before,archive?.data)
        local.edit().clear().commit()
        schedule(false)
    }

    suspend fun auto(force: Boolean): String = lock.withLock {
        val prefs = exchange.db.exchangeDao().settings() ?: Preferences()
        if (!force) {
            val last = Instant.ofEpochMilli(local.getLong("last",0)).atZone(ZoneId.systemDefault())
            val due = when (prefs.frequency) {
                "每天" -> last.plusDays(1)
                "每周" -> last.plusWeeks(1)
                "每月" -> last.plusMonths(1)
                else -> return@withLock ""
            }
            if (ZonedDateTime.now() < due) return@withLock ""
        }
        try {
            val tree = Uri.parse(requireNotNull(local.getString("tree",null)))
            require(resolver.persistedUriPermissions.any { it.uri == tree && it.isWritePermission && it.isReadPermission })
            val root = DocumentsContract.buildDocumentUriUsingTree(tree,DocumentsContract.getTreeDocumentId(tree))
            val name = context.outputName("自动备份")
            val file = checkNotNull(DocumentsContract.createDocument(resolver,root,"application/zip",name))
            val digest = write(file,exchange.snapshot())
            val history = local.getString("history","").orEmpty().lines().filter { it.isNotBlank() }.toMutableList()
            val actual = context.savedFile(file)
            history.add(0,"${actual.name ?: name}|$digest|$file")
            for (entry in history.drop(prefs.retention)) {
                val old = Uri.parse(entry.substringAfterLast('|'))
                if (old == file || old.authority != tree.authority || DocumentsContract.getTreeDocumentId(old) != DocumentsContract.getTreeDocumentId(tree)) continue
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
            local.edit().putString("history",history.joinToString("\n")).putLong("last",System.currentTimeMillis()).putString("result",actual.description()).apply()
            actual.description()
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
