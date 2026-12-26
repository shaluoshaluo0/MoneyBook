package com.personal.moneybook

import android.app.job.*
import android.content.*
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.result.ActivityResult
import androidx.room.Room
import androidx.room.withTransaction
import com.personal.moneybook.data.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.time.*

internal fun backupDue(frequency: String, last: ZonedDateTime, now: ZonedDateTime): Boolean {
    val due = when (frequency) {
        "每天" -> last.plusDays(1)
        "每周" -> last.plusWeeks(1)
        "每月" -> last.plusMonths(1)
        else -> return false
    }
    return !now.isBefore(due)
}

internal class DirectoryFailure(message: String) : Exception(message)

internal fun ActivityResult.directoryUri(): Uri? = runCatching {
    data?.data?.takeIf {
        resultCode == android.app.Activity.RESULT_OK && it.scheme == ContentResolver.SCHEME_CONTENT &&
            !it.authority.isNullOrBlank() && DocumentsContract.isTreeUri(it) &&
            DocumentsContract.getTreeDocumentId(it).isNotBlank()
    }
}.getOrNull()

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

    suspend fun reconcile() = lock.withLock {
        val enabled = local.contains("tree") && (exchange.db.exchangeDao().settings() ?: Preferences()).frequency != "关闭"
        if (enabled != (scheduler.getPendingJob(512) != null)) schedule(enabled)
    }

    // 专用目录只存本进程的临时 ZIP。首次使用前清理上次强停遗留文件。
    private fun stagingFile(): File {
        val dir = File(context.cacheDir,"backup-staging")
        synchronized(lock) {
            check(dir.isDirectory || dir.mkdir())
            if (!stagingReady) {
                dir.listFiles()?.filter { it.name.startsWith("stage") && it.extension == "zip" }
                    ?.forEach { it.delete() }
                stagingReady = true
            }
            return File.createTempFile("stage",".zip",dir)
        }
    }

    fun load(uri: Uri): Archive {
        val file = stagingFile()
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
        val file = stagingFile()
        try {
            val archive = Archive(System.currentTimeMillis(),version,data)
            Backup.write(file,archive)
            checkNotNull(resolver.openOutputStream(uri,"wt")).use { output -> file.inputStream().use { it.copyTo(output) } }
            check(load(uri) == archive)
            return hash(file.inputStream())
        } finally { file.delete() }
    }

    suspend fun manual(uri: Uri) = lock.withLock { write(uri,exchange.snapshot()) }

    fun receiveDirectory(result: ActivityResult): String? {
        if (result.resultCode == android.app.Activity.RESULT_CANCELED) return null
        val uri = result.directoryUri() ?: throw DirectoryFailure("系统未返回有效目录，请重新选择文件夹。")
        val flags = result.data?.flags ?: 0
        val access = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        try {
            if (flags and access != access) throw SecurityException()
            resolver.takePersistableUriPermission(uri,access)
        } catch (e: Exception) {
            throw DirectoryFailure("系统未授予持久读写权限，请允许访问该文件夹。原设置未更改。")
        }
        validateTree(uri)
        return uri.toString()
    }

    internal fun validateTree(tree: Uri) {
        try {
            if (resolver.persistedUriPermissions.none { it.uri == tree && it.isWritePermission && it.isReadPermission })
                throw DirectoryFailure("目录持久读写授权已失效，请重新选择目录。")
            val root = treeRoot(tree)
            val flags = resolver.query(root,arrayOf(DocumentsContract.Document.COLUMN_FLAGS),null,null,null)?.use {
                if (it.moveToFirst()) it.getInt(0) else null
            } ?: throw DirectoryFailure("无法读取所选目录，请确认目录仍然存在。")
            if (flags and DocumentsContract.Document.FLAG_DIR_SUPPORTS_CREATE == 0)
                throw DirectoryFailure("该目录不支持创建文件，请选择可写目录。")
            resolver.query(DocumentsContract.buildChildDocumentsUriUsingTree(tree,DocumentsContract.getTreeDocumentId(tree)),
                arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID),null,null,null)?.use { it.moveToFirst() }
                ?: throw DirectoryFailure("无法读取目录内容，请重新授权。")
        } catch (e: Exception) {
            throw (e as? DirectoryFailure ?: DirectoryFailure("无法访问目录，请检查存储设备和授权。"))
        }
    }

    suspend fun saveSettings(tree: String?, frequency: String, count: Int) = lock.withLock {
        val previous = local.getString("tree",null)
        val scheduled = scheduler.getPendingJob(512) != null
        require(frequency == "关闭" || tree != null)
        if (tree != null && (tree != previous || frequency != "关闭")) validateTree(Uri.parse(tree))
        var step = "保存周期和保留数量"
        try {
            exchange.db.withTransaction {
                exchange.configure { it.copy(frequency=frequency,retention=count) }
                step = "更新系统定时任务"
                schedule(frequency != "关闭")
                step = "写入目录设置"
                check(local.edit().putString("tree",tree).commit())
                check(local.getString("tree",null) == tree)
            }
        } catch (e: Exception) {
            val reverted = local.edit().putString("tree",previous).commit()
            val restored = runCatching { schedule(scheduled) }.isSuccess
            throw DirectoryFailure(step+"失败。"+if (reverted && restored) "已保留原设置。" else "请检查存储空间及系统任务，并重新确认设置。")
        }
    }

    suspend fun replace(archive: Archive?, safety: Uri?, saved: (String) -> Unit = {}) = lock.withLock {
        val before = exchange.snapshot()
        if (safety != null) {
            write(safety,before)
            saved(context.savedFile(safety).description())
        }
        // 外层事务在旧任务和目录清除后才提交，避免新账本仍写入旧目录。
        // 系统任务和偏好不参与 Room 回滚。失败时宁可停用，不能恢复旧授权到新账本。
        exchange.db.withTransaction {
            exchange.replace(before,archive?.data)
            schedule(false)
            check(local.edit().clear().commit()) { "自动备份设置未能清除" }
        }
    }

    suspend fun auto(force: Boolean): String = lock.withLock {
        val prefs = exchange.db.exchangeDao().settings() ?: Preferences()
        val target = local.getString("tree",null)?.let(Uri::parse)
        if (!force) {
            // 换目录后下一次任务先创建首份备份，保留原目录成功记录供查看。
            val sameTree = local.getString("lastTree",target?.toString()) == target?.toString()
            val last = Instant.ofEpochMilli(if (sameTree) local.getLong("last",0) else 0L).atZone(ZoneId.systemDefault())
            if (!backupDue(prefs.frequency, last, ZonedDateTime.now())) return@withLock ""
        }
        try {
            val tree = target ?: throw DirectoryFailure("请选择备份目录并保存设置。")
            validateTree(tree)
            val root = treeRoot(tree)
            val name = context.outputName("自动备份")
            val file = checkNotNull(DocumentsContract.createDocument(resolver,root,"application/zip",name))
            val digest = write(file,exchange.snapshot())
            currentCoroutineContext().ensureActive()
            val history = local.getString("history","").orEmpty().lines().filter { it.isNotBlank() }.toMutableList()
            val actual = context.savedFile(file)
            history.add(0,"${actual.name ?: name}|$digest|$file")
            // 仅将当前目录中可核实的旧文件计入保留数，失效记录不能挤掉有效副本。
            var retained = 1
            for (entry in history.drop(1)) {
                currentCoroutineContext().ensureActive()
                val old = Uri.parse(entry.substringAfterLast('|'))
                if (old == file || old.authority != tree.authority) continue
                runCatching {
                    if (DocumentsContract.getTreeDocumentId(old) != DocumentsContract.getTreeDocumentId(tree)) return@runCatching
                    val same = resolver.query(old,arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),null,null,null)?.use {
                        it.moveToFirst() && it.getString(0) == entry.substringBefore('|')
                    }
                    if (same == true) {
                        val current = hash(checkNotNull(resolver.openInputStream(old)))
                        if (current == entry.substringAfter('|').substringBefore('|')) {
                            if (retained < prefs.retention) retained++
                            else if (DocumentsContract.deleteDocument(resolver,old)) history.remove(entry)
                        }
                    }
                }
            }
            local.edit().putString("history",history.joinToString("\n")).putString("lastTree",tree.toString()).putLong("last",System.currentTimeMillis()).putString("result",actual.description()).remove("error").apply()
            actual.description()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            val failure = e as? DirectoryFailure ?: DirectoryFailure("自动备份失败，请重新授权目录并检查可用空间。")
            local.edit().putString("error",failure.message).apply()
            throw failure
        }
    }

    companion object {
        private val lock = Mutex()
        private var stagingReady = false
    }
}

class BackupService : JobService() {
    private var job: Job? = null
    override fun onStartJob(params: JobParameters): Boolean {
        job = CoroutineScope(Dispatchers.IO).launch {
            val db = Room.databaseBuilder(applicationContext,MoneyBookDatabase::class.java,"moneybook.db")
                .addMigrations(MoneyBookDatabase.MIGRATION_1_2, MoneyBookDatabase.MIGRATION_2_3,
                    MoneyBookDatabase.MIGRATION_3_4, MoneyBookDatabase.MIGRATION_4_5, MoneyBookDatabase.MIGRATION_5_6).build()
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
