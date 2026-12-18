package com.personal.moneybook

import androidx.compose.foundation.background
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.moneybook.data.*
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private val clockFormat = DateTimeFormatter.ofPattern("HH:mm:ss", java.util.Locale.ROOT)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TransactionForm(
    state: DashboardState, currentDate: () -> LocalDate, editing: TransactionRow?,
    modifier: Modifier, saving: Boolean, onCancel: (() -> Unit)?, onSave: (TransactionDraft) -> Unit
) {
    val accounts = state.accounts
    fun recent(type: String): Long? {
        val valid = accounts.map { it.id }.toSet()
        return state.transactions.asSequence().filter { it.kind == type && it.accountId in valid }
            .maxByOrNull { it.id }?.accountId ?: valid.firstOrNull()
    }
    var kind by rememberSaveable { mutableStateOf(editing?.kind ?: TransactionKind.EXPENSE) }
    var amount by rememberSaveable {
        mutableStateOf(editing?.let { MoneyAmount.format(it.amountMinor, it.currencyCode) }.orEmpty())
    }
    var calculator by rememberSaveable { mutableStateOf(editing == null) }
    var source by rememberSaveable { mutableStateOf(editing?.accountId ?: recent(kind)) }
    var category by rememberSaveable { mutableStateOf(editing?.categoryId) }
    var day by rememberSaveable { mutableLongStateOf(editing?.occurredAtEpochDay ?: currentDate().toEpochDay()) }
    var seconds by rememberSaveable {
        mutableStateOf(if (editing == null) LocalTime.now().toSecondOfDay() else editing.secondOfDay)
    }
    var showDate by rememberSaveable { mutableStateOf(false) }
    var showTime by rememberSaveable { mutableStateOf(false) }
    var note by rememberSaveable { mutableStateOf(editing?.note.orEmpty()) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val account = accounts.find { it.id == source }
    val currency = account?.currencyCode ?: "CNY"
    val date = LocalDate.ofEpochDay(day)
    val categories = remember(state.categories, kind) { state.categories.filter { it.kind == kind } }
    val selected = categories.find { it.id == category }
    val parent = categories.find { it.id == selected?.parentId }
    val path = listOfNotNull(parent?.name, selected?.name).joinToString(" › ").ifEmpty { "请选择" }

    val colors = MaterialTheme.colorScheme
    val large = LocalDensity.current.fontScale > 1.3f
    val noteField: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth().background(colors.surface, RoundedCornerShape(
            bottomStart = 20.dp, bottomEnd = 20.dp)).padding(horizontal = 12.dp)) {
            HorizontalDivider(color = colors.outlineVariant.copy(alpha = .5f))
            Row(Modifier.fillMaxWidth().heightIn(min = 54.dp), verticalAlignment = Alignment.CenterVertically) {
                FieldTitle(Icons.Default.EditNote, "备注")
                BasicTextField(note, { note = it }, Modifier.weight(1f).testTag("note"),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(textAlign = TextAlign.End, color = colors.onSurface),
                    singleLine = true, cursorBrush = SolidColor(colors.primary),
                    decorationBox = { inner ->
                        Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(end = 6.dp),
                            contentAlignment = Alignment.CenterEnd) {
                            if (note.isEmpty()) Text("请输入备注…", color = colors.onSurfaceVariant)
                            inner()
                        }
                    })
            }
        }
    }
    val footer: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
            error?.let { Text(it, color = colors.error) }
            SilverAction("保存", !saving && state.ledgerId != null,
                Modifier.fillMaxWidth().padding(top = 10.dp).height(54.dp).testTag("transaction_save")) {
                try {
                    val id = account?.id ?: error("请先在账户管理添加账户")
                    require(selected != null) { "请选择分类" }
                    onSave(TransactionDraft(editing?.id, kind, MoneyAmount.parseMinor(amount, currency), id,
                        category, date, note, seconds))
                } catch (_: ArithmeticException) {
                    error = "金额超出范围或小数位过多"
                } catch (e: IllegalArgumentException) { error = e.message }
                catch (e: IllegalStateException) { error = e.message }
            }
        }
    }
    val keyboardOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    Box(modifier.fillMaxSize()) {
        val form = if (calculator) Modifier.clearAndSetSemantics { } else Modifier
        BoxWithConstraints(form.fillMaxSize().silverWash().imePadding().padding(horizontal = 16.dp)) {
            val formWidth = maxWidth
            val separateDate = large || maxWidth < 337.dp || LocalDensity.current.fontScale > 1.1f
            val compact = maxHeight < 680.dp || large || keyboardOpen
            val roomy = maxHeight >= 720.dp
            val gap = if (roomy) 12.dp else 5.dp
            val tiny = maxHeight < 220.dp
            val scroll = rememberScrollState()
            // 键盘挤压表单时，把金额、日期和账户滚到固定备注栏上方。
            LaunchedEffect(compact, keyboardOpen, scroll.maxValue) {
                if (compact && keyboardOpen && scroll.maxValue != Int.MAX_VALUE) scroll.scrollTo(scroll.maxValue)
            }
            Column(Modifier.fillMaxSize()) {
                Column(if (compact) Modifier.weight(1f).verticalScroll(scroll) else Modifier.weight(1f)) {
                    if (onCancel != null) {
                        Box(Modifier.fillMaxWidth().heightIn(min = 56.dp), contentAlignment = Alignment.Center) {
                            IconButton(onCancel, Modifier.align(Alignment.CenterStart).testTag("transaction_cancel"), enabled = !saving) {
                                Icon(Icons.Default.ArrowBack, "返回")
                            }
                            DragonTrim(24.dp, horns = true) {
                                Text(if (editing == null) "记一笔" else "编辑账单", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            }
                            IconButton({ showDate = true }, Modifier.align(Alignment.CenterEnd).testTag("date_picker_button")) {
                                Icon(Icons.Default.CalendarMonth, "选择日期")
                            }
                        }
                    }
                    Row(Modifier.align(Alignment.CenterHorizontally).widthIn(max = 200.dp).fillMaxWidth()
                        .background(colors.surface, RoundedCornerShape(16.dp)).padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(TransactionKind.EXPENSE to "支出", TransactionKind.INCOME to "收入").forEach { (type, title) ->
                            Choice(title, kind == type, Modifier.weight(1f).testTag("kind_$type")) {
                                if (kind != type) {
                                    kind = type
                                    category = editing?.takeIf { it.kind == type }?.categoryId
                                    if (editing == null) source = recent(type)
                                    error = null
                                }
                            }
                        }
                    }
                    val amountArea: @Composable () -> Unit = {
                        Column(Modifier.fillMaxWidth().padding(vertical = gap), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.fillMaxWidth().heightIn(min = 52.dp)
                                .testTag("transaction_amount").clickable { calculator = true }, contentAlignment = Alignment.Center) {
                                DragonTrim(if (formWidth < 340.dp) 25.dp else 40.dp) {
                                    Box(Modifier.widthIn(max = (formWidth - 110.dp).coerceIn(1.dp, 176.dp))) {
                                        FittedAmount(moneyLabel(amount.ifEmpty { MoneyAmount.format(0, currency) }, currency),
                                            Modifier, 36, colors.onSurface)
                                    }
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("分类：$path", Modifier.weight(1f, fill = false).testTag("category_path"),
                                    color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodySmall)
                                Icon(Icons.Default.Calculate, null, Modifier.padding(start = 4.dp).size(15.dp), tint = colors.secondary)
                            }
                        }
                    }
                    if (!keyboardOpen) amountArea()
                    key(kind) {
                        CategoryGrid(categories, selected, if (compact) Modifier.height(if (keyboardOpen) 176.dp else 272.dp) else Modifier.weight(1f)) {
                            category = it
                            error = null
                        }
                    }
                    if (keyboardOpen) amountArea() else Spacer(Modifier.height(gap))
                    Column(Modifier.fillMaxWidth().background(colors.surface, RoundedCornerShape(
                        topStart = 20.dp, topEnd = 20.dp)).padding(horizontal = 12.dp)) {
                        val dateTime: @Composable () -> Unit = {
                            Text(date.toString(), Modifier.testTag("transaction_date").clickable { showDate = true }
                                .padding(vertical = 13.dp), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Text(seconds?.let { LocalTime.ofSecondOfDay(it.toLong()).format(clockFormat) } ?: "未记录时间",
                                Modifier.testTag("transaction_time").clickable { showTime = true }.padding(start = 7.dp, top = 13.dp, bottom = 13.dp),
                                fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Icon(Icons.Default.ChevronRight, null, Modifier.size(20.dp))
                        }
                        if (separateDate) {
                            Column(Modifier.fillMaxWidth().clickable { showDate = true }) {
                                FieldTitle(Icons.Default.Event, "日期时间")
                                if (large) Column(Modifier.align(Alignment.End)) { dateTime() }
                                else Row(Modifier.align(Alignment.End), verticalAlignment = Alignment.CenterVertically) { dateTime() }
                            }
                        } else Row(Modifier.fillMaxWidth().heightIn(min = if (roomy) 56.dp else 52.dp).clickable { showDate = true },
                            verticalAlignment = Alignment.CenterVertically) {
                            FieldTitle(Icons.Default.Event, "日期时间")
                            Spacer(Modifier.weight(1f))
                            dateTime()
                        }
                        HorizontalDivider(color = colors.outlineVariant.copy(alpha = .5f))
                        AccountChoice("账户", "source", accounts, source, Modifier.fillMaxWidth().heightIn(min = if (roomy) 56.dp else 52.dp)) { source = it }
                    }
                    if (tiny) noteField()
                    if (tiny) footer()
                }
                if (!tiny) noteField()
                if (!tiny) footer()
            }
        }
        if (calculator) CalculatorSheet(amount, currency, { calculator = false }) { amount = it; calculator = false }
    }
    if (showDate) {
        val picker = rememberDatePickerState(initialSelectedDateMillis = DatePickerDate.toMillis(date))
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = { TextButton({
                picker.selectedDateMillis?.let { day = DatePickerDate.fromMillis(it).toEpochDay() }
                showDate = false
            }, Modifier.testTag("date_confirm")) { Text("确定") } },
            dismissButton = { TextButton({ showDate = false }, Modifier.testTag("date_cancel")) { Text("取消") } }
        ) { DatePicker(state = picker, modifier = Modifier.testTag("date_picker")) }
    }
    if (showTime) TimeDialog(seconds, { showTime = false }) { seconds = it; showTime = false }
}

@Composable
private fun FieldTitle(icon: ImageVector, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(21.dp), tint = MaterialTheme.colorScheme.primary)
        Text(label, Modifier.padding(start = 7.dp, end = 6.dp), fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
    }
}

@Composable
private fun AccountChoice(label: String, tag: String, accounts: List<AccountBalance>, id: Long?, modifier: Modifier, select: (Long) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag(tag).clickable { expanded = true },
            verticalAlignment = Alignment.CenterVertically) {
            FieldTitle(Icons.Default.AccountBalanceWallet, label)
            Text(accounts.find { it.id == id }?.name ?: "请选择", Modifier.weight(1f),
                textAlign = TextAlign.End, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Icon(Icons.Default.ChevronRight, null, Modifier.size(20.dp))
        }
        DropdownMenu(expanded, { expanded = false }) {
            if (accounts.isEmpty()) DropdownMenuItem({ Text("暂无可选账户") }, {}, enabled = false)
            accounts.forEach {
                DropdownMenuItem({ Text("${it.name}（${it.currencyCode}）") }, { select(it.id); expanded = false })
            }
        }
    }
}

@Composable
private fun TimeDialog(seconds: Int?, dismiss: () -> Unit, confirm: (Int) -> Unit) {
    val initial = LocalTime.ofSecondOfDay((seconds ?: 0).toLong()).format(clockFormat).split(":")
    var parts by rememberSaveable { mutableStateOf(initial) }
    val valid = parts.indices.all { (parts[it].toIntOrNull() ?: -1) in 0..(if (it == 0) 23 else 59) }
    AlertDialog(onDismissRequest = dismiss, title = { Text("设置时间") }, text = {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("时", "分", "秒").forEachIndexed { i, label ->
                OutlinedTextField(parts[i], { value ->
                    if (value.length <= 2 && value.all { it in '0'..'9' }) parts = parts.mapIndexed { index, old -> if (index == i) value else old }
                }, Modifier.weight(1f).testTag("time_$i"), label = { Text(label) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            }
        }
    }, confirmButton = {
        TextButton({ confirm(LocalTime.of(parts[0].toInt(), parts[1].toInt(), parts[2].toInt()).toSecondOfDay()) },
            Modifier.testTag("time_confirm"), enabled = valid) { Text("确定") }
    }, dismissButton = { TextButton(dismiss, Modifier.testTag("time_cancel")) { Text("取消") } })
}

private const val categoryColumns = 5

@Composable
private fun CategoryGrid(
    categories: List<CategoryEntity>, current: CategoryEntity?, modifier: Modifier,
    choose: (Long) -> Unit
) {
    val groups = remember(categories) { categories.groupBy { it.parentId } }
    val rows = remember(groups) { groups[null].orEmpty().chunked(categoryColumns) }
    var expanded by rememberSaveable { mutableStateOf(current?.parentId ?: current?.id?.takeIf { !groups[it].isNullOrEmpty() }) }
    val scroll = rememberLazyListState()
    var reveal by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(reveal) {
        val row = reveal ?: return@LaunchedEffect
        // 确保展开后首行子分类完整可见；尺寸使用实测像素。
        val layout = scroll.layoutInfo
        val child = layout.visibleItemsInfo.find { it.index == row + 1 }
        if (child == null || child.offset + child.size > layout.viewportEndOffset) {
            scroll.animateScrollToItem(row)
        }
        reveal = null
    }
    BoxWithConstraints(modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(20.dp)).padding(7.dp)) {
        val rowHeight = with(LocalDensity.current) { (constraints.maxHeight / 4).toDp() }.coerceAtLeast(52.dp)
        LazyColumn(Modifier.fillMaxSize().testTag("category_grid"), state = scroll) {
            rows.forEachIndexed { index, line ->
                item(key = "row_${line.first().id}") {
                    CategoryLine(line, false, expanded, current?.id, rowHeight) { id ->
                        val collapse = expanded == id && current?.id == id
                        expanded = id.takeUnless { collapse || groups[it].isNullOrEmpty() }
                        reveal = if (expanded != null) index else null
                        choose(id)
                    }
                }
                if (line.any { it.id == expanded }) {
                    items(groups[expanded].orEmpty().chunked(categoryColumns), key = { "sub_${it.first().id}" }) {
                        CategoryLine(it, true, null, current?.id, rowHeight, choose)
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryLine(
    line: List<CategoryEntity>, child: Boolean, open: Long?, chosen: Long?, rowHeight: androidx.compose.ui.unit.Dp, click: (Long) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(15.dp), color = if (child) colors.surfaceContainer else Color.Transparent) {
        Row(Modifier.fillMaxWidth()) {
            line.forEach { category ->
                val active = chosen == category.id
                val expanded = open == category.id
                Surface(
                    onClick = { click(category.id) },
                    modifier = Modifier.weight(1f).padding(2.dp).testTag("category_${category.id}").semantics {
                        selected = active
                        if (expanded) stateDescription = "已展开"
                    },
                    shape = MaterialTheme.shapes.medium,
                    color = if (active && !child) colors.primaryContainer else if (active) colors.surface else Color.Transparent,
                    border = if (expanded || active) BorderStroke(1.dp, colors.primary) else null
                ) {
                    Column(Modifier.fillMaxWidth().heightIn(min = rowHeight - 4.dp).padding(vertical = 2.dp),
                        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        if (active || child) CategoryIcon(category, if (active) colors.primary else colors.secondary, 21.dp)
                        else CategoryBadge(category, (rowHeight - 28.dp).coerceIn(23.dp, 36.dp))
                        Text(category.name, Modifier.padding(top = 2.dp), textAlign = TextAlign.Center,
                            fontSize = 12.sp, lineHeight = 15.sp, color = if (active) colors.primary else colors.onSurface,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
                    }
                }
            }
            if (line.size < categoryColumns) Spacer(Modifier.weight((categoryColumns - line.size).toFloat()))
        }
    }
}
