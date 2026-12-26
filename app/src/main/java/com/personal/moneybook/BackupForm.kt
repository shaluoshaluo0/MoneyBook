package com.personal.moneybook

import android.content.Intent
import android.app.Activity
import android.os.Build
import android.os.storage.StorageManager
import androidx.activity.result.ActivityResult
import android.net.Uri
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import com.personal.moneybook.data.*
import kotlinx.coroutines.*

@Composable
internal fun BackupForm(page: String, exchange: Exchange, reload: suspend () -> Unit, onBusy: (Boolean) -> Unit) {
    val context = LocalContext.current
    val service = remember { LocalBackup(context,exchange) }
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    SideEffect { onBusy(busy) }
    var info by remember { mutableStateOf("") }
    var archive by remember { mutableStateOf<Archive?>(null) }
    var stage by remember { mutableIntStateOf(0) }
    var prefs by remember { mutableStateOf(Preferences()) }
    var tree by rememberSaveable { mutableStateOf(service.local.getString("tree",null)) }
    var folder by remember { mutableStateOf("尚未选择目录") }
    var revision by remember { mutableIntStateOf(0) }
    DisposableEffect(service) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> revision++ }
        service.local.registerOnSharedPreferenceChangeListener(listener)
        onDispose { service.local.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    LaunchedEffect(tree, revision) {
        tree?.let {
            folder = withContext(Dispatchers.IO) {
                runCatching {
                    val uri = Uri.parse(it)
                    service.validateTree(uri)
                    context.savedFile(treeRoot(uri),true).location
                }
                    .getOrDefault("目录已失效，请重新选择")
            }
        }
    }
    var retention by remember { mutableStateOf("5") }
    var frequency by remember { mutableStateOf("关闭") }
    LaunchedEffect(exchange) {
        prefs = exchange.db.exchangeDao().settings() ?: Preferences()
        frequency = prefs.frequency
        retention = prefs.retention.toString()
    }
    fun task(work: suspend () -> String) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                info = withContext(Dispatchers.IO) { work() }
            } catch (e: DirectoryFailure) {
                info = e.message.orEmpty()
            } catch (_: Exception) {
                info = "操作失败，请核对备份版本、文件完整性、目录权限及可用空间"
            } finally { busy = false }
        }
    }
    BackHandler(busy) {}
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { file ->
        if (file != null) task { service.manual(file); "完整数据备份成功\n\n"+context.savedFile(file).description() }
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { file ->
        if (file != null) task {
            val verified = service.load(file)
            withContext(Dispatchers.Main) { archive = verified }
            ""
        }
    }
    fun replace(chosen: Archive?, file: Uri?) = task {
        var extra = ""
        try {
            service.replace(chosen,file) { extra = "\n\n已创建备份\n$it" }
            reload()
            (if (chosen == null) "已恢复初始状态" else "恢复完成。请重新授权自动备份目录并保存设置。")+extra
        } catch (_: Exception) {
            "操作未全部完成，请检查数据、备份文件及目录权限。"+extra
        }
    }
    var waiting by remember { mutableStateOf(false) }
    val safety = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { file ->
        val chosen = archive
        archive = null
        val proceed = waiting && file != null && (chosen != null || page == "清除全部数据")
        waiting = false
        if (proceed && file != null) replace(chosen,file)
    }
    fun backupFirst(kind: String) {
        waiting = true
        safety.launch(context.outputName(kind))
    }
    var selecting by rememberSaveable { mutableStateOf(false) }
    var pendingDirectory by remember { mutableStateOf<ActivityResult?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (selecting) {
            selecting = false
            when {
                result.resultCode == Activity.RESULT_CANCELED -> info = "已取消选择，原设置未更改。"
                result.directoryUri() == null -> info = "系统未返回有效目录，原设置未更改。"
                else -> pendingDirectory = result
            }
        }
    }
    fun pickDirectory() {
        if (selecting || busy || pendingDirectory != null) return
        selecting = true
        try {
            // 只有系统返回并由用户确认的目录可以保存。
            val intent = if (Build.VERSION.SDK_INT >= 29) {
                requireNotNull(context.getSystemService(StorageManager::class.java))
                    .primaryStorageVolume.createOpenDocumentTreeIntent()
            } else Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
            picker.launch(intent)
        } catch (_: Exception) {
            selecting = false
            info = "无法启动系统目录选择器，请检查文件管理器是否可用。原设置未更改。"
        }
    }
    pendingDirectory?.let { result ->
        val uri = result.directoryUri()
        var location by remember(result) { mutableStateOf("正在读取目录名称…") }
        LaunchedEffect(result) {
            location = withContext(Dispatchers.IO) {
                uri?.let { context.savedFile(treeRoot(it),true).location } ?: "无效目录"
            }
        }
        AlertDialog(onDismissRequest = { pendingDirectory = null },
            title = { Text("确认备份目录") },
            text = { Text("系统返回的目录：\n"+location+
                "\n\n如果没有主动选择，请取消。确认后仍需保存设置。",Modifier.verticalScroll(rememberScrollState())) },
            dismissButton = { TextButton({
                pendingDirectory = null
            }) { Text("取消") } },
            confirmButton = { TextButton({
                pendingDirectory = null
                task {
                    val candidate = requireNotNull(service.receiveDirectory(result))
                    withContext(Dispatchers.Main) { tree = candidate; revision++ }
                    "目录已验证，保存设置后生效"
                }
            }) { Text("确认使用") } })
    }
    if (busy) { LinearProgressIndicator(); return }
    Text("完整备份为未加密 ZIP，请妥善保管。")
    if (page == "完整数据备份" || page == "清除全部数据") {
        OutlinedButton({ save.launch(context.outputName("完整备份")) }) { Text("创建完整备份") }
    }
    when (page) {
        "完整数据恢复" -> Button({ restore.launch(arrayOf("*/*")) }) { Text("选择备份文件") }
        "自动备份设置" -> {
            Choice("周期",frequency,listOf("关闭","每天","每周","每月")) { frequency = it }
            Text("系统可能延后执行。恢复或更换设备后需重新授权目录并保存设置。")
            Text(folder)
            val saved = service.local.getString("tree",null)
            if (saved != tree) Text("新目录尚未保存，自动备份仍使用原设置。")
            val canPick = !selecting && pendingDirectory == null
            OutlinedButton(::pickDirectory, enabled = canPick) {
                Text(if (saved != null && Build.VERSION.SDK_INT >= 29) "从内部存储根目录重新选择" else "选择备份目录")
            }
            OutlinedTextField(retention,{ retention = it },label = { Text("保留数量（1 至 100）") })
            val count = retention.toIntOrNull() ?: 0
            Button({
                task {
                    service.saveSettings(tree,frequency,count)
                    "设置已保存"
                }
            },enabled=count in 1..100 && (frequency=="关闭" || tree != null)) { Text("保存设置") }
            Button({ task { "完整数据备份成功\n\n"+service.auto(true) } },enabled=tree != null && tree == service.local.getString("tree",null)) { Text("立即备份") }
            val last = service.local.getLong("last",0).takeIf { it > 0 }?.let {
                java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault())
                    .toLocalDateTime().withNano(0).toString().replace('T',' ')
            }
            Text("最近成功："+(last?.plus("\n"+service.local.getString("result","").orEmpty()) ?: "暂无"))
            Text("未解决的备份错误："+service.local.getString("error","暂无"))
        }
        "清除全部数据" -> {
            Text("将清空所有账本、账单、账户、分类、导入记录和偏好，重建初始账本。外部文件保留。")
            Button({ stage=1 },colors=ButtonDefaults.buttonColors(containerColor=MaterialTheme.colorScheme.error)) { Text("清除全部数据") }
        }
    }
    if (stage > 0) AlertDialog(onDismissRequest = { stage=0 },title = { Text(if (stage==1) "清除全部数据？" else "最后确认") },
        text = { Text(if (stage==1) "全部本地账务数据和设置将被清除，自动备份将关闭。无法撤销。" else "清除全部数据前是否备份当前数据？") },
        confirmButton = {
            Row {
                TextButton({ stage=0 }) { Text("取消") }
                if (stage==1) TextButton({ stage=2 }) { Text("继续") }
                else {
                    TextButton({ stage=0; backupFirst("清除数据前备份") }) { Text("备份并清除") }
                    TextButton({ stage=0; replace(null,null) }) { Text("直接清除",color=MaterialTheme.colorScheme.error) }
                }
            }
        })
    if (!waiting) archive?.let { item ->
        AlertDialog(onDismissRequest = { archive=null },title = { Text("恢复完整数据") },
            text = { Text("恢复完整数据将覆盖当前 App 中的所有数据。\n\n恢复完整数据前是否备份当前数据？") },
            confirmButton = {
                Row {
                    TextButton({ archive=null }) { Text("取消") }
                    TextButton({ backupFirst("恢复数据前备份") }) { Text("是") }
                    TextButton({ archive=null; replace(item,null) }) { Text("否") }
                }
            })
    }
    if (info.isNotEmpty()) AlertDialog(onDismissRequest = { info="" },text = { Text(info,Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = { TextButton({ info="" }) { Text("确定") } })
}
