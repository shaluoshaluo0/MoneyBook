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

internal class DirectoryFailure(message: String) : Exception(message)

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

    // 只保留目录指纹，不记录路径、账单或提供程序的异常正文。
    fun trace(event: String, uri: Uri? = null) {
        val id = uri?.let {
            val bytes = java.security.MessageDigest.getInstance("SHA-256").digest(it.toString().toByteArray())
            " "+it.authority+"#"+bytes.take(6).joinToString("") { byte -> "%02x".format(byte) }
        }.orEmpty()
        val line = LocalDateTime.now().withNano(0).toString()+" "+event+id
        synchronized(local) {
            val lines = local.getString("directory_trace","").orEmpty().lines().filter { it.isNotEmpty() }.takeLast(39)
            local.edit().putString("directory_trace",(lines+line).joinToString("\n")).apply()
        }
    }

    fun receiveDirectory(result: androidx.activity.result.ActivityResult): String? {
        val uri = result.data?.data
        val flags = result.data?.flags ?: 0
        trace("系统返回 "+result.resultCode+" 授权标志 $flags",uri)
        if (result.resultCode == android.app.Activity.RESULT_CANCELED) return null
        if (result.resultCode != android.app.Activity.RESULT_OK || uri == null || !DocumentsContract.isTreeUri(uri))
            throw DirectoryFailure("系统未返回有效目录，请重新选择文件夹。")
        val access = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        try {
            if (flags and access != access) throw SecurityException()
            resolver.takePersistableUriPermission(uri,access)
            trace("持久授权成功",uri)
        } catch (e: Exception) {
            trace("持久授权失败 "+e.javaClass.simpleName,uri)
            throw DirectoryFailure("系统未授予持久读写权限，请允许访问该文件夹。原设置未更改。")
        }
        validateTree(uri)
        return uri.toString()
    }

    private fun validateTree(tree: Uri) {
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
            trace("持久读写权限、目录读取及创建能力检查通过",tree)
        } catch (e: Exception) {
            trace("目录验证失败 "+e.javaClass.simpleName,tree)
            throw (e as? DirectoryFailure ?: DirectoryFailure("无法访问目录，请检查存储设备和授权。"))
        }
    }

    suspend fun saveSettings(tree: String?, frequency: String, count: Int) = lock.withLock {
        val previous = local.getString("tree",null)
        trace("保存前",previous?.let(Uri::parse))
        trace("待保存",tree?.let(Uri::parse))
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
            trace("保存失败 $step "+e.javaClass.simpleName,local.getString("tree",null)?.let(Uri::parse))
            throw DirectoryFailure(step+"失败。"+if (reverted && restored) "已保留原设置。" else "请检查存储空间及系统任务，并重新确认设置。")
        }
        trace("保存后",local.getString("tree",null)?.let(Uri::parse))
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
        val target = local.getString("tree",null)?.let(Uri::parse)
        trace(if (force) "立即备份目标" else "定时备份目标",target)
        try {
            val tree = requireNotNull(target)
            require(resolver.persistedUriPermissions.any { it.uri == tree && it.isWritePermission && it.isReadPermission })
            val root = DocumentsContract.buildDocumentUriUsingTree(tree,DocumentsContract.getTreeDocumentId(tree))
            val name = context.outputName("自动备份")
            val file = checkNotNull(DocumentsContract.createDocument(resolver,root,"application/zip",name))
            val digest = write(file,exchange.snapshot())
            trace("写入并回读 ZIP 成功",tree)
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
            trace("备份失败 "+e.javaClass.simpleName,target)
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
                .addMigrations(MoneyBookDatabase.MIGRATION_4_5, MoneyBookDatabase.MIGRATION_5_6).build()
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
