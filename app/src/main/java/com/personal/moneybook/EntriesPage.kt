package com.personal.moneybook

import androidx.compose.foundation.clickable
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
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import java.time.YearMonth
import androidx.compose.foundation.lazy.itemsIndexed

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

@Composable
internal fun EntriesPage(
    state: DashboardState, month: YearMonth?, selectMonth: (YearMonth?) -> Unit,
    expanded: Boolean, toggle: () -> Unit, modifier: Modifier,
    onEdit: (TransactionRow) -> Unit, onDelete: (TransactionRow) -> Unit
) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable(stateSaver = entryQuerySaver) { mutableStateOf(EntryQuery()) }
    var advanced by remember { mutableStateOf(false) }
    androidx.activity.compose.BackHandler(searching) { searching = false }
    val rows = remember(month, state.transactions, state.categories, searching, query) {
        if (searching) query.filter(state.transactions, state.categories.associateBy { it.id })
        else entriesFor(state.transactions, month)
    }
    val groups = remember(rows) { rows.groupBy { it.occurredAtEpochDay } }
    val categories = remember(state.categories) { state.categories.associateBy { it.id } }
    val focus = month ?: YearMonth.now()
    Column(modifier.fillMaxSize()) {
        if (searching) {
            OutlinedTextField(query.text, { query = query.copy(text = it) },
                Modifier.fillMaxWidth().padding(horizontal = 12.dp), singleLine = true,
                placeholder = { Text("备注、分类或账户") },
                leadingIcon = { IconButton({ searching = false }) { Icon(Icons.Default.ArrowBack,"退出搜索") } },
                trailingIcon = { IconButton({ advanced = true }) { Icon(Icons.Default.FilterList,"高级筛选") } })
            val range = query.period?.let { "${it.start} 至 ${it.end}" } ?: "全部历史"
            Text("共 ${rows.size} 笔 · $range", Modifier.padding(12.dp))
            if (advanced) SearchOptions(state,query,{ advanced = false }) { query = it; advanced = false }
        } else {
        Row(Modifier.fillMaxWidth(), Arrangement.Center, Alignment.CenterVertically) {
            IconButton({ selectMonth(focus.minusMonths(1)) }, enabled = focus > YearMonth.of(1, 1)) {
                Icon(Icons.Default.ChevronLeft, "上个月")
            }
            TextButton({ choosing = true }, Modifier.testTag("month")) {
                Text(month?.let { "${it.year}年${it.monthValue}月" } ?: "全部账单",
                    style = MaterialTheme.typography.titleLarge)
            }
            IconButton({ selectMonth(focus.plusMonths(1)) }, enabled = focus < YearMonth.of(9999, 12)) {
                Icon(Icons.Default.ChevronRight, "下个月")
            }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.Center) {
            FilterChip(month == YearMonth.now(), { selectMonth(YearMonth.now()) }, { Text("本月") })
            Spacer(Modifier.width(12.dp))
            FilterChip(month == null, { selectMonth(null) }, { Text("全部") })
            IconButton({ searching = true }) { Icon(Icons.Default.Search,"搜索账单") }
        }
            }
        key(month,searching,query) {
            LazyColumn(Modifier.weight(1f).testTag("entries"), contentPadding = PaddingValues(bottom = 96.dp)) {
                item {
                    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        Column(Modifier.padding(16.dp)) {
                            remember(rows) { totals(rows) }.forEach { sum ->
                                Text(sum.currency, style = MaterialTheme.typography.labelMedium)
                                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) {
                                    listOf("收入" to sum.income, "支出" to sum.expense, "结余" to sum.net).forEach { (label, value) ->
                                        Column(Modifier.weight(1f)) {
                                            Text(label, style = MaterialTheme.typography.bodySmall)
                                            Text(sum.format(value), Modifier.testTag("${sum.currency}_$label"),
                                                color = when(label) {
                                                    "收入" -> MaterialTheme.colorScheme.primary
                                                    "支出" -> MaterialTheme.colorScheme.error
                                                    else -> MaterialTheme.colorScheme.onSurface
                                                },
                                                style = MaterialTheme.typography.titleMedium)
                                        }
                                    }
                                }
                            }
                            if (state.accounts.isNotEmpty()) {
                                HorizontalDivider(Modifier.padding(top = 12.dp))
                                Row(Modifier.fillMaxWidth().clickable(onClick = toggle).heightIn(min = 48.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Text("账户实际余额", Modifier.weight(1f))
                                    Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                        if (expanded) "收起余额" else "展开余额")
                                }
                                if (expanded) state.accounts.forEach {
                                    Row {
                                        Text(it.name, Modifier.weight(1f))
                                        Text("${it.currencyCode} ${MoneyAmount.format(it.balanceMinor, it.currencyCode)}", Modifier.testTag("balance_${it.id}"))
                                    }
                                }
                            }
                        }
                    }
                    Text("账单明细", Modifier.padding(16.dp).testTag("entries_title"), style = MaterialTheme.typography.titleMedium)
                    if (state.loading) CircularProgressIndicator()
                    else if (rows.isEmpty()) Column(Modifier.padding(horizontal = 24.dp)) {
                        Text(if (searching) "没有匹配的账单" else "还没有账单", style = MaterialTheme.typography.titleLarge)
                        if (!searching) Text(if (state.accounts.isEmpty()) "请先到“我的”添加账户，再点击右下角 + 记一笔。" else "点击右下角 + 记录收入或支出。")
                    }
                }
                groups.forEach { (day, bills) ->
                    item(key = "day$day") {
                        Column(Modifier.padding(horizontal = 16.dp)) {
                            Text(LocalDate.ofEpochDay(day).toString(), Modifier.testTag("day_$day"), fontWeight = FontWeight.SemiBold)
                            remember(bills) { totals(bills) }.forEach {
                                Text(androidx.compose.ui.text.buildAnnotatedString {
                                    append("${it.currency}   收入 ")
                                    pushStyle(androidx.compose.ui.text.SpanStyle(color = MaterialTheme.colorScheme.primary))
                                    append(it.format(it.income))
                                    pop()
                                    append("   支出 ")
                                    pushStyle(androidx.compose.ui.text.SpanStyle(color = MaterialTheme.colorScheme.error))
                                    append(it.format(it.expense))
                                    pop()
                                },
                                    style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    val mixed = bills.any { it.currencyCode != bills.first().currencyCode }
                    itemsIndexed(bills, key = { _, row -> row.id }) { index, row ->
                        if (mixed && bills.getOrNull(index - 1)?.currencyCode != row.currencyCode) {
                            Text(row.currencyCode, Modifier.padding(horizontal = 16.dp).testTag("currency_${row.id}"),
                                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        }
                        val category = categories[row.categoryId]
                        TransactionListItem(row, category, categories[category?.parentId]?.name, { onEdit(row) }, { onDelete(row) })
                        HorizontalDivider()
                    }
                }
            }
        }
    }
    if (choosing) {
        var year by rememberSaveable { mutableIntStateOf(focus.year) }
        AlertDialog(onDismissRequest = { choosing = false }, title = {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                IconButton({ year-- }, enabled = year > 1) { Icon(Icons.Default.ChevronLeft, "上一年") }
                Text("${year}年")
                IconButton({ year++ }, enabled = year < 9999) { Icon(Icons.Default.ChevronRight, "下一年") }
            }
        }, text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                (1..12).chunked(3).forEach { line ->
                    Row {
                        line.forEach { number ->
                            val value = YearMonth.of(year, number)
                            FilterChip(value == month, { selectMonth(value); choosing = false },
                                { Text("${number}月") }, Modifier.weight(1f).padding(2.dp))
                        }
                    }
                }
            }
        }, confirmButton = { TextButton({ choosing = false }) { Text("取消") } })
    }
}

@Composable
internal fun TransactionListItem(
    row: TransactionRow, category: CategoryEntity?, parent: String?, onEdit: (() -> Unit)?, onDelete: (() -> Unit)?
) {
    val title = listOfNotNull(parent, category?.name ?: row.categoryName).joinToString(" › ")
    val income = row.kind == TransactionKind.INCOME
    val sign = if (income) "+" else "−"
    val amount = sign + MoneyAmount.format(row.amountMinor, row.currencyCode)
    BoxWithConstraints(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)) {
        val measure = rememberTextMeasurer()
        val style = LocalTextStyle.current.merge(MaterialTheme.typography.headlineMedium).copy(
            fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp)
        val available = constraints.maxWidth - with(androidx.compose.ui.platform.LocalDensity.current) { 110.dp.roundToPx() }
        fun width(size: Int) = measure.measure(amount, style.copy(fontSize = size.sp), maxLines = 1).size.width
        val stacked = width(28) + measure.measure("餐饮", MaterialTheme.typography.bodyLarge).size.width +
            with(androidx.compose.ui.platform.LocalDensity.current) { 44.dp.roundToPx() } > available
        val size = (28 downTo 6).firstOrNull { width(it) <= available } ?: 6
        val info: @Composable (Modifier) -> Unit = { modifier ->
            Row(modifier, verticalAlignment = Alignment.CenterVertically) {
                CategoryIcon(category)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, Modifier.testTag("title_${row.id}"), style = MaterialTheme.typography.bodyLarge,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(row.accountName, Modifier.testTag("detail_${row.id}"), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (row.note.isNotBlank()) Text(row.note, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        val actions: @Composable () -> Unit = {
            val amountWidth = with(androidx.compose.ui.platform.LocalDensity.current) { (width(size) + 6).toDp() }
            Text(amount, Modifier.width(amountWidth).testTag("amount_${row.id}"),
                style = style.copy(fontSize = size.sp, lineHeight = (size + 8).sp), maxLines = 1,
                color = if (income) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
            if (onEdit != null) IconButton(onEdit, Modifier.testTag("edit_${row.id}")) { Icon(Icons.Default.Edit, "编辑账单") }
            if (onDelete != null) IconButton(onDelete, Modifier.testTag("delete_${row.id}")) { Icon(Icons.Default.DeleteOutline, "删除账单") }
        }
        if (stacked) Column {
            info(Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth(), Arrangement.End, Alignment.CenterVertically) { actions() }
        } else Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
            info(Modifier.weight(1f).padding(end = 4.dp))
            actions()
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
                    FilterChip(filter.kind == kind, { filter = filter.copy(kind = kind,category = null) }, { Text(label) })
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
