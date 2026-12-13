package com.personal.moneybook

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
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
private fun PeriodControl(date: ScopeFilter, change: (ScopeFilter) -> Unit) {
    var choosing by remember { mutableStateOf(0) }
    val day = date.start
    val month = date.mode == PeriodMode.MONTH
    fun set(value: LocalDate) = change(if (month) ScopeFilter.month(value) else ScopeFilter.year(value))
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        if (date.mode == PeriodMode.CUSTOM) {
            TextButton({ choosing = 1 }, Modifier.weight(1f).testTag("start")) { Text("开始  $day") }
            TextButton({ choosing = 2 }, Modifier.weight(1f).testTag("end")) { Text("结束  ${date.end}") }
        } else {
            fun shift(n: Long) = if (month) day.plusMonths(n) else day.plusYears(n)
            TextButton({ set(shift(-1)) }, enabled = shift(-1).year >= 1) { Text("＜") }
            TextButton({ choosing = 3 }, Modifier.weight(1f).testTag("choose_period")) { Text(date.caption()) }
            TextButton({ set(shift(1)) }, enabled = shift(1).year <= 9999) { Text("＞") }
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
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        titles.forEachIndexed { i, title ->
            FilterChip(i == selected, { choose(i) }, { Text(title) }, Modifier.weight(1f).testTag("select_$title"))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StatisticsPage(state: DashboardState, today: LocalDate, exit: () -> Unit) {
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
    val filter = date.copy(currency = currency, account = account)
    var report by remember(filter, state) { mutableStateOf<Statistics?>(null) }
    LaunchedEffect(filter, state) {
        report = withContext(Dispatchers.Default) { Statistics(filter,state.categories,state.transactions) }
    }
    val label = if (kind == TransactionKind.EXPENSE) "支出" else "收入"
    val rootList = rememberLazyListState()
    BackHandler { exit() }
    Scaffold(topBar = {
        CenterAlignedTopAppBar(title = { Text("统计") }, navigationIcon = {
            IconButton(exit, Modifier.testTag("stat_back")) { Icon(Icons.Default.ArrowBack,"返回") }
        })
    }) { padding ->
        val stats = report?.takeIf { it.filter == filter }
        if (stats == null) {
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        val ranks = remember(stats,kind) { stats.ranks(kind) }
        val total = if (kind == TransactionKind.EXPENSE) stats.expense else stats.income
        val bars = remember(stats) { stats.bars() }
        LazyColumn(Modifier.padding(padding).fillMaxSize().testTag("stats"), state = rootList,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Options(PeriodMode.entries.map { it.title },mode.ordinal) { mode = PeriodMode.entries[it] }
                PeriodControl(date) {
                    when (mode) {
                        PeriodMode.MONTH -> month = it.start
                        PeriodMode.YEAR -> year = it.start
                        PeriodMode.CUSTOM -> { start = it.start; end = it.end }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.weight(1.35f)) {
                        DropdownChoice("统计账户",listOf(0L to "全部账户") + state.accounts.map { it.id to it.name },account ?: 0L) { id ->
                            account = id.takeIf { it != 0L }
                            state.accounts.find { it.id == id }?.let { currency = it.currencyCode }
                        }
                    }
                    Box(Modifier.weight(1f)) {
                        DropdownChoice("统计币种",currencies.mapIndexed { i,c -> i.toLong() to c },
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
                Text("收支趋势", style = MaterialTheme.typography.titleMedium)
                AmountBars(bars,currency,if (mode == PeriodMode.MONTH) "日" else "月")
            }
            item {
                Text("分类统计", style = MaterialTheme.typography.titleMedium)
                Options(listOf("支出","收入"),if (kind == TransactionKind.EXPENSE) 0 else 1) {
                    kind = if (it == 0) TransactionKind.EXPENSE else TransactionKind.INCOME
                }
            }
            item { Distribution(ranks,"总$label",currency) {} }
            item { Text("分类排行榜",style = MaterialTheme.typography.titleMedium) }
            items(ranks) { RankingRow(it,total,currency) {} }
        }
    }
}

@Composable
private fun FilledTonalCardContent(stats: Statistics) {
    Card {
        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("收入" to stats.income,"支出" to stats.expense,"结余" to stats.balance).forEach { (name,value) ->
                Column(Modifier.weight(1f)) {
                    Text(name,style = MaterialTheme.typography.labelMedium)
                    Text(value.display(stats.filter.currency), Modifier.horizontalScroll(rememberScrollState()).testTag("sum_$name"),
                        style = MaterialTheme.typography.titleMedium, maxLines = 1)
                }
            }
        }
    }
}
