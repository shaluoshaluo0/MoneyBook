package com.personal.moneybook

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
    modifier: Modifier, saving: Boolean, onCancel: () -> Unit, onSave: (TransactionDraft) -> Unit
) {
    val accounts = state.accounts.filter { !it.isArchived || it.id == editing?.accountId || it.id == editing?.toAccountId }
    fun recent(type: String): Long? {
        val valid = accounts.filterNot { it.isArchived }.map { it.id }.toSet()
        return state.transactions.asSequence().filter { it.kind == type && it.accountId in valid }
            .maxByOrNull { it.id }?.accountId ?: valid.firstOrNull()
    }
    var kind by rememberSaveable { mutableStateOf(editing?.kind ?: TransactionKind.EXPENSE) }
    var amount by rememberSaveable {
        mutableStateOf(editing?.let { MoneyAmount.format(it.amountMinor, it.currencyCode) }.orEmpty())
    }
    var calculator by rememberSaveable { mutableStateOf(editing == null) }
    var source by rememberSaveable { mutableStateOf(editing?.accountId ?: recent(kind)) }
    var target by rememberSaveable { mutableStateOf(editing?.toAccountId) }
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
    val transfer = kind == TransactionKind.TRANSFER
    val date = LocalDate.ofEpochDay(day)
    val categories = remember(state.categories, kind) { state.categories.filter { it.kind == kind } }
    val selected = categories.find { it.id == category }
    val parent = categories.find { it.id == selected?.parentId }
    val path = listOfNotNull(parent?.name, selected?.name).joinToString(" › ").ifEmpty { "请选择" }

    val header: @Composable () -> Unit = {
        Column {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(TransactionKind.EXPENSE to "支出", TransactionKind.INCOME to "收入",
                    TransactionKind.TRANSFER to "转账").forEach { (type, title) ->
                    FilterChip(kind == type, {
                        if (kind != type) {
                            kind = type
                            category = editing?.takeIf { it.kind == type }?.categoryId
                            if (editing == null && type != TransactionKind.TRANSFER) source = recent(type)
                            if (type == TransactionKind.TRANSFER && target == null)
                                target = accounts.firstOrNull { it.id != source && it.currencyCode == currency && !it.isArchived }?.id
                            error = null
                        }
                    }, { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Text(title) } },
                        Modifier.weight(1f).testTag("kind_$type"))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(7f).heightIn(min = 76.dp).testTag("transaction_amount")
                    .clickable { calculator = true }, verticalArrangement = Arrangement.Center) {
                    Text("金额（$currency）", style = MaterialTheme.typography.labelLarge)
                    Text(amount.ifEmpty { "0.00" }, color = MaterialTheme.colorScheme.primary,
                        fontSize = when { amount.length > 14 -> 18.sp; amount.length > 9 -> 24.sp; else -> 36.sp },
                        lineHeight = 40.sp)
                }
                if (!transfer) AccountChoice("账户", "source", accounts, source, Modifier.weight(3f)) { source = it }
            }
            if (transfer) Row(verticalAlignment = Alignment.CenterVertically) {
                AccountChoice("转出账户", "source", accounts, source, Modifier.weight(1f)) {
                    source = it
                    if (target == it) target = null
                }
                Icon(Icons.Default.ArrowForward, null, Modifier.padding(horizontal = 8.dp))
                AccountChoice("转入账户", "destination", accounts.filter { it.id != source }, target, Modifier.weight(1f)) { target = it }
            }
            val large = LocalDensity.current.fontScale > 1.3f
            val datePart: @Composable (Modifier) -> Unit = { width ->
                Row(width, verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f).heightIn(min = 52.dp).testTag("transaction_date").clickable { showDate = true },
                        contentAlignment = Alignment.CenterStart) { Text(date.toString(), fontSize = 18.sp) }
                    IconButton({ showDate = true }, Modifier.testTag("date_picker_button")) { Icon(Icons.Default.ExpandMore, "选择日期") }
                }
            }
            val timePart: @Composable (Modifier) -> Unit = { width ->
                Box(width.heightIn(min = 52.dp).testTag("transaction_time").clickable { showTime = true },
                    contentAlignment = Alignment.Center) {
                    Text(seconds?.let { LocalTime.ofSecondOfDay(it.toLong()).format(clockFormat) } ?: "未记录时间", fontSize = 18.sp)
                }
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                if (large || maxWidth < 282.dp) Column { datePart(Modifier.fillMaxWidth()); timePart(Modifier.fillMaxWidth()) }
                else Row { datePart(Modifier.weight(3f)); timePart(Modifier.weight(2f)) }
            }
            HorizontalDivider()
            if (!transfer) Text("分类：$path", Modifier.padding(vertical = 8.dp).testTag("category_path"),
                style = MaterialTheme.typography.titleSmall)
        }
    }
    val footer: @Composable () -> Unit = {
        Column(Modifier.padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth().testTag("note"),
                placeholder = { Text("备注（选填）") }, singleLine = true)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onCancel, Modifier.weight(1f).heightIn(min = 52.dp).testTag("transaction_cancel"), enabled = !saving) { Text("取消") }
                Button({
                    try {
                        val id = account?.id ?: error("请先在账户管理添加账户")
                        require(transfer || selected != null) { "请选择分类" }
                        onSave(TransactionDraft(editing?.id, kind, MoneyAmount.parseMinor(amount, currency), id,
                            if (transfer) target else null, if (transfer) null else category, date, note, seconds))
                    } catch (_: ArithmeticException) {
                        error = "金额超出范围或小数位过多"
                    } catch (e: IllegalArgumentException) { error = e.message }
                    catch (e: IllegalStateException) { error = e.message }
                }, Modifier.weight(1f).heightIn(min = 52.dp).testTag("transaction_save"), enabled = !saving && state.ledgerId != null) { Text("保存") }
            }
        }
    }
    BoxWithConstraints(modifier.fillMaxSize().imePadding().padding(horizontal = 16.dp)) {
        val compact = maxHeight < (if (transfer) 440.dp else 460.dp) || LocalDensity.current.fontScale > 1.3f || path.length > 35
        val scrollFooter = maxHeight < 200.dp
        Column(Modifier.fillMaxSize()) {
            if (!compact) header()
            key(kind) {
                CategoryGrid(categories, selected, Modifier.weight(1f), if (compact) header else null,
                    if (scrollFooter) footer else null) { category = it; error = null }
            }
            if (!scrollFooter) footer()
        }
    }
    if (calculator) CalculatorDialog(amount, currency, { calculator = false }) { amount = it; calculator = false }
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
private fun AccountChoice(label: String, tag: String, accounts: List<AccountBalance>, id: Long?, modifier: Modifier, select: (Long) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        Column(Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag(tag).clickable { expanded = true }) {
            Text(label, style = MaterialTheme.typography.labelLarge)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(accounts.find { it.id == id }?.name ?: "请选择", Modifier.weight(1f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Icon(Icons.Default.ExpandMore, null)
            }
        }
        DropdownMenu(expanded, { expanded = false }) {
            if (accounts.isEmpty()) DropdownMenuItem({ Text("暂无可选账户") }, {}, enabled = false)
            accounts.forEach {
                DropdownMenuItem({ Text("${it.name}（${it.currencyCode}）") }, { select(it.id); expanded = false },
                    enabled = !it.isArchived)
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

@Composable
private fun CategoryGrid(
    categories: List<CategoryEntity>, current: CategoryEntity?, modifier: Modifier,
    header: (@Composable () -> Unit)?, footer: (@Composable () -> Unit)?, choose: (Long) -> Unit
) {
    val groups = remember(categories) { categories.filter { it.isActive }.groupBy { it.parentId } }
    val rows = remember(groups) { groups[null].orEmpty().chunked(4) }
    var expanded by rememberSaveable { mutableStateOf(current?.parentId ?: current?.id?.takeIf { !groups[it].isNullOrEmpty() }) }
    val scroll = rememberLazyListState()
    var reveal by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(reveal) {
        val row = reveal ?: return@LaunchedEffect
        val index = row + if (header == null) 0 else 1
        val layout = scroll.layoutInfo
        if ((layout.visibleItemsInfo.find { it.index == index }?.let { it.offset + it.size } ?: Int.MAX_VALUE)
            > layout.viewportEndOffset - 100) scroll.animateScrollToItem(index)
        reveal = null
    }
    LazyColumn(modifier.fillMaxWidth().testTag("category_grid"), state = scroll) {
        if (header != null) item { header() }
        rows.forEachIndexed { index, line ->
            item(key = "row_${line.first().id}") {
                CategoryLine(line, false, expanded, current?.id) { id ->
                    val collapse = expanded == id && current?.id == id
                    expanded = id.takeUnless { collapse || groups[it].isNullOrEmpty() }
                    reveal = if (expanded != null) index else null
                    choose(id)
                }
            }
            if (line.any { it.id == expanded }) {
                items(groups[expanded].orEmpty().chunked(4), key = { "sub_${it.first().id}" }) {
                    CategoryLine(it, true, null, current?.id, choose)
                }
            }
        }
        if (footer != null) item { footer() }
    }
}

@Composable
private fun CategoryLine(
    line: List<CategoryEntity>, child: Boolean, open: Long?, chosen: Long?, click: (Long) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(color = if (child) colors.surfaceContainerLow else colors.surface) {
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
                    color = if (active) colors.primaryContainer else androidx.compose.ui.graphics.Color.Transparent,
                    border = if (expanded || active) BorderStroke(1.dp, colors.primary) else null
                ) {
                    Column(Modifier.heightIn(min = if (child) 48.dp else 64.dp),
                        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        if (!child) CategoryIcon(category)
                        Text((if (active) "✓ " else if (expanded) "⌄ " else "") + category.name,
                            style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            if (line.size < 4) Spacer(Modifier.weight((4 - line.size).toFloat()))
        }
    }
}
