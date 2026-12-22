package com.personal.moneybook

import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.draw.rotate
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.personal.moneybook.data.*
import java.time.LocalDate
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import java.time.YearMonth
import androidx.compose.foundation.lazy.itemsIndexed

private class EntryList(val rows: List<TransactionRow>) {
    val summaries = totals(rows)
    val groups = rows.groupBy { it.occurredAtEpochDay }
    val daily = groups.mapValues { (_, bills) -> totals(bills) }
}

// 只订阅本项是否进入按钮区域，其他行跨界时不触发本项重新排版。
@Composable
private fun buttonInset(list: LazyListState, key: Any, clearance: Int): Boolean {
    if (clearance == 0) return false
    return remember(list, key, clearance) {
        derivedStateOf(structuralEqualityPolicy()) {
            val layout = list.layoutInfo
            val visible = layout.visibleItemsInfo
            val limit = layout.viewportEndOffset - clearance
            for (i in visible.lastIndex downTo 0) {
                val item = visible[i]
                if (item.offset + item.size <= limit) break
                if (item.key == key) return@derivedStateOf true
            }
            false
        }
    }.value
}

private val entryQuerySaver = androidx.compose.runtime.saveable.listSaver<EntryQuery, Any>(
    save = { q -> listOf(q.text, q.kind.orEmpty(), q.category ?: 0L, q.account ?: 0L,
        q.min?.toPlainString().orEmpty(), q.max?.toPlainString().orEmpty(),
        q.period?.start?.toString().orEmpty(), q.period?.end?.toString().orEmpty()) },
    restore = { fields ->
        EntryQuery(fields[0] as String, (fields[1] as String).ifEmpty { null },
            (fields[2] as Long).takeIf { it != 0L }, (fields[3] as Long).takeIf { it != 0L },
            (fields[4] as String).toBigDecimalOrNull(), (fields[5] as String).toBigDecimalOrNull(),
            if (fields[6] == "") null else ScopeFilter(PeriodMode.CUSTOM,
                LocalDate.parse(fields[6] as String),LocalDate.parse(fields[7] as String)))
    }
)

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun EntriesPage(
    state: DashboardState, month: YearMonth?, selectMonth: (YearMonth?) -> Unit,
    modifier: Modifier,
    onEdit: (TransactionRow) -> Unit, onDelete: suspend (Set<Long>) -> Unit, selectionChanged: (Boolean) -> Unit = {}, messages: SnackbarHostState? = null, onAdd: (() -> Unit)? = null
) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    var pickerMode by rememberSaveable { mutableIntStateOf(-1) }
    var customStart by rememberSaveable { mutableStateOf<Long?>(null) }
    var customEnd by rememberSaveable { mutableStateOf<Long?>(null) }
    val custom = customStart?.let {
        ScopeFilter(PeriodMode.CUSTOM, LocalDate.ofEpochDay(it), LocalDate.ofEpochDay(checkNotNull(customEnd)))
    }
    var yearOnly by rememberSaveable { mutableStateOf<Int?>(null) }
    fun setMonth(value: YearMonth?) {
        yearOnly = null
        customStart = null
        customEnd = null
        selectMonth(value)
    }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable(stateSaver = entryQuerySaver) { mutableStateOf(EntryQuery()) }
    var advanced by remember { mutableStateOf(false) }
    androidx.activity.compose.BackHandler(searching) { searching = false }
    val categories = remember(state.categories) { state.categories.associateBy { it.id } }
    val search = query.takeIf { searching }
    val range = custom ?: yearOnly?.let { ScopeFilter.year(LocalDate.of(it, 1, 1)) }
    val source = state.transactions
    val searchCategories = if (search == null) emptyMap() else categories
    val build = remember(state.ledgerId, source, month, range, search, searchCategories) {
        val days = range?.let { it.start.toEpochDay()..it.end.toEpochDay() }
        val calculate: () -> EntryList = {
            EntryList(when {
                search != null -> search.filter(source, searchCategories)
                days != null -> source.within(days)
                else -> entriesFor(source, month)
            })
        }
        calculate
    }
    // 小列表同步更新。大列表取消过期任务，筛选变化时不显示上一范围的金额。
    val result = if (source.size < 512) remember(build) { build() } else {
        var ready by remember(state.ledgerId, month, range, search) { mutableStateOf<EntryList?>(null) }
        LaunchedEffect(build) { ready = withContext(Dispatchers.Default) { build() } }
        ready
    }
    var hidden by rememberSaveable { mutableStateOf(false) }
    // 大列表首帧避免先布局一套空汇总和列表再替换。搜索输入框需一直保留焦点。
    if (result == null && !searching) {
        Box(modifier.fillMaxSize().silverWash(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }
    val rows = result?.rows.orEmpty()
    val summaries = result?.summaries.orEmpty()
    val groups = result?.groups.orEmpty()
    val focus = custom?.let { YearMonth.from(it.start) } ?: yearOnly?.let { YearMonth.of(it, 1) } ?: month ?: YearMonth.now()
    var chosen by remember(month, custom, yearOnly, searching, query) { mutableStateOf(emptySet<Long>()) }
    val ids = if (chosen.isEmpty() || result == null) emptySet() else {
        remember(chosen, result) {
            val found = hashSetOf<Long>()
            for (row in rows) {
                if (row.id in chosen) found.add(row.id)
                if (found.size == chosen.size) break
            }
            found
        }
    }
    val picking = ids.isNotEmpty()
    var confirm by remember(month, custom, yearOnly, searching, query) { mutableStateOf<Set<Long>?>(null) }
    var busy by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    LaunchedEffect(ids) { chosen = ids; selectionChanged(picking) }
    androidx.activity.compose.BackHandler(picking) { if (!busy) chosen = emptySet() }
    confirm?.let { batch ->
        AlertDialog(onDismissRequest = { if (!busy) confirm = null },
            title = { Text("删除选中的 ${batch.size} 笔账单？") },
            text = { Text("删除后将重新计算余额，此操作无法撤销。") },
            dismissButton = { TextButton({ confirm = null }, enabled = !busy) { Text("取消") } },
            confirmButton = { TextButton({
                if (!busy) {
                    busy = true
                    scope.launch {
                        try { onDelete(batch); chosen = emptySet() }
                        catch (e: kotlinx.coroutines.CancellationException) { throw e }
                        catch (_: Exception) { failure = "未删除账单，请刷新后重试" }
                        finally { busy = false; confirm = null }
                    }
                }
            }, Modifier.testTag("confirm_batch"), enabled = !busy && ids == batch) { Text("删除") } })
    }
    failure?.let { message -> AlertDialog(onDismissRequest = { failure = null },
        text = { Text(message) }, confirmButton = { TextButton({ failure = null }) { Text("关闭") } }) }
    BoxWithConstraints(modifier.fillMaxSize().silverWash()) {
        val narrowHeight = maxHeight < 440.dp
        val colors = MaterialTheme.colorScheme
        val hero = summaries.singleOrNull()?.takeUnless { narrowHeight || searching }
        val showAdd = !picking && onAdd != null && !state.loading
        Column(Modifier.fillMaxSize()) {
            if (picking) {
                Box(Modifier.fillMaxWidth().heightIn(min = 56.dp), contentAlignment = Alignment.Center) {
                    IconButton({ chosen = emptySet() }, Modifier.align(Alignment.CenterStart), enabled = !busy) {
                        Icon(Icons.Default.Close, "取消选择")
                    }
                    Text("已选择 ${ids.size} 项", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
            } else if (searching) {
                OutlinedTextField(query.text, { query = query.copy(text = it) },
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp), singleLine = true,
                    placeholder = { Text("备注、分类或账户") },
                    leadingIcon = { IconButton({ searching = false }) { Icon(Icons.Default.ArrowBack,"退出搜索") } },
                    trailingIcon = { IconButton({ advanced = true }) { Icon(Icons.Default.FilterList,"高级筛选") } })
                val range = query.period?.let { "${it.start} 至 ${it.end}" } ?: "全部历史"
                Text("共 ${rows.size} 笔 · $range", Modifier.padding(12.dp))
                if (advanced) SearchOptions(state,query,{ advanced = false }) { query = it; advanced = false }
            } else {
                val controls: @Composable () -> Unit = {
                    Row(Modifier.fillMaxWidth().padding(end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) {
                            if (custom != null) {
                                OutlinedButton({ choosing = true }, Modifier.padding(start = 12.dp).testTag("month"),
                                    colors = ButtonDefaults.outlinedButtonColors(containerColor = colors.surface.copy(alpha = .88f))) {
                                    Text("${custom.start} 至\n${custom.end}", textAlign = TextAlign.Center)
                                }
                            } else {
                                val annual = yearOnly != null
                                PeriodPill(yearOnly?.let { "${it}年" } ?: month?.let { "${it.year}年${it.monthValue}月" } ?: "全部账单",
                                    "month", !annual,
                                    if (annual) focus.year > 1 else month != null && focus > YearMonth.of(1, 1),
                                    if (annual) focus.year < 9999 else month != null && focus < YearMonth.of(9999, 12),
                                    { if (annual) yearOnly = focus.plusYears(it).year else setMonth(focus.plusMonths(it)) },
                                    { choosing = true })
                            }
                        }
                        FilledIconButton({ searching = true }, colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = colors.surface, contentColor = colors.onSurface)) {
                            Icon(Icons.Default.Search, "搜索账单", Modifier.size(21.dp))
                        }
                    }
                }
                if (narrowHeight) controls() else DragonSky {
                    Column(Modifier.fillMaxWidth().padding(top = 13.dp, bottom = 12.dp)) {
                        controls()
                        if (hero != null) {
                            Column(Modifier.fillMaxWidth(.59f).padding(start = 22.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    val label = when {
                                        custom != null -> "期间结余"
                                        yearOnly != null -> "年度结余"
                                        month == null -> "累计结余"
                                        month == YearMonth.now() -> "本月结余"
                                        else -> "月度结余"
                                    }
                                    Text(label, fontSize = 13.sp, color = colors.secondary)
                                    IconButton({ hidden = !hidden }) {
                                        Icon(if (hidden) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            if (hidden) "显示金额" else "隐藏金额", Modifier.size(17.dp), tint = colors.secondary)
                                    }
                                }
                                FittedAmount(if (hidden) "••••" else moneyLabel(hero.format(hero.net), hero.currency),
                                    Modifier.testTag("${hero.currency}_结余"), 31, colors.onSurface, TextAlign.Start)
                            }
                        } else if (hidden) TextButton({ hidden = false }) { Text("显示金额") }
                    }
                }
            }
            if (!picking && messages != null) SnackbarHost(messages, Modifier.testTag("message_host")) {
                Text(it.visuals.message, Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.primary)
            }
            key(month, custom, yearOnly, searching, query) {
                val list = rememberLazyListState()
                val clearance = if (showAdd) with(LocalDensity.current) { 82.dp.roundToPx() } else 0
                LazyColumn(Modifier.weight(1f).fillMaxWidth().testTag("entries"), state = list,
                    contentPadding = PaddingValues(15.dp, 4.dp, 15.dp, if (showAdd) 88.dp else 6.dp)) {
                    // 多选时保留汇总项的列表位置，避免恢复时第一组日期把汇总卡挤出视口。
                    item(key = "summary", contentType = "summary") {
                        if (!picking) Column(Modifier.testTag("entries_title")) {
                            if (hero != null) FlowTotals(hero, hidden)
                            else summaries.forEach { EntryTotals(it, hidden) }
                            if (state.loading || result == null) CircularProgressIndicator()
                            else if (rows.isEmpty()) Column(Modifier.padding(16.dp)) {
                                Text(if (searching) "没有匹配的账单" else "还没有账单", style = MaterialTheme.typography.titleLarge)
                                if (!searching) Text(if (state.accounts.isEmpty()) "请先在「我的 → 账户管理」中添加账户，再点击右下角 + 记一笔。" else "点击右下角 + 记录收入或支出。")
                            }
                        }
                    }
                    groups.forEach { (day, bills) ->
                        item(key = "day$day", contentType = "date") {
                            Box(Modifier.padding(end = if (buttonInset(list, "day$day", clearance)) 72.dp else 0.dp)) {
                                DayTotals(day, checkNotNull(result).daily.getValue(day), hidden)
                            }
                        }
                        itemsIndexed(bills, key = { _, row -> row.id }, contentType = { _, _ -> "bill" }) { index, row ->
                            val category = categories[row.categoryId]
                            val marked = row.id in ids
                            fun toggleRow() { chosen = if (marked) ids - row.id else ids + row.id }
                            val radius = if (index == bills.lastIndex) 16.dp else 0.dp
                            val first = if (index == 0) 18.dp else 0.dp
                            val inset = buttonInset(list, row.id, clearance)
                            Column(Modifier.fillMaxWidth().padding(end = if (inset) 72.dp else 0.dp).background(
                                if (marked) colors.primaryContainer else colors.surface,
                                RoundedCornerShape(topStart = first, topEnd = if (inset) 16.dp else first,
                                    bottomStart = radius, bottomEnd = if (inset) 16.dp else radius))) {
                                Row(Modifier.fillMaxWidth().testTag("bill_${row.id}").semantics { selected = marked }
                                    .combinedClickable(enabled = !busy, onLongClickLabel = "选择账单", onLongClick = {
                                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                        toggleRow()
                                    }, onClick = { if (picking) toggleRow() }),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    if (picking) Icon(if (marked) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                                        null, Modifier.padding(start = 6.dp), tint = MaterialTheme.colorScheme.primary)
                                    TransactionListItem(row, category, categories[category?.parentId]?.name, hidden)
                                }
                                if (index != bills.lastIndex) HorizontalDivider(Modifier.padding(horizontal = 12.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .42f))
                            }
                        }
                    }
                }
            }
            if (picking) {
                Pearl(Modifier.padding(10.dp)) {
                    Row(Modifier.padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        TextButton({
                            val bill = rows.first { it.id in ids }
                            chosen = emptySet()
                            onEdit(bill)
                        }, Modifier.weight(1f).testTag("edit_selected"), enabled = !busy && ids.size == 1) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.Edit, "编辑账单")
                                Text("编辑")
                            }
                        }
                        Button({ chosen = emptySet() }, Modifier.weight(1.25f).heightIn(min = 50.dp), enabled = !busy) {
                            Text("取消", fontWeight = FontWeight.Bold)
                        }
                        TextButton({ confirm = ids }, Modifier.weight(1f).testTag("delete_selected"), enabled = !busy,
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.DeleteOutline, "删除所选账单")
                                Text("删除（${ids.size}）", fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }
        if (showAdd && onAdd != null) {
            Box(Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 10.dp)) {
                Horns(20.dp)
                FloatingActionButton(onAdd, Modifier.testTag("add_entry"), shape = CircleShape,
                    containerColor = colors.primary) {
                    Box(Modifier.size(56.dp).background(violetGradient, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Add, "记一笔", Modifier.size(32.dp), tint = Color.White)
                    }
                }
            }
        }
    }
    if (choosing) {
        val active = when {
            custom != null -> 3
            yearOnly != null -> 1
            month == null -> 2
            else -> 0
        }
        EntryRangeSheet(active, { choosing = false }) { option ->
            choosing = false
            if (option == 2) setMonth(null) else pickerMode = option
        }
    }
    if (pickerMode == 3) {
        val initial = custom ?: if (yearOnly != null) ScopeFilter.year(focus.atDay(1)) else ScopeFilter.month(focus.atDay(1))
        var start by rememberSaveable { mutableLongStateOf(initial.start.toEpochDay()) }
        var end by rememberSaveable { mutableLongStateOf(initial.end.toEpochDay()) }
        val draft = ScopeFilter(PeriodMode.CUSTOM, LocalDate.ofEpochDay(start), LocalDate.ofEpochDay(end))
        AlertDialog(onDismissRequest = { pickerMode = -1 }, title = { Text("自定义日期") },
            text = {
                PeriodControl(draft) {
                    start = it.start.toEpochDay()
                    end = it.end.toEpochDay()
                }
            },
            confirmButton = {
                TextButton({
                    setMonth(null)
                    customStart = start
                    customEnd = end
                    pickerMode = -1
                }) { Text("确定") }
            },
            dismissButton = { TextButton({ pickerMode = -1 }) { Text("取消") } })
    } else if (pickerMode >= 0) {
        val annual = pickerMode == 1
        PeriodPicker(focus.atDay(1), !annual, { pickerMode = -1 }, showCurrent = true) { date ->
            if (annual) {
                setMonth(null)
                yearOnly = date.year
            } else setMonth(YearMonth.from(date))
            pickerMode = -1
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EntryRangeSheet(active: Int, close: () -> Unit, select: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val titles = listOf("月度", "年度", "全部", "自定义日期")
    ModalBottomSheet(onDismissRequest = close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface, shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("选择账单范围", Modifier.align(Alignment.CenterHorizontally).padding(bottom = 10.dp),
                fontSize = 19.sp, fontWeight = FontWeight.Bold)
            titles.forEachIndexed { i, name ->
                Surface(selected = active == i, onClick = { select(i) }, modifier = Modifier.testTag("range_$i"),
                    color = if (i == active) colors.primaryContainer else colors.surfaceContainerLow,
                    shape = RoundedCornerShape(18.dp)) {
                    Row(Modifier.fillMaxWidth().heightIn(min = 68.dp).padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (i == 2) Icons.Default.Layers else Icons.Default.CalendarMonth, null, tint = colors.primary)
                        Text(name, Modifier.weight(1f).padding(horizontal = 12.dp), fontWeight = FontWeight.SemiBold)
                        if (i == active) Icon(Icons.Default.CheckCircle, "已选中", tint = colors.primary)
                    }
                }
            }
            FilledTonalButton(close, Modifier.fillMaxWidth().padding(bottom = 18.dp).heightIn(min = 54.dp)) { Text("取消") }
        }
    }
}

// 仅格式化展示字符串，所有金额仍来自原始分币值或按币种汇总的整数。
internal fun moneyLabel(raw: String, code: String): String {
    val start = if (raw.startsWith('-')) 1 else 0
    val point = raw.indexOf('.').let { if (it < 0) raw.length else it }
    return buildString(raw.length + 12) {
        if (start == 1) append('-')
        if (code == "CNY") append('¥') else append(code).append(' ')
        for (i in start until point) {
            if (i > start && (point - i) % 3 == 0) append(',')
            append(raw[i])
        }
        append(raw, point, raw.length)
    }
}

@Composable
private fun FlowTotals(sum: Totals, hidden: Boolean) {
    val colors = MaterialTheme.colorScheme
    Pearl(scales = true) {
        Row(Modifier.fillMaxWidth().heightIn(min = 80.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            listOf("收入" to sum.income, "支出" to sum.expense).forEachIndexed { index, (title, amount) ->
                val tint = if (index == 0) IncomeGreen else colors.error
                if (index != 0) VerticalDivider(Modifier.height(38.dp), color = colors.outlineVariant.copy(alpha = .55f))
                Row(Modifier.weight(1f).padding(horizontal = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(36.dp).background(tint.copy(alpha = .10f), CircleShape),
                        contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.ArrowUpward, null, Modifier.size(20.dp).rotate(if (index == 0) 225f else 45f), tint = tint)
                    }
                    Column(Modifier.weight(1f).padding(start = 8.dp)) {
                        Text(title, fontSize = 13.sp, color = colors.secondary)
                        FittedAmount(if (hidden) "••••" else moneyLabel(sum.format(amount), sum.currency),
                            Modifier.testTag("${sum.currency}_$title"), 20, tint, TextAlign.Start)
                    }
                }
            }
        }
    }
}

@Composable
private fun EntryTotals(sum: Totals, hidden: Boolean) {
    val colors = MaterialTheme.colorScheme
    val fields = listOf("收入" to sum.income, "支出" to sum.expense, "结余" to sum.net)
    val values = fields.map { if (hidden) "••••" else moneyLabel(sum.format(it.second), sum.currency) }
    val stacked = values.any { it.length > 14 } || LocalDensity.current.fontScale > 1.45f
    val cell: @Composable (Int, Modifier) -> Unit = { index, modifier ->
        val title = fields[index].first
        val tint = listOf(IncomeGreen, colors.error, colors.onSurface)[index]
        Surface(modifier, shape = RoundedCornerShape(16.dp), shadowElevation = 1.dp,
            color = androidx.compose.ui.graphics.lerp(colors.surface, tint, .028f)) {
            Column(Modifier.padding(horizontal = 3.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                FittedAmount(values[index], Modifier.testTag("${sum.currency}_$title"), 22, tint)
            }
        }
    }
    if (stacked) Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        fields.indices.forEach { cell(it, Modifier.fillMaxWidth()) }
    } else Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        fields.indices.forEach { cell(it, Modifier.weight(1f)) }
    }
}

@Composable
private fun DayTotals(day: Long, sums: List<Totals>, hidden: Boolean) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(top = 12.dp)
        .padding(horizontal = 5.dp, vertical = 5.dp)) {
        sums.forEachIndexed { i, sum ->
            val plus = if (hidden) "••••" else remember(sum) { moneyLabel(sum.format(sum.income), sum.currency) }
            val minus = if (hidden) "••••" else remember(sum) { moneyLabel(sum.format(sum.expense), sum.currency) }
            val date: @Composable () -> Unit = {
                if (i == 0) Text(remember(day) { LocalDate.ofEpochDay(day).toString() }, Modifier.testTag("day_$day"),
                    fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
            val text = remember(plus, minus, colors.error) {
                androidx.compose.ui.text.buildAnnotatedString {
                    append("收入 ")
                    pushStyle(androidx.compose.ui.text.SpanStyle(color = IncomeGreen))
                    append(plus)
                    pop()
                    append("    支出 ")
                    pushStyle(androidx.compose.ui.text.SpanStyle(color = colors.error))
                    append(minus)
                    pop()
                }
            }
            val measure = androidx.compose.ui.text.rememberTextMeasurer()
            val style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp)
            val width = remember(measure, text, style) { measure.measure(text, style, softWrap = false).size.width }
            val dateWidth = remember(measure, style) {
                measure.measure("0000-00-00  ", style.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold)).size.width
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val available = constraints.maxWidth
                if (width + dateWidth <= available) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        date()
                        Spacer(Modifier.weight(1f))
                        Text(text, style = style)
                    }
                } else Column(Modifier.fillMaxWidth()) {
                    date()
                    if (width <= available) Text(text, Modifier.align(Alignment.End), style = style)
                    else {
                        FittedAmount("收入 $plus", Modifier, 14, IncomeGreen, TextAlign.End)
                        FittedAmount("支出 $minus", Modifier, 14, colors.error, TextAlign.End)
                    }
                }
            }
        }
    }
}

@Composable
internal fun TransactionListItem(row: TransactionRow, category: CategoryEntity?, parent: String?, hidden: Boolean = false) {
    val title = remember(parent, category?.name, row.categoryName) { listOfNotNull(parent, category?.name ?: row.categoryName).joinToString(" › ") }
    val income = row.kind == TransactionKind.INCOME
    val amount = if (hidden) "••••" else remember(income, row.amountMinor, row.currencyCode) {
        (if (income) "+" else "-") + moneyLabel(MoneyAmount.format(row.amountMinor, row.currencyCode), row.currencyCode)
    }
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 9.dp)) {
        val stacked = amount.length > 14 || LocalDensity.current.fontScale > 1.35f || maxWidth < 240.dp
        val info: @Composable (Modifier) -> Unit = { modifier ->
            Row(modifier, verticalAlignment = Alignment.CenterVertically) {
                CategoryBadge(category, 39.dp, circle = true)
                Column(Modifier.weight(1f).padding(start = 9.dp)) {
                    Text(title, Modifier.testTag("title_${row.id}"), fontWeight = FontWeight.Bold,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (row.note.isNotBlank()) Text(row.note + " · ", Modifier.weight(1f, fill = false),
                            style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(row.accountName, Modifier.testTag("detail_${row.id}"), style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (row.note.isBlank()) row.secondOfDay?.let {
                            Text(remember(it) { "  ·  " + java.time.LocalTime.ofSecondOfDay(it.toLong()).toString().take(5) },
                                style = MaterialTheme.typography.bodySmall, maxLines = 1, color = colors.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        val value: @Composable () -> Unit = {
            FittedAmount(amount, Modifier.testTag("amount_${row.id}"), 18,
                if (income) IncomeGreen else colors.error, TextAlign.End)
        }
        if (stacked) Column { info(Modifier.fillMaxWidth()); value() }
        else Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            info(Modifier.weight(1.25f))
            Box(Modifier.weight(1f)) { value() }
        }
    }
}

@Composable
private fun SearchOptions(state: DashboardState, initial: EntryQuery, close: () -> Unit, apply: (EntryQuery) -> Unit) {
    var filter by remember { mutableStateOf(initial) }
    var low by remember { mutableStateOf(initial.min?.toPlainString().orEmpty()) }
    var high by remember { mutableStateOf(initial.max?.toPlainString().orEmpty()) }
    fun parse(text: String) = text.takeIf { it.matches(Regex("[0-9]{1,19}([.][0-9]{1,3})?")) }?.toBigDecimalOrNull()
    val min = parse(low)
    val max = parse(high)
    val valid = (low.isBlank() || min != null) && (high.isBlank() || max != null) &&
        (min == null || max == null || min <= max)
    AlertDialog(onDismissRequest = close, title = { Text("高级筛选") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                listOf(null to "全部","expense" to "支出","income" to "收入").forEach { (kind,label) ->
                    Choice(label, filter.kind == kind, Modifier.weight(1f).padding(2.dp)) {
                        filter = filter.copy(kind = kind, category = null)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(filter.period != null, { enabled ->
                    filter = filter.copy(period = if (enabled) ScopeFilter.month(LocalDate.now()).copy(mode = PeriodMode.CUSTOM) else null)
                })
                Text("指定日期范围")
            }
            filter.period?.let { PeriodControl(it) { chosen -> filter = filter.copy(period = chosen) } }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(low,{ low = it }, Modifier.weight(1f), label = { Text("最低金额") }, singleLine = true)
                OutlinedTextField(high,{ high = it }, Modifier.weight(1f), label = { Text("最高金额") }, singleLine = true)
            }
            if (!valid) Text("请输入有效金额，最低金额不能大于最高金额",color = MaterialTheme.colorScheme.error)
            val categories = state.categories.associateBy { it.id }
            DropdownChoice("分类", listOf(0L to "全部分类") + state.categories.filter {
                filter.kind == null || it.kind == filter.kind
            }.map { c -> c.id to listOfNotNull(categories[c.parentId]?.name,c.name).joinToString(" › ") },
                filter.category ?: 0L) { id -> filter = filter.copy(category = id.takeIf { it != 0L }) }
            DropdownChoice("账户", listOf(0L to "全部账户") + state.accounts.map { it.id to it.name },
                filter.account ?: 0L) { id -> filter = filter.copy(account = id.takeIf { it != 0L }) }
        }
    }, confirmButton = { Button({ apply(filter.copy(min = min,max = max)) },enabled = valid) { Text("确定") } },
        dismissButton = { TextButton({ apply(EntryQuery(text = initial.text)) }) { Text("重置") } })
}
