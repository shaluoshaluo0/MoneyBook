package com.personal.moneybook

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import com.personal.moneybook.data.*
import kotlinx.coroutines.*
import java.io.Writer
import java.time.*
import java.time.format.DateTimeFormatter

internal fun stamp() = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss",java.util.Locale.ROOT))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DataPage(state: DashboardState, exchange: Exchange, reload: suspend () -> Unit, initialPage: String = "数据管理", close: () -> Unit) {
    var page by rememberSaveable { mutableStateOf(initialPage) }
    var childBusy by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var success by remember { mutableStateOf("") }
    var shared by remember { mutableStateOf<Uri?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<Pair<Boolean,(Writer) -> Int>?>(null) }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        val job = pending
        pending = null
        if (uri != null && job != null) scope.launch {
            busy = true
            try {
                val (count,location) = withContext(Dispatchers.IO) {
                    val digest = java.security.MessageDigest.getInstance("SHA-256")
                    val stream = checkNotNull(context.contentResolver.openOutputStream(uri,"wt"))
                    val size = java.security.DigestOutputStream(stream,digest).bufferedWriter().use(job.second)
                    val expected = digest.digest()
                    java.security.DigestInputStream(checkNotNull(context.contentResolver.openInputStream(uri)),digest).use {
                        val buffer = ByteArray(32768)
                        while (it.read(buffer) >= 0) Unit
                    }
                    check(expected.contentEquals(digest.digest()))
                    size to context.savedFile(uri).description()
                }
                if (job.first) {
                    shared = uri
                    success = "已导出 $count 笔账单。\n\n$location"
                } else message = "模板已保存\n\n$location"
            } catch (_: Exception) {
                message = "保存失败，请检查目录授权和剩余空间"
            } finally { busy = false }
        }
    }
    fun back() {
        if (!busy && !childBusy) {
            if (page == "数据管理" || initialPage == "自动备份设置" && page == initialPage) close() else page = "数据管理"
        }
    }
    BackHandler { back() }
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        CenterAlignedTopAppBar(
            title = { Text(page) },
            navigationIcon = { IconButton(onClick = ::back) { Icon(Icons.Default.ArrowBack,"返回") } },
            windowInsets = WindowInsets(0,0,0,0)
        )
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        else key(page) {
            Column(Modifier.fillMaxSize().testTag("data_scroll").verticalScroll(rememberScrollState()).padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when (page) {
                    "数据管理" -> {
                        for (item in listOf("CSV 账单导入","CSV 账单导出","完整数据备份","完整数据恢复","自动备份设置","清除全部数据")) {
                            OutlinedButton({ page = item },Modifier.fillMaxWidth()) { Text(item) }
                        }
                    }
                    "CSV 账单导入" -> {
                    for (short in listOf(false,true)) {
                        val label = if (short) "简易" else "标准"
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text(label+"导入模板",Modifier.weight(1f),style = MaterialTheme.typography.titleMedium)
                        OutlinedButton({
                            pending = Pair(false) { out: Writer -> BillCsv.template(out,short); 0 }
                            save.launch(label+"账单导入模板.csv")
                        }) { Text("下载模板") }
                        }
                        Text(if (short) "仅需填写 4 个账单字段，默认账户为钱包，币种为 CNY" else "支持完整的 8 个账单字段")
                        HorizontalDivider()
                    }
                    state.ledgerId?.let { ImportForm(exchange,it) { active -> childBusy = active } }
                    }
                    "完整数据备份","完整数据恢复","自动备份设置","清除全部数据" -> BackupForm(page,exchange,reload) { active -> childBusy = active }
                    else -> {
                        ExportForm(state,exchange) { block ->
                            pending = true to block
                            save.launch(context.outputName("账单"))
                        }
                        shared?.let { file ->
                            TextButton({
                                val send = Intent(Intent.ACTION_SEND).setType("text/csv")
                                    .putExtra(Intent.EXTRA_STREAM,file).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                runCatching { context.startActivity(Intent.createChooser(send,"分享账单")) }
                                    .onFailure { message = "无法分享，请检查文件授权" }
                            }) { Text("分享上次导出的文件") }
                        }
                    }
                }
            }
        }
    }
    if (success.isNotEmpty()) AlertDialog(onDismissRequest = {},title = { Text("CSV 导出成功") },
        text = { Text("$success\n\nCSV 本身不具备 Excel 单元格格式属性，因此 Excel 或 WPS 打开文件后可能自动改变日期的显示形式。\n\nApp 只能保证导出的 CSV 文本符合用户选择的格式。",Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = { TextButton({ success = "" }) { Text("确定") } })
    if (message.isNotEmpty()) AlertDialog(onDismissRequest = { message = "" },text = { Text(message,Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = { TextButton({ message = "" }) { Text("确定") } })
}

@Composable
internal fun Choice(label: String, value: String, options: List<String>, choose: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton({ open = true }) { Text("$label　$value ▾") }
        DropdownMenu(open,{ open = false }) {
            options.forEach { item -> DropdownMenuItem({ Text(item) },{ open = false; choose(item) }) }
        }
    }
}

@Composable
private fun ExportForm(state: DashboardState, exchange: Exchange, save: ((Writer) -> Int) -> Unit) {
    val scope = rememberCoroutineScope()
    var pattern by remember { mutableStateOf(CsvExport.formats.first()) }
    var custom by remember { mutableStateOf(pattern !in CsvExport.formats) }
    LaunchedEffect(exchange) {
        pattern = exchange.db.exchangeDao().settings()?.pattern ?: CsvExport.formats.first()
        custom = pattern !in CsvExport.formats
    }
    var range by remember { mutableStateOf("全部") }
    var from by remember { mutableStateOf("") }
    var until by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("全部") }
    var accounts by remember { mutableStateOf(state.accounts.map { it.id }.toSet()) }
    var codes by remember { mutableStateOf(state.accounts.map { it.currencyCode }.toSet()) }
    var cats by remember { mutableStateOf(state.categories.map { it.id }.toSet()) }
    Choice("日期",range,listOf("全部","年度","月份","自定义")) { range = it; from = "" }
    if (range != "全部") OutlinedTextField(from,{ from = it },label = {
        Text(when (range) { "年度" -> "年份，如 2026"; "月份" -> "月份，如 2026-12"; else -> "开始日，如 2026-12-01" })
    })
    if (range == "自定义") OutlinedTextField(until,{ until = it },label = { Text("结束日，如 2026-12-31") })
    Choice("类型",type,listOf("全部","收入","支出")) { type = it }
    Text("账户")
    state.accounts.forEach { a ->
        Row { Checkbox(a.id in accounts,{ accounts = if (it) accounts+a.id else accounts-a.id }); Text(a.name+" "+a.currencyCode) }
    }
    Text("币种")
    state.accounts.map { it.currencyCode }.distinct().forEach { code ->
        Row { Checkbox(code in codes,{ codes = if (it) codes+code else codes-code }); Text(code) }
    }
    @Composable fun group(label: String, ids: Set<Long>) {
        val checked = when {
            cats.containsAll(ids) -> ToggleableState.On
            ids.none { it in cats } -> ToggleableState.Off
            else -> ToggleableState.Indeterminate
        }
        fun toggle() { cats = if (checked == ToggleableState.On) cats-ids else cats+ids }
        Row { TriStateCheckbox(checked,::toggle); TextButton(::toggle) { Text(label) } }
    }
    group("全部分类",state.categories.map { it.id }.toSet())
    for (parent in state.categories.filter { it.parentId == null }) key(parent.id) {
        val children = state.categories.filter { it.parentId == parent.id }
        var open by remember { mutableStateOf(false) }
        Row {
            TextButton({ open = !open }) { Text(if (open) "收起" else "展开") }
            group((if (parent.kind == "income") "收入 · " else "支出 · ")+parent.name,children.map { it.id }.toSet()+parent.id)
        }
        if (open) Column(Modifier.padding(start = 32.dp)) {
            group("仅导出一级分类",setOf(parent.id))
            children.forEach { group(it.name,setOf(it.id)) }
        }
    }
    var simple by rememberSaveable { mutableStateOf(false) }
    Choice("导出模板",if (simple) "简易" else "标准",listOf("标准","简易")) { simple = it == "简易" }
    if (simple) Text("仅含日期时间、一级分类、金额和备注。支出为负，收入为正。省略二级分类、账户和币种，回导统一记入人民币钱包，不换算汇率。外币请用标准模板。日期精度取决于所选格式。")
    Choice("格式",if (custom) "自定义" else pattern,CsvExport.formats+"自定义") {
        custom = it == "自定义"
        if (!custom) pattern = it
    }
    if (custom) OutlinedTextField(pattern,{ pattern = it },label = { Text("日期时间格式") })
    val sample = runCatching { LocalDateTime.now().format(CsvExport.formatter(pattern)) }.getOrNull()
    Text(sample ?: "格式无效")
    val compatible = !simple || pattern in CsvExport.formats ||
        pattern.matches(Regex("""yyyy(?:([-/.])M{1,2}\1d{1,2}|年M{1,2}月d{1,2}日)( H{1,2}:mm(:ss)?)?"""))
    if (!compatible) Text("简易导入无法识别此格式，请选择预设格式或使用 yyyy-M-d H:mm:ss 等兼容格式。")
    val filter = runCatching {
        val (a,b) = when (range) {
            "年度" -> Year.parse(from).let { it.atDay(1) to it.atMonth(12).atEndOfMonth() }
            "月份" -> YearMonth.parse(from).let { it.atDay(1) to it.atEndOfMonth() }
            "自定义" -> LocalDate.parse(from) to LocalDate.parse(until)
            else -> LocalDate.MIN to LocalDate.MAX
        }
        require(a <= b)
        CsvFilter(a,b,when (type) { "收入" -> "income"; "支出" -> "expense"; else -> null },accounts,codes,cats)
    }.getOrNull()
    var rows by remember(state.transactions,filter) { mutableStateOf<List<TransactionRow>?>(null) }
    LaunchedEffect(state.transactions,filter) {
        rows = withContext(Dispatchers.Default) { filter?.let { state.transactions.filter(it::accepts) } }
    }
    Text(if (filter == null) "请检查日期范围" else "当前账本符合条件的账单 "+(rows?.size ?: "计算中"))
    Button({
        val snapshot = rows.orEmpty()
        val format = pattern
        scope.launch { exchange.configure { it.copy(pattern=format) } }
        val short = simple
        save { CsvExport.write(it,snapshot,state.categories,format,short); snapshot.size }
    },enabled = compatible && sample != null && filter != null && !rows.isNullOrEmpty()) { Text("导出 CSV") }
}
