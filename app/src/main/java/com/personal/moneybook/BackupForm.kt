package com.personal.moneybook

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
    var tree by remember { mutableStateOf(service.local.getString("tree",null)) }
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
            } catch (_: Exception) {
                info = "操作失败，请核对备份版本、文件完整性、目录权限及可用空间"
            } finally { busy = false }
        }
    }
    BackHandler(busy) {}
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { file ->
        if (file != null) task { service.manual(file); "备份成功，已回读验证" }
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { file ->
        if (file != null) task {
            val verified = service.load(file)
            withContext(Dispatchers.Main) { archive = verified }
            ""
        }
    }
    val safety = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { file ->
        val chosen = archive
        archive = null
        if (file != null && chosen != null) task {
            service.replace(chosen,file)
            reload()
            "恢复完成。恢复前备份保存在您选择的文件中：$file。请重新授权自动备份目录并保存设置。"
        }
    }
    val directory = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) task {
            context.contentResolver.takePersistableUriPermission(uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            service.local.edit().putString("tree",uri.toString()).apply()
            withContext(Dispatchers.Main) { tree = uri.toString() }
            "已授权目录"
        }
    }
    if (busy) { LinearProgressIndicator(); return }
    Text("完整备份为未加密 ZIP，请妥善保管。")
    if (page == "完整数据备份" || page == "清除全部数据") {
        OutlinedButton({ save.launch("MoneyBook_Backup_"+stamp()+".zip") }) { Text("创建完整备份") }
    }
    when (page) {
        "完整数据恢复" -> Button({ restore.launch(arrayOf("*/*")) }) { Text("选择备份文件") }
        "自动备份设置" -> {
            Choice("周期",frequency,listOf("关闭","每天","每周","每月")) { frequency = it }
            Text("系统可能延后执行。恢复或更换设备后需重新授权目录并保存设置。")
            Text(tree ?: "尚未授权目录，自动任务未启用")
            OutlinedButton({ directory.launch(null) }) { Text("选择备份目录") }
            OutlinedTextField(retention,{ retention = it },label = { Text("保留数量（1 至 100）") })
            val count = retention.toIntOrNull() ?: 0
            Button({
                task {
                    exchange.configure { it.copy(frequency=frequency,retention=count) }
                    service.schedule(frequency != "关闭")
                    "设置已保存"
                }
            },enabled=count in 1..100 && (frequency=="关闭" || tree != null)) { Text("保存设置") }
            Button({ task { service.auto(true); "备份已验证" } },enabled=tree != null) { Text("立即备份") }
            Text("最近成功："+service.local.getLong("last",0).takeIf { it > 0 }?.let { java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault()).toLocalDateTime().withNano(0).toString().replace('T',' ') }.orEmpty())
            Text(service.local.getString("error","暂无失败记录").orEmpty())
        }
        "清除全部数据" -> {
            Text("将清空所有账本、账单、账户、分类、导入记录和偏好，重建初始账本。外部文件保留。")
            Button({ stage=1 },colors=ButtonDefaults.buttonColors(containerColor=MaterialTheme.colorScheme.error)) { Text("清除全部数据") }
        }
    }
    if (stage > 0) AlertDialog(onDismissRequest = { stage=0 },title = { Text(if (stage==1) "清除全部数据？" else "最后确认") },
        text = { Text("全部本地账务数据和设置将被清除，自动备份将关闭。无法撤销。") },
        confirmButton = { TextButton({
            if (stage==1) stage=2 else {
                stage=0
                task { service.replace(null,null); reload(); "已恢复初始状态" }
            }
        }) { Text(if (stage==1) "继续" else "确认清除",color=MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton({ stage=0 }) { Text("取消") } })
    archive?.let { item ->
        AlertDialog(onDismissRequest = { archive=null },title = { Text("覆盖恢复？") },
            text = { Text(item.summary()+"\n当前数据将被替换。下一步请选择恢复前备份的新文件位置，取消或备份失败将终止恢复。") },
            confirmButton = { TextButton({ safety.launch("MoneyBook_Before_"+stamp()+".zip") }) { Text("确认覆盖并备份当前数据") } },
            dismissButton = { TextButton({ archive=null }) { Text("取消") } })
    }
    if (info.isNotEmpty()) AlertDialog(onDismissRequest = { info="" },text = { Text(info) },
        confirmButton = { TextButton({ info="" }) { Text("确定") } })
}
