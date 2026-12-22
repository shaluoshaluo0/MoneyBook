package com.personal.moneybook

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.personal.moneybook.data.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

private val periods = mapOf(BillFrequency.WEEKLY to "每周", BillFrequency.MONTHLY to "每月", BillFrequency.YEARLY to "每年")

@Composable
internal fun RecurringPage(state: DashboardState, vm: MoneyBookViewModel, exit: () -> Unit) {
    val context = LocalContext.current
    val settings = context.billSettings()
    var notify by remember { mutableStateOf(settings.getBoolean("notify", false) &&
        (Build.VERSION.SDK_INT < 33 || context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)) }
    fun enable(value: Boolean) { notify = value; settings.edit().putBoolean("notify",value).apply() }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { enable(it) }
    val scope = rememberCoroutineScope()
    val rules by vm.recurring.rules.collectAsStateWithLifecycle(emptyList())
    var editing by remember { mutableStateOf<RecurringBill?>(null) }
    var form by remember { mutableStateOf(false) }
    var period by remember { mutableStateOf(BillFrequency.MONTHLY) }
    var pending by remember { mutableStateOf<RecurringBill?>(null) }
    var saving by remember { mutableStateOf(false) }
    val host = remember { SnackbarHostState() }
    fun save(old: RecurringBill?, value: RecurringBill?) {
        if (saving) return
        saving = true
        scope.launch {
            try {
                vm.recurring.change(old,value)
                form = false
                pending = null
                vm.catchUp()
            } catch (e: Exception) {
                scope.launch { host.showSnackbar(e.message ?: "操作失败，请重试") }
            } finally { saving = false }
        }
    }
    fun back() { if (!saving) { if (form) form = false else exit() } }
    BackHandler { back() }
    Scaffold(snackbarHost = { SnackbarHost(host) }, topBar = {
        Row(Modifier.statusBarsPadding().fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            TextButton({ back() }) { Text("← 返回") }
            Text(if (!form) "周期账单" else if (editing == null) "新增周期账单" else "编辑周期账单",
                style = MaterialTheme.typography.titleLarge)
        }
    }) { padding ->
        val modifier = Modifier.padding(padding)
        if (form) {
            val old = editing
            val original = old?.let { r ->
                val account = state.accounts.firstOrNull { it.id == r.accountId }
                val category = state.categories.firstOrNull { it.id == r.categoryId }
                if (account == null || category == null) null else TransactionRow(r.id,category.kind,r.amount,
                    account.currencyCode,account.id,category.id,r.firstDay,r.note,account.name,category.name,r.seconds)
            }
            Column(modifier) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
                    periods.forEach { (key,label) ->
                        FilterChip(period == key, { period = key }, { Text(label) })
                    }
                }
                Text("日期为首次记账日。短月取月末，过期自动补记。", Modifier.padding(horizontal = 16.dp),
                    style = MaterialTheme.typography.bodySmall)
                TransactionForm(state, { LocalDate.now() }, original, Modifier.weight(1f), saving, onCancel = null) { draft ->
                    val day = draft.date.toEpochDay()
                    val unchanged = old != null && old.firstDay == day && old.frequency == period.name
                    require(unchanged || !draft.date.isBefore(LocalDate.now())) { "首次记账日不能早于今天" }
                    if (!unchanged && old != null && old.nextIndex > 0) {
                        require(draft.date.isAfter(old.schedule().dateAt(old.nextIndex - 1))) { "新起始日须晚于上次入账日" }
                    }
                    save(old, RecurringBill(old?.id ?: 0, draft.accountId, requireNotNull(draft.categoryId),
                        draft.amountMinor,draft.note,day,draft.secondOfDay ?: 0,period.name,
                        if (unchanged) old!!.nextIndex else 0,old?.paused ?: false))
                }
            }
        } else LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
            item {
                ListItem(headlineContent = { Text("记账通知") }, trailingContent = {
                    Switch(notify, { enabled ->
                        if (enabled && Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        else enable(enabled)
                    })
                })
                Button({
                    editing = null
                    period = BillFrequency.MONTHLY
                    form = true
                }, Modifier.fillMaxWidth(), enabled = state.accounts.isNotEmpty() && !saving) { Text("＋ 新增周期账单") }
                if (state.accounts.isEmpty()) Text("请先到“我的”添加账户")
                Text("系统可能延迟执行，下次运行时按原日期补记。恢复暂停的规则也会补齐暂停期间的账单。",
                    style = MaterialTheme.typography.bodySmall)
            }
            listOf(false,true).forEach { paused ->
                val group = rules.filter { it.paused == paused && state.accounts.any { a -> a.id == it.accountId } }.sortedBy { it.nextDate() }
                if (group.isNotEmpty()) item { Text(if (paused) "已暂停" else "执行中", style = MaterialTheme.typography.titleMedium) }
                items(group,key = { it.id }) { bill ->
                    val account = state.accounts.first { it.id == bill.accountId }
                    val category = state.categories.find { it.id == bill.categoryId }
                    val income = category?.kind == "income"
                    ListItem(headlineContent = { Text(bill.note.ifBlank { category?.name.orEmpty() }) },
                        supportingContent = {
                            Text("${periods[BillFrequency.valueOf(bill.frequency)]} · ${account.name}\n下次 ${bill.nextDate()} ${LocalTime.ofSecondOfDay(bill.seconds.toLong())}")
                        }, trailingContent = {
                            Text((if (income) "+" else "−") + MoneyAmount.format(bill.amount,account.currencyCode) + " " + account.currencyCode,
                                color = if (income) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                        }, modifier = Modifier.clickable(!saving) {
                            editing = bill
                            period = BillFrequency.valueOf(bill.frequency)
                            form = true
                        })
                    Row(Modifier.fillMaxWidth(), Arrangement.End) {
                        TextButton({ save(bill,bill.copy(paused = !paused)) }) { Text(if (paused) "恢复并补记" else "暂停") }
                        TextButton({ pending = bill }) { Text("删除") }
                    }
                    HorizontalDivider()
                }
            }
        }
    }
    pending?.let { bill ->
        AlertDialog(onDismissRequest = { pending = null }, title = { Text("删除周期规则？") },
            text = { Text("已生成的账单将保留。") },
            confirmButton = { TextButton({ save(bill,null) }) { Text("删除") } },
            dismissButton = { TextButton({ pending = null }) { Text("取消") } })
    }
}
