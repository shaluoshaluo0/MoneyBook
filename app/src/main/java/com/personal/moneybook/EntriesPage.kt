package com.personal.moneybook

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter

@Composable
internal fun EntriesPage(
    state: DashboardState, month: YearMonth?, selectMonth: (YearMonth?) -> Unit,
    expanded: Boolean, toggle: () -> Unit, modifier: Modifier,
    onEdit: (TransactionRow) -> Unit, onDelete: (TransactionRow) -> Unit
) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    val rows = remember(month, state.transactions) { entriesFor(state.transactions, month) }
    val groups = remember(rows) { rows.groupBy { it.occurredAtEpochDay } }
    val categories = remember(state.categories) { state.categories.associateBy { it.id } }
    val focus = month ?: YearMonth.now()
    Column(modifier.fillMaxSize()) {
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
        }
        key(month) {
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
                                                style = MaterialTheme.typography.titleMedium)
                                        }
                                    }
                                }
                            }
                            if (state.accounts.any { !it.isArchived }) {
                                HorizontalDivider(Modifier.padding(top = 12.dp))
                                Row(Modifier.fillMaxWidth().clickable(onClick = toggle).heightIn(min = 48.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Text("账户实际余额", Modifier.weight(1f))
                                    Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                        if (expanded) "收起余额" else "展开余额")
                                }
                                if (expanded) state.accounts.filterNot { it.isArchived }.forEach {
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
                        Text("还没有账单", style = MaterialTheme.typography.titleLarge)
                        Text(if (state.accounts.none { !it.isArchived }) "请先到“我的”添加账户，再点击右下角 + 记一笔。" else "点击右下角 + 记录收入、支出或转账。")
                    }
                }
                groups.forEach { (day, bills) ->
                    item(key = "day$day") {
                        Column(Modifier.padding(horizontal = 16.dp)) {
                            Text(LocalDate.ofEpochDay(day).toString(), fontWeight = FontWeight.SemiBold)
                            remember(bills) { totals(bills) }.forEach {
                                Text("${it.currency}   收入 ${it.format(it.income)}   支出 ${it.format(it.expense)}",
                                    style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    items(bills, key = { it.id }) { row ->
                        TransactionListItem(row, categories[row.categoryId], { onEdit(row) }, { onDelete(row) })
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
private fun TransactionListItem(row: TransactionRow, category: CategoryEntity?, onEdit: () -> Unit, onDelete: () -> Unit) {
    val date = remember(row.occurredAtEpochDay) { LocalDate.ofEpochDay(row.occurredAtEpochDay).toString() }
    val title = when (row.kind) {
        TransactionKind.INCOME -> row.categoryName ?: "收入"
        TransactionKind.EXPENSE -> row.categoryName ?: "支出"
        else -> "账户转账"
    }
    val amount = MoneyAmount.format(row.amountMinor, row.currencyCode)
    val amountText = when (row.kind) {
        TransactionKind.INCOME -> "+${row.currencyCode} $amount"
        TransactionKind.EXPENSE -> "−${row.currencyCode} $amount"
        else -> "${row.currencyCode} $amount"
    }
    ListItem(
        leadingContent = { if (row.kind == TransactionKind.TRANSFER) Icon(Icons.Filled.ArrowForward, "转账") else CategoryIcon(category) },
        headlineContent = { Text(title) },
        supportingContent = {
            Text(buildString {
                append(date); row.secondOfDay?.let { append(" " + LocalTime.ofSecondOfDay(it.toLong()).format(DateTimeFormatter.ofPattern("HH:mm:ss"))) }; append(" · "); append(row.accountName)
                row.toAccountName?.let { append(" → "); append(it) }
                if (row.note.isNotBlank()) { append(" · "); append(row.note) }
            }, Modifier.testTag("detail_${row.id}"))
        },
        trailingContent = {
            Column(horizontalAlignment = Alignment.End) {
                Text(amountText, Modifier.testTag("amount_${row.id}"), fontWeight = FontWeight.SemiBold)
                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_${row.id}")) { Icon(Icons.Filled.Edit, "编辑账单") }
                    IconButton(onClick = onDelete) { Icon(Icons.Filled.DeleteOutline, "删除账单") }
                }
            }
        }
    )
}
