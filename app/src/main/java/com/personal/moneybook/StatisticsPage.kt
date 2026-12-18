package com.personal.moneybook

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Paid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.personal.moneybook.data.*
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private fun ScopeFilter.caption() = when (mode) {
    PeriodMode.MONTH -> "${start.year}年${start.monthValue}月"
    PeriodMode.YEAR -> "${start.year}年"
    PeriodMode.CUSTOM -> "$start 至 $end"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PeriodControl(date: ScopeFilter, change: (ScopeFilter) -> Unit) {
    var choosing by remember { mutableIntStateOf(0) }
    val day = date.start
    val month = date.mode == PeriodMode.MONTH
    fun set(value: LocalDate) = change(if (month) ScopeFilter.month(value) else ScopeFilter.year(value))
    if (date.mode == PeriodMode.CUSTOM) {
        Column(Modifier.fillMaxWidth().padding(start = 48.dp)) {
            listOf("开始  $day", "结束  ${date.end}").forEachIndexed { index, label ->
                Box(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .testTag(if (index == 0) "start" else "end")
                    .clickable { choosing = index + 1 }, contentAlignment = Alignment.CenterStart) {
                    FittedText(label, Modifier, 17, MaterialTheme.colorScheme.onSurface, androidx.compose.ui.text.style.TextAlign.Start)
                }
            }
        }
    } else {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            fun shift(n: Long) = if (month) day.plusMonths(n) else day.plusYears(n)
            IconButton({ set(shift(-1)) }, enabled = shift(-1).year >= 1) { Text("＜") }
            Row(Modifier.weight(1f).heightIn(min = 48.dp).testTag("choose_period").clickable { choosing = 3 },
                verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    FittedText(date.caption(), Modifier, 18, MaterialTheme.colorScheme.onSurface, androidx.compose.ui.text.style.TextAlign.Start)
                }
                Icon(Icons.Default.ExpandMore, null)
            }
            IconButton({ set(shift(1)) }, enabled = shift(1).year <= 9999) { Text("＞") }
        }
    }
    if (choosing == 3) {
        var year by remember { mutableStateOf(day.year.toString()) }
        var m by remember { mutableIntStateOf(day.monthValue) }
        AlertDialog(onDismissRequest = { choosing = 0 }, title = { Text(if (month) "选择年月" else "选择年份") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    OutlinedTextField(year, { if (it.length <= 4 && it.all(Char::isDigit)) year = it },
                        Modifier.testTag("year_input"), label = { Text("年份") }, singleLine = true)
                    if (month) for (line in 0..3) Row {
                        for (i in 1..3) {
                            val value = line * 3 + i
                            FilterChip(value == m, { m = value }, { Text("${value}月") }, Modifier.weight(1f))
                        }
                    }
                }
            }, confirmButton = {
                TextButton({ set(LocalDate.of(year.toInt(),m,1)); choosing = 0 },
                    enabled = (year.toIntOrNull() ?: 0) in 1..9999) { Text("确定") }
            }, dismissButton = { TextButton({ choosing = 0 }) { Text("取消") } })
    } else if (choosing != 0) {
        val start = choosing == 1
        val picker = rememberDatePickerState(DatePickerDate.toMillis(if (start) day else date.end))
        val chosen = picker.selectedDateMillis?.let(DatePickerDate::fromMillis)
        val valid = chosen != null && (if (start) chosen <= date.end else chosen >= day)
        DatePickerDialog(onDismissRequest = { choosing = 0 }, confirmButton = {
            TextButton({
                chosen?.let { change(if (start) date.copy(start = it) else date.copy(end = it)) }
                choosing = 0
            }, enabled = valid) { Text("确定") }
        }, dismissButton = { TextButton({ choosing = 0 }) { Text("取消") } }) {
            DatePicker(picker, title = { Text(if (!valid) "开始日期不能晚于结束日期" else if (start) "选择开始日期" else "选择结束日期",
                Modifier.padding(16.dp)) })
        }
    }
}

@Composable
private fun Options(titles: List<String>, selected: Int, choose: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().background(if (titles.size == 2) colors.surfaceContainer else colors.surface,
        RoundedCornerShape(16.dp)).padding(4.dp)) {
        titles.forEachIndexed { i, title ->
            Choice(title, i == selected, Modifier.weight(1f).testTag("select_$title")) { choose(i) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StatisticsPage(state: DashboardState, today: LocalDate, navigation: @Composable () -> Unit = {}, exit: () -> Unit) {
    val currencies = remember(state.accounts) {
        state.accounts.map { it.currencyCode }.distinct().ifEmpty { listOf("CNY") }
    }
    var currency by rememberSaveable { mutableStateOf(if ("CNY" in currencies) "CNY" else currencies.first()) }
    var account by rememberSaveable { mutableStateOf<Long?>(null) }
    var mode by rememberSaveable { mutableStateOf(PeriodMode.MONTH) }
    var month by rememberSaveable { mutableStateOf(today) }
    var year by rememberSaveable { mutableStateOf(today) }
    var start by rememberSaveable { mutableStateOf(today.withDayOfMonth(1)) }
    var end by rememberSaveable { mutableStateOf(today) }
    var kind by rememberSaveable { mutableStateOf(TransactionKind.EXPENSE) }
    val date = when (mode) {
        PeriodMode.MONTH -> ScopeFilter.month(month)
        PeriodMode.YEAR -> ScopeFilter.year(year)
        PeriodMode.CUSTOM -> ScopeFilter(mode,start,end)
    }
    var leafYear by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    val filter = (leafYear?.let { ScopeFilter.year(it) } ?: date).copy(currency = currency, account = account)
    var report by remember(filter, state) { mutableStateOf<Statistics?>(null) }
    LaunchedEffect(filter, state) {
        report = withContext(Dispatchers.Default) { Statistics(filter,state.categories,state.transactions) }
    }
    val label = if (kind == TransactionKind.EXPENSE) "支出" else "收入"
    val rootList = rememberLazyListState()
    var parent by rememberSaveable { mutableStateOf<Long?>(null) }
    var leaf by rememberSaveable { mutableStateOf<Long?>(null) }
    var detail by rememberSaveable { mutableStateOf(false) }
    var period by rememberSaveable { mutableStateOf<Int?>(null) }
    val childList = rememberLazyListState()
    val trendList = rememberLazyListState()
    fun back() {
        when {
            detail -> {
                detail = false
                period = null
                if (mode == PeriodMode.MONTH) leaf = null
            }
            leaf != null -> { leaf = null; leafYear = null }
            parent != null -> parent = null
            else -> exit()
        }
    }
    val pageTitle = when {
        detail -> "账单明细"
        leaf != null -> if (leaf == parent) "未细分" else state.categories.find { it.id == leaf }?.name.orEmpty()
        parent != null -> state.categories.find { it.id == parent }?.name.orEmpty()
        else -> "统计"
    }
    BackHandler { back() }
    Scaffold(bottomBar = { if (parent == null && leaf == null && !detail) navigation() }, topBar = {
        if (parent != null || leaf != null || detail) CenterAlignedTopAppBar(title = { Text(pageTitle, Modifier.horizontalScroll(rememberScrollState()), maxLines = 1) }, navigationIcon = {
            IconButton({ back() }, Modifier.testTag("stat_back")) { Icon(Icons.Default.ArrowBack,"返回") }
        })
    }) { padding ->
        val stats = report?.takeIf { it.filter == filter }
        if (stats == null) {
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        val ranks = remember(stats,kind) { stats.ranks(kind) }
        val total = if (kind == TransactionKind.EXPENSE) stats.expense else stats.income
        val rootTints = chartColors(ranks)
        val parentId = parent
        val leafId = leaf
        if (parentId != null) {
            val parentRank = ranks.find { it.category.id == parentId } ?: return@Scaffold
            val children = remember(stats,kind,parentId,leafId) {
                val list = stats.ranks(kind,parentId)
                val parentCategory = parentRank.category
                val direct = parentCategory.copy(name = "未细分",
                    colorArgb = parentCategory.colorArgb.takeIf { it in palette } ?: palette[defaults(name = parentCategory.name).second],
                    icon = resolvedGlyph(parentCategory.icon,parentCategory.name).key)
                if (leafId == parentId && list.none { it.category.id == parentId }) {
                    list + Rank(direct,java.math.BigDecimal.ZERO)
                } else list.map { if (it.category.id == parentId) it.copy(category = direct) else it }
            }
            val childTints = chartColors(children)
            val child = children.find { it.category.id == leafId }
            val name = parentRank.category.name
            val accountName = state.accounts.find { it.id == account }?.name ?: "全部账户"
            val context = "${filter.caption()} · $accountName · $currency · $label"
            val unit = if (mode == PeriodMode.YEAR) "月" else "年"
            val modifier = Modifier.padding(padding).fillMaxSize().silverWash().testTag("stats")
            val insets = PaddingValues(16.dp)
            val spacing = Arrangement.spacedBy(12.dp)
            if (detail) {
                var bills by remember(stats,leafId,period) { mutableStateOf<List<TransactionRow>?>(null) }
                LaunchedEffect(stats,leafId,period) {
                    bills = withContext(Dispatchers.Default) { stats.details(kind,parentId,leafId,period) }
                }
                LazyColumn(modifier,contentPadding = insets,verticalArrangement = spacing) {
                    item {
                        Text(name + (child?.let { " › " + it.category.name } ?: "") +
                            (period?.let { " · $it$unit" } ?: ""),style = MaterialTheme.typography.titleMedium)
                        Text(context,style = MaterialTheme.typography.bodySmall)
                    }
                    val rows = bills
                    if (rows == null) item { CircularProgressIndicator() }
                    else if (rows.isEmpty()) item { Text("暂无符合条件的账单") }
                    else items(rows,key = { it.id }) { row ->
                        val category = stats.byId[row.categoryId]
                        Column {
                            val time = row.secondOfDay?.let { java.time.LocalTime.ofSecondOfDay(it.toLong()).toString() }
                            Text("${LocalDate.ofEpochDay(row.occurredAtEpochDay)}  ${time.orEmpty()}",
                                style = MaterialTheme.typography.labelMedium)
                            TransactionListItem(row,category,stats.byId[category?.parentId]?.name)
                            HorizontalDivider()
                        }
                    }
                }
            } else if (child != null && leafId != null) {
                val annual = mode == PeriodMode.YEAR
                val color = childTints.getValue(child.category.id)
                var series by remember(stats,leafId) { mutableStateOf<List<Bar>>(emptyList()) }
                LaunchedEffect(stats,leafId) {
                    series = withContext(Dispatchers.Default) { stats.bars(leafId) }
                }
                LazyColumn(modifier,trendList,insets,verticalArrangement = spacing) {
                    item {
                        if (annual) PeriodControl(filter) { leafYear = it.start }
                        Text(context,style = MaterialTheme.typography.bodySmall)
                        Text("总$label  ${child.amount.display(currency)}",color = if (kind == "expense") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,style = MaterialTheme.typography.headlineSmall)
                        Text("${unit}均$label  ${stats.average(child.amount).display(currency)}  ·  占$name ${child.amount.share(parentRank.amount)}")
                        Text(if (annual) "按全年 12 个月计算" else "按涉及的 ${filter.periods.count()} 个年份计算，首尾年只计所选日期",
                            style = MaterialTheme.typography.bodySmall)
                    }
                    item { AmountBars(series,currency,unit,color) }
                    item {
                        OutlinedButton({ detail = true },Modifier.fillMaxWidth().testTag("all_bills")) {
                            Text(if (annual) "查看全年账单" else "查看全部账单")
                        }
                        Text("每${unit}金额明细",style = MaterialTheme.typography.titleMedium)
                    }
                    items(series) { bar ->
                        Row(Modifier.fillMaxWidth().testTag("period_${bar.period}").clickable {
                            period = bar.period
                            detail = true
                        }.padding(vertical = 10.dp),Arrangement.SpaceBetween) {
                            Text("${bar.period}$unit")
                            Text("${bar.first.display(currency)}  ›", color = if (kind == "expense") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            } else {
                val open: (Long) -> Unit = {
                    leaf = it
                    detail = mode == PeriodMode.MONTH
                    trendList.requestScrollToItem(0)
                }
                val months = remember(stats,kind,parentId) {
                    if (mode == PeriodMode.YEAR) stats.parentMonths(kind,parentId) else emptyList()
                }
                LazyColumn(modifier,childList,insets,verticalArrangement = spacing) {
                    item {
                        if (mode == PeriodMode.YEAR) PeriodControl(filter) { year = it.start }
                        Text(context,style = MaterialTheme.typography.bodySmall)
                    }
                    if (months.isNotEmpty()) item {
                        Text(name+"月度"+label,style=MaterialTheme.typography.titleMedium)
                        AmountBars(months,currency,"月",rootTints.getValue(parentId))
                    }
                    item { Distribution(children,"总$label",currency,childTints,open) }
                    item {
                        OutlinedButton({ detail = true },Modifier.fillMaxWidth().testTag("parent_bills")) { Text("查看分类账单") }
                        Text("二级分类排行榜",style = MaterialTheme.typography.titleMedium)
                    }
                    itemsIndexed(children, key = { _, childRank -> childRank.category.id }) { index, rank ->
                        RankingRow(rank, parentRank.amount, currency, childTints.getValue(rank.category.id), index + 1, open)
                    }
                }
            }
            return@Scaffold
        }
        val open: (Long) -> Unit = { parent = it; childList.requestScrollToItem(0) }
        val bars = stats.trend
        LazyColumn(Modifier.padding(padding).fillMaxSize().silverWash().testTag("stats"), state = rootList,
            contentPadding = PaddingValues(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                DragonSky(chibi = true) {
                    Column(Modifier.fillMaxWidth(if (LocalDragonTheme.current) .67f else 1f)) {
                        Box(Modifier.heightIn(min = 96.dp), contentAlignment = Alignment.CenterStart) {
                            PeriodControl(date) {
                                when (mode) {
                                    PeriodMode.MONTH -> month = it.start
                                    PeriodMode.YEAR -> year = it.start
                                    PeriodMode.CUSTOM -> { start = it.start; end = it.end }
                                }
                            }
                        }
                        Box(Modifier.padding(start = 15.dp)) {
                            Options(PeriodMode.entries.map { it.title }, mode.ordinal) { mode = PeriodMode.entries[it] }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        FilterMenu("统计账户",listOf(0L to "全部账户") + state.accounts.map { it.id to it.name },account ?: 0L) { id ->
                            account = id.takeIf { it != 0L }
                            state.accounts.find { it.id == id }?.let { currency = it.currencyCode }
                        }
                    }
                    if (LocalDragonTheme.current) Image(painterResource(R.drawable.silver_jewel), null, Modifier.width(67.dp))
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                        FilterMenu("统计币种",currencies.mapIndexed { i,c -> i.toLong() to c },
                            currencies.indexOf(currency).toLong()) {
                            currency = currencies[it.toInt()]
                            if (state.accounts.none { a -> a.id == account && a.currencyCode == currency }) account = null
                        }
                    }
                }
            }
            item {
                FilledTonalCardContent(stats)
            }
            if (bars.isNotEmpty()) item {
                Pearl(Modifier.padding(horizontal = 15.dp)) {
                    Column(Modifier.padding(horizontal = 15.dp, vertical = 12.dp)) {
                        AmountBars(bars, currency, if (mode == PeriodMode.MONTH) "日" else "月")
                    }
                }
            }
            item {
                Pearl(Modifier.padding(horizontal = 15.dp)) {
                    Column(Modifier.padding(horizontal = 15.dp, vertical = 12.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("分类统计", Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Box(Modifier.width(132.dp)) {
                                Options(listOf("支出","收入"), if (kind == TransactionKind.EXPENSE) 0 else 1) {
                                    kind = if (it == 0) TransactionKind.EXPENSE else TransactionKind.INCOME
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Distribution(ranks, "总$label", currency, rootTints, open)
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("分类排行榜", Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text("按${label}金额排序", color = MaterialTheme.colorScheme.secondary, fontSize = 12.sp)
                }
            }
            if (ranks.isEmpty()) item { Text("暂无分类", Modifier.padding(horizontal = 22.dp)) }
            itemsIndexed(ranks, key = { _, rank -> rank.category.id }) { index, rank ->
                Box(Modifier.padding(horizontal = 15.dp)) {
                    RankingRow(rank, total, currency, rootTints.getValue(rank.category.id), index + 1, open)
                }
            }
        }
    }
}

@Composable
private fun FilterMenu(label: String, options: List<Pair<Long, String>>, selectedId: Long, onSelect: (Long) -> Unit) {
    var expanded by remember(label, options) { mutableStateOf(false) }
    Box {
        Row(Modifier.heightIn(min = 48.dp).testTag(label).clickable { expanded = true }.padding(horizontal = 5.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(if (label == "统计账户") Icons.Outlined.AccountBalanceWallet else Icons.Outlined.Paid,
                label, Modifier.size(17.dp), tint = MaterialTheme.colorScheme.primary)
            Text(options.firstOrNull { it.first == selectedId }?.second.orEmpty(),
                Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp)
            Icon(Icons.Default.ExpandMore, null, Modifier.size(17.dp))
        }
        DropdownMenu(expanded, { expanded = false }) {
            options.forEach { (id, title) ->
                DropdownMenuItem({ Text(title) }, { expanded = false; onSelect(id) }, Modifier.testTag("option_$id"))
            }
        }
    }
}

@Composable
private fun FilledTonalCardContent(stats: Statistics) {
    Pearl(Modifier.padding(horizontal = 15.dp), scales = true) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("收入" to stats.income,"支出" to stats.expense,"结余" to stats.balance).forEach { (name,value) ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(name, fontSize = 13.sp, color = MaterialTheme.colorScheme.secondary)
                    FittedAmount(value.display(stats.filter.currency), Modifier.testTag("sum_$name"), 19,
                        when(name) {
                            "收入" -> IncomeGreen
                            "支出" -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.onSurface
                        })
                }
            }
        }
    }
}
