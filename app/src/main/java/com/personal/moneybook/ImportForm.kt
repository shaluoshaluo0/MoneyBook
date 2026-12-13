package com.personal.moneybook

import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.personal.moneybook.data.*
import kotlinx.coroutines.*
import java.io.ByteArrayOutputStream

internal fun java.io.InputStream.bounded(limit: Int): ByteArray {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(16384)
    while (true) {
        val n = read(buffer)
        if (n < 0) break
        require(out.size()+n <= limit) { "文件过大，请拆分后再试" }
        out.write(buffer,0,n)
    }
    return out.toByteArray()
}

@Composable
internal fun ImportForm(exchange: Exchange, ledger: Long, onBusy: (Boolean) -> Unit) {
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    SideEffect { onBusy(busy) }
    var msg by remember { mutableStateOf("") }
    var data by remember { mutableStateOf<Snapshot?>(null) }
    var rows by remember { mutableStateOf<List<BillCsv.Record>>(emptyList()) }
    var name by remember { mutableStateOf("") }
    var encoding by remember { mutableStateOf("自动") }
    var short by remember { mutableStateOf(false) }
    var mapping by remember { mutableStateOf(mapOf<String,Int>()) }
    var order by remember { mutableStateOf("未选择") }
    var epoch by remember { mutableStateOf("1900") }
    var keep by remember { mutableStateOf(false) }
    var own by remember { mutableStateOf(false) }
    var aliases by remember { mutableStateOf(mapOf<List<String>,String>()) }
    var preview by remember { mutableStateOf<Preview?>(null) }
    var acknowledged by remember { mutableStateOf(false) }
    var zero by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    var records by remember { mutableStateOf(false) }
    var details by remember { mutableStateOf<List<String>?>(null) }
    var removal by remember { mutableStateOf<Removal?>(null) }
    fun runTask(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try { block() }
            catch (e: Exception) {
                msg = if (e is IllegalArgumentException && e.message?.any { it in '一'..'龥' } == true)
                    e.message!! else "操作失败，请检查文件编码、数据格式、余额范围和存储空间"
            } finally { busy = false }
        }
    }
    suspend fun refresh() { data = withContext(Dispatchers.IO) { exchange.snapshot() } }
    LaunchedEffect(exchange) { runTask { refresh() } }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runTask {
            order = "未选择"
            epoch = "1900"
            val (file,parsed) = withContext(Dispatchers.IO) {
                val file = resolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use {
                    if (it.moveToFirst()) it.getString(0) else null
                } ?: uri.lastPathSegment.orEmpty()
                val bytes = checkNotNull(resolver.openInputStream(uri)).use { it.bounded(12*1024*1024) }
                val text = if (encoding == "自动") runCatching { BillCsv.decode(bytes,"UTF-8") }
                    .getOrElse { BillCsv.decode(bytes,"GB18030") } else BillCsv.decode(bytes,encoding)
                val parsed = BillCsv.read(text.reader()).take(60002).toList()
                require(parsed.size in 2..60001) { "请提供 1 至 60000 笔账单" }
                file to parsed
            }
            name = file
            rows = parsed
            aliases = emptyMap()
            val headers = parsed.first().fields
            short = headers.sorted() == BillCsv.simple.sorted()
            mapping = BillCsv.standard.filter { h -> headers.count { it == h } == 1 }.associateWith { headers.indexOf(it) }
            acknowledged = false
            keep = false
            own = false
        }
    }
    if (busy) { LinearProgressIndicator(Modifier.fillMaxWidth()); return }
    val snapshot = data
    if (snapshot == null) {
        Text(msg.ifBlank { "正在读取账本" })
        TextButton({ runTask { refresh() } }) { Text("重试") }
        return
    }
    val plan = preview
    val header = if (short) BillCsv.simple else BillCsv.standard
    fun analyze() = runTask {
        preview = null
        val result = withContext(Dispatchers.IO) {
            exchange.preview(ledger,name,rows,mapping.filterKeys { it in header },
                when (order) { "月/日" -> true; "日/月" -> false; else -> null },
                when (epoch) { "1904" -> true; "1900" -> false; else -> null },keep,own,aliases)
        }
        preview = result
        zero = result.batch.zeros > 0 && !acknowledged
    }
    fun cancel() { rows = emptyList(); preview = null; zero = false; confirm = false }
    val samples = remember(rows, mapping, short) {
        val dateIndex = mapping["日期时间"] ?: -1
        val textIndices = listOf("一级分类","二级分类","账户","备注").filter { it in header }.mapNotNull { mapping[it] }
        val serial = rows.asSequence().drop(1).mapNotNull { it.fields.getOrNull(dateIndex) }.firstOrNull(BillCsv::isSerial)
        val protected = rows.asSequence().drop(1).flatMap { row ->
            textIndices.asSequence().mapNotNull { row.fields.getOrNull(it) }
        }.firstOrNull { BillCsv.restore(it) != it }
        serial to protected
    }
    @Composable fun specialOptions() {
        samples.first?.let { value ->
            Choice("Excel 日期系统",epoch,listOf("1900","1904")) { epoch = it; if (plan != null) analyze() }
            Text("$value → "+runCatching { BillCsv.date(value,excel1904=epoch=="1904").toString() }.getOrDefault("日期无效"))
        }
        samples.second?.let { value ->
            Row { Checkbox(own,{ own = it; aliases = emptyMap(); if (plan != null) analyze() }); Text("还原公式保护文本（仅适用于本应用导出的 CSV）") }
            Text("如果文件由本应用导出，可勾选此项以还原原始文本。")
            Text("预览："+if (own) BillCsv.restore(value) else value)
        }
    }
    if (plan != null) {
        specialOptions()
        Text(plan.batch.summary()+"\n有效 "+(plan.batch.total-plan.batch.errors-plan.batch.zeros)+"，疑似重复 "+plan.duplicateCount+"\n"+plan.totals)
        Text("目标账本："+plan.before.ledgers.single { it.id == ledger }.name)
        TextButton({ details = plan.lines }) { Text("核对原始数据、日期、重复及错误行") }
        fun remap(path: List<String>, value: String) {
            aliases = aliases + (path to value)
            analyze()
        }
        for (a in plan.accounts) {
            val options = snapshot.accounts.filter { it.ledgerId == ledger && it.currencyCode == a.currencyCode }.map { it.name }
            Text("新建账户 "+a.name+" "+a.currencyCode+"，期初为零")
            if (options.isNotEmpty() && !short) Choice("映射账户",a.name,options) { remap(listOf("账户",a.currencyCode,a.name),it) }
        }
        for (c in plan.categories) {
            val parent = (snapshot.categories+plan.categories).find { it.id == c.parentId }
            val path = listOfNotNull(c.kind,parent?.name,c.name)
            Text("新建"+(if (c.kind == "income") "收入" else "支出")+"分类 "+path.drop(1).joinToString("/"))
            val options = snapshot.categories.filter { it.kind == c.kind && it.parentId == c.parentId }.map { it.name }
            if (options.isNotEmpty()) Choice("映射分类",c.name,options) { remap(path,it) }
        }
        TextButton({ preview = null; aliases = emptyMap() }) { Text("重新配置") }
        Button({ confirm = true },enabled = plan.bills.isNotEmpty() && !zero) { Text("确认导入") }
        TextButton({ cancel() }) { Text("取消导入") }
        if (zero && details == null) AlertDialog(onDismissRequest = { cancel() },title = { Text("检测到零金额账单") },
            text = { Column {
                Text("本次导入检测到 "+plan.batch.zeros+" 条零金额账单。\n是否跳过零金额账单，继续导入？")
                TextButton({ details = plan.lines.filter { it.endsWith("零金额") } }) { Text("查看零金额账单") }
            } },confirmButton = { TextButton({ acknowledged = true; zero = false }) { Text("跳过并继续") } },
            dismissButton = { TextButton({ cancel() }) { Text("取消导入") } })
        if (confirm) AlertDialog(onDismissRequest = { confirm = false },text = { Text(plan.batch.summary()) },
            confirmButton = { TextButton({
                confirm = false
                runTask {
                    val id = withContext(Dispatchers.IO) { exchange.commit(plan) }
                    cancel()
                    msg = "批次 $id 导入成功\n"+plan.batch.summary()
                    refresh()
                }
            }) { Text(if (plan.batch.errors > 0) "跳过错误并导入" else "导入") } },
            dismissButton = { TextButton({ confirm = false }) { Text("取消") } })
    } else if (rows.isNotEmpty()) {
        Text(name+"\n"+rows[1].fields.joinToString(" | "))
        Choice("模板",if (short) "简易" else "标准",listOf("标准","简易")) { short = it == "简易"; own = false; epoch = "1900" }
        val options = rows.first().fields.mapIndexed { i,v -> (i+1).toString()+" · "+v }
        for (key in header) Choice(key,options.getOrNull(mapping[key] ?: -1) ?: "请选择",options) {
            own = false; epoch = "1900"
            mapping = mapping + (key to options.indexOf(it))
        }
        Choice("歧义日期",order,listOf("未选择","月/日","日/月")) { order = it }
        specialOptions()
        Row { Checkbox(keep,{ keep = it }); Text("保留疑似重复账单") }
        Button({ analyze() }) { Text("预览导入") }
        TextButton({ cancel() }) { Text("取消导入") }
    } else {
        Choice("编码",encoding,listOf("自动","UTF-8","GB18030")) { encoding = it }
        Button({ open.launch(arrayOf("*/*")) }) { Text("选择 CSV 文件") }
        Text("当前导入账单 "+snapshot.sources.size+" 笔，导入创建账户 "+snapshot.wallets.size+" 个，分类 "+snapshot.labels.size+" 个")
        OutlinedButton({ records = !records }) { Text("查看导入记录") }
        if (records) for (batch in snapshot.batches.filterNot { it.closed }) {
            val count = snapshot.sources.count { it.batchId == batch.id }
            Text("批次 "+batch.id+" · 当前 $count 笔\n"+batch.summary())
            TextButton({ runTask {
                details = withContext(Dispatchers.Default) {
                    val ids = snapshot.sources.filter { it.batchId == batch.id }.map { it.id }.toSet()
                    snapshot.bills.filter { it.id in ids }.map {
                        java.time.LocalDate.ofEpochDay(it.occurredAtEpochDay).toString()+" "+it.currencyCode+" "+
                            MoneyAmount.format(if (it.kind=="income") it.amountMinor else -it.amountMinor,it.currencyCode)+" "+it.note
                    }
                }
            } }) { Text("查看批次账单") }
            TextButton({ runTask { removal = withContext(Dispatchers.Default) { snapshot.removal(batch.id) } } }) { Text("删除指定批次") }
        }
        TextButton({ runTask { removal = withContext(Dispatchers.Default) { snapshot.removal(null) } } }) {
            Text("清除全部导入数据",color = MaterialTheme.colorScheme.error)
        }
    }
    removal?.let { target ->
        AlertDialog(onDismissRequest = { removal = null },title = { Text("确认清除导入数据？") },
            text = { Text((snapshot.batches.singleOrNull { it.id in target.batches }?.summary() ?: "全部导入批次")+
                "\n"+target.report()+"\n保留手动数据。此操作不可直接撤销。") },
            confirmButton = { TextButton({
                removal = null
                runTask { withContext(Dispatchers.IO) { exchange.remove(target) }; msg = target.report(); refresh() }
            }) { Text("确认清除") } },dismissButton = { TextButton({ removal = null }) { Text("取消") } })
    }
    details?.let { list ->
        AlertDialog(onDismissRequest = { details = null },text = { LazyColumn(Modifier.heightIn(max=420.dp)) {
            items(list) { Text(it); HorizontalDivider() }
        } },confirmButton = { TextButton({ details = null }) { Text("返回") } })
    }
    if (msg.isNotEmpty()) AlertDialog(onDismissRequest = { msg = "" },text = { Text(msg) },
        confirmButton = { TextButton({ msg = "" }) { Text("确定") } })
}
