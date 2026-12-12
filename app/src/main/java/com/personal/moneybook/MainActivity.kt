package com.personal.moneybook

import android.os.Bundle
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.personal.moneybook.data.AccountBalance
import com.personal.moneybook.data.CategoryEntity
import com.personal.moneybook.data.CategoryKind
import com.personal.moneybook.data.MoneyAmount
import com.personal.moneybook.data.TransactionDraft
import com.personal.moneybook.data.TransactionKind
import com.personal.moneybook.data.TransactionRow
import java.time.LocalDate
import kotlinx.coroutines.launch

private enum class AppTab(val title: String, val icon: ImageVector) {
    Entries("明细", Icons.Filled.ReceiptLong), Statistics("统计", Icons.Filled.PieChart),
    Add("记账", Icons.Filled.AddCircle), Accounts("账户", Icons.Filled.AccountBalanceWallet),
    Mine("我的", Icons.Filled.Person)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.WHITE
        window.decorView.systemUiVisibility = window.decorView.systemUiVisibility or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        setContent {
            val vm: MoneyBookViewModel = viewModel(factory = MoneyBookViewModelFactory(application))
            MoneyBookApp(vm)
        }
    }
}

private class MoneyBookViewModelFactory(private val application: android.app.Application) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = MoneyBookViewModel(application) as T
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MoneyBookApp(viewModel: MoneyBookViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableStateOf(AppTab.Entries) }
    var editTransaction by remember { mutableStateOf<TransactionRow?>(null) }
    var savingTransaction by remember { mutableStateOf(false) }
    var deleteCandidate by remember { mutableStateOf<TransactionRow?>(null) }
    val showMessage: (String) -> Unit = { message -> scope.launch { snackbar.showSnackbar(message) } }

    LaunchedEffect(state.error) { state.error?.let { snackbar.showSnackbar(it) } }
    MaterialTheme {
        Scaffold(
            topBar = { CenterAlignedTopAppBar(title = { Text("随心记账", fontWeight = FontWeight.SemiBold) }) },
            snackbarHost = { SnackbarHost(snackbar) },
            bottomBar = {
                NavigationBar {
                    AppTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = selectedTab == tab,
                            onClick = {
                                if (tab != AppTab.Add) editTransaction = null
                                selectedTab = tab
                            },
                            icon = {
                                Icon(tab.icon, contentDescription = tab.title,
                                    modifier = Modifier.size(if (tab == AppTab.Add) 30.dp else 24.dp))
                            },
                            label = { Text(tab.title) },
                            alwaysShowLabel = true
                        )
                    }
                }
            }
        ) { padding ->
            when (selectedTab) {
                AppTab.Entries -> EntriesPage(
                    state = state,
                    modifier = Modifier.padding(padding),
                    onAdd = { editTransaction = null; selectedTab = AppTab.Add },
                    onEdit = { editTransaction = it; selectedTab = AppTab.Add },
                    onDelete = { deleteCandidate = it }
                )
                AppTab.Statistics -> PlaceholderPage("统计", "统计图表将在第三阶段完善。当前账单不会用示例数据填充统计。", Modifier.padding(padding))
                AppTab.Add -> TransactionForm(
                    state = state,
                    editing = editTransaction,
                    modifier = Modifier.padding(padding),
                    onCancel = { editTransaction = null; selectedTab = AppTab.Entries },
                    onSave = save@{ draft ->
                        if (savingTransaction) return@save
                        savingTransaction = true
                        scope.launch {
                            try {
                                viewModel.saveTransaction(draft)
                                editTransaction = null
                                selectedTab = AppTab.Entries
                                showMessage("账单已保存")
                            } catch (error: Exception) {
                                showMessage(error.message ?: "账单保存失败")
                            } finally {
                                savingTransaction = false
                            }
                        }
                    }
                )
                AppTab.Accounts -> AccountsPage(state, Modifier.padding(padding), viewModel, showMessage)
                AppTab.Mine -> CategoriesPage(state, Modifier.padding(padding), viewModel, showMessage)
            }
        }
    }

    deleteCandidate?.let { row ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("删除这笔账单？") },
            text = { Text("删除后账户余额会根据剩余账单重新计算。此操作无法撤销。") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        try { viewModel.deleteTransaction(row.id); showMessage("账单已删除") }
                        catch (error: Exception) { showMessage(error.message ?: "删除失败") }
                        deleteCandidate = null
                    }
                }) { Text("删除") }
            },
            dismissButton = { TextButton(onClick = { deleteCandidate = null }) { Text("取消") } }
        )
    }
}

@Composable
private fun EntriesPage(
    state: DashboardState,
    modifier: Modifier,
    onAdd: () -> Unit,
    onEdit: (TransactionRow) -> Unit,
    onDelete: (TransactionRow) -> Unit
) {
    Column(modifier.fillMaxSize()) {
        if (state.accounts.isNotEmpty()) {
            Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Text("账户余额", style = MaterialTheme.typography.titleMedium)
                    state.accounts.filterNot { it.isArchived }.forEach { account ->
                        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(account.name)
                            Text("${account.currencyCode} ${MoneyAmount.format(account.balanceMinor, account.currencyCode)}", fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("账单明细", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            FilledTonalButton(onClick = onAdd) { Icon(Icons.Filled.AddCircle, null); Spacer(Modifier.width(6.dp)); Text("记一笔") }
        }
        if (state.loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else if (state.transactions.isEmpty()) {
            EmptyState("还没有账单", "添加账户后即可记录收入、支出和转账。", onAdd, Modifier.weight(1f))
        } else {
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 12.dp)) {
                items(state.transactions, key = { it.id }) { row ->
                    TransactionListItem(row, onEdit = { onEdit(row) }, onDelete = { onDelete(row) })
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun TransactionListItem(row: TransactionRow, onEdit: () -> Unit, onDelete: () -> Unit) {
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
        leadingContent = { Icon(if (row.kind == TransactionKind.TRANSFER) Icons.Filled.ArrowForward else Icons.Filled.ReceiptLong, null) },
        headlineContent = { Text(title) },
        supportingContent = {
            Text(buildString {
                append(date); append(" · "); append(row.accountName)
                row.toAccountName?.let { append(" → "); append(it) }
                if (row.note.isNotBlank()) { append(" · "); append(row.note) }
            })
        },
        trailingContent = {
            Column(horizontalAlignment = Alignment.End) {
                Text(amountText, fontWeight = FontWeight.SemiBold)
                Row {
                    IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, "编辑账单") }
                    IconButton(onClick = onDelete) { Icon(Icons.Filled.DeleteOutline, "删除账单") }
                }
            }
        }
    )
}

@Composable
private fun TransactionForm(
    state: DashboardState,
    editing: TransactionRow?,
    modifier: Modifier,
    onCancel: () -> Unit,
    onSave: (TransactionDraft) -> Unit
) {
    val activeAccounts = state.accounts.filter { !it.isArchived || it.id == editing?.accountId || it.id == editing?.toAccountId }
    val accountIds = activeAccounts.map { it.id }
    val editableCategories = state.categories.filter { it.isActive || it.id == editing?.categoryId }
    var kind by remember(editing?.id) { mutableStateOf(editing?.kind ?: TransactionKind.EXPENSE) }
    var amount by remember(editing?.id) {
        mutableStateOf(editing?.let { MoneyAmount.format(it.amountMinor, it.currencyCode) } ?: "")
    }
    var accountId by remember(editing?.id, accountIds) {
        mutableStateOf(editing?.accountId?.takeIf { it in accountIds } ?: accountIds.firstOrNull())
    }
    var toAccountId by remember(editing?.id, accountIds) {
        mutableStateOf(editing?.toAccountId?.takeIf { it in accountIds } ?: accountIds.firstOrNull { it != accountId })
    }
    var categoryId by remember(editing?.id, state.categories.map { it.id }) {
        mutableStateOf(editing?.categoryId ?: editableCategories.firstOrNull { it.kind == kind }?.id)
    }
    var dateText by remember(editing?.id) {
        mutableStateOf(editing?.let { LocalDate.ofEpochDay(it.occurredAtEpochDay).toString() } ?: LocalDate.now().toString())
    }
    var note by remember(editing?.id) { mutableStateOf(editing?.note.orEmpty()) }
    var inputError by remember(editing?.id) { mutableStateOf<String?>(null) }
    val currency = activeAccounts.firstOrNull { it.id == accountId }?.currencyCode ?: "CNY"
    val categories = editableCategories.filter { it.kind == kind }
    LaunchedEffect(kind, categories) {
        if (categoryId !in categories.map { it.id }) categoryId = categories.firstOrNull()?.id
    }

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(if (editing == null) "记一笔" else "编辑账单", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(TransactionKind.EXPENSE to "支出", TransactionKind.INCOME to "收入", TransactionKind.TRANSFER to "转账").forEach { (value, title) ->
                FilterChip(selected = kind == value, onClick = { kind = value; categoryId = editableCategories.firstOrNull { it.kind == value }?.id }, label = { Text(title) })
            }
        }
        OutlinedTextField(amount, { amount = it }, Modifier.fillMaxWidth(), label = { Text("金额（$currency）") }, singleLine = true)
        Spacer(Modifier.height(8.dp))
        DropdownChoice("${if (kind == TransactionKind.TRANSFER) "转出账户" else "账户"}", activeAccounts.map { it.id to "${it.name}（${it.currencyCode}）" }, accountId, { accountId = it; toAccountId = activeAccounts.firstOrNull { item -> item.id != it }?.id })
        if (kind == TransactionKind.TRANSFER) {
            DropdownChoice("转入账户", activeAccounts.filter { it.id != accountId }.map { it.id to "${it.name}（${it.currencyCode}）" }, toAccountId, { toAccountId = it })
        } else {
            DropdownChoice("分类", categories.map { it.id to it.name }, categoryId, { categoryId = it })
        }
        OutlinedTextField(dateText, { dateText = it }, Modifier.fillMaxWidth(), label = { Text("日期（yyyy-MM-dd）") }, singleLine = true)
        OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth(), label = { Text("备注（可选）") }, minLines = 2)
        inputError?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp)) }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) { Text("取消") }
            Button(
                onClick = {
                    try {
                        inputError = null
                        val selectedAccount = activeAccounts.firstOrNull { it.id == accountId } ?: error("请先在账户页面添加账户")
                        val epochDate = LocalDate.parse(dateText.trim())
                        onSave(TransactionDraft(
                            id = editing?.id,
                            kind = kind,
                            amountMinor = MoneyAmount.parseMinor(amount, selectedAccount.currencyCode),
                            accountId = selectedAccount.id,
                            toAccountId = if (kind == TransactionKind.TRANSFER) toAccountId else null,
                            categoryId = if (kind == TransactionKind.TRANSFER) null else categoryId,
                            date = epochDate,
                            note = note
                        ))
                    } catch (_: java.time.format.DateTimeParseException) {
                        inputError = "请输入有效日期，例如 2026-05-01"
                    } catch (_: ArithmeticException) {
                        inputError = "金额超出范围或小数位过多"
                    } catch (error: Exception) { inputError = error.message ?: "输入内容无效" }
                },
                modifier = Modifier.weight(1f),
                enabled = state.ledgerId != null
            ) { Text("保存") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DropdownChoice(label: String, options: List<Pair<Long, String>>, selectedId: Long?, onSelect: (Long) -> Unit) {
    var expanded by remember(label, options) { mutableStateOf(false) }
    val selected = options.firstOrNull { it.first == selectedId }?.second.orEmpty()
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
    ) {
        OutlinedTextField(
            value = selected,
            onValueChange = {},
            modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { Icon(Icons.Filled.ExpandMore, null) }
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            if (options.isEmpty()) DropdownMenuItem(text = { Text("暂无可选项") }, onClick = { expanded = false }, enabled = false)
            options.forEach { option -> DropdownMenuItem(text = { Text(option.second) }, onClick = { onSelect(option.first); expanded = false }) }
        }
    }
}

@Composable
private fun AccountsPage(state: DashboardState, modifier: Modifier, viewModel: MoneyBookViewModel, showMessage: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf<AccountBalance?>(null) }
    var showAdd by remember { mutableStateOf(false) }
    Column(modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("账户", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
            Button(onClick = { editing = null; showAdd = true }) { Text("添加账户") }
        }
        if (state.accounts.isEmpty()) EmptyState("还没有账户", "账户余额由期初余额和账单自动计算。", { showAdd = true }, Modifier.weight(1f))
        else LazyColumn(Modifier.weight(1f)) {
            items(state.accounts, key = { it.id }) { account ->
                ListItem(
                    headlineContent = { Text(account.name) },
                    supportingContent = { Text("${account.currencyCode} ${MoneyAmount.format(account.balanceMinor, account.currencyCode)} · ${if (account.isArchived) "已停用" else "可用"}") },
                    trailingContent = {
                        Row {
                            IconButton(onClick = { editing = account; showAdd = true }) { Icon(Icons.Filled.Edit, "编辑账户") }
                            if (!account.isArchived) TextButton(onClick = {
                                scope.launch { try { viewModel.archiveAccount(account.id); showMessage("账户已停用，历史账单保留") } catch (e: Exception) { showMessage(e.message ?: "操作失败") } }
                            }) { Text("停用") }
                        }
                    }
                )
                HorizontalDivider()
            }
        }
    }
    if (showAdd) AccountDialog(editing, onDismiss = { showAdd = false }, onSave = { name, currency, opening ->
        scope.launch { try { viewModel.saveAccount(editing?.id, name, currency, opening); showMessage("账户已保存"); showAdd = false } catch (e: Exception) { showMessage(e.message ?: "保存失败") } }
    })
}

@Composable
private fun AccountDialog(account: AccountBalance?, onDismiss: () -> Unit, onSave: (String, String, Long) -> Unit) {
    var name by remember(account?.id) { mutableStateOf(account?.name.orEmpty()) }
    var currency by remember(account?.id) { mutableStateOf(account?.currencyCode ?: "CNY") }
    var opening by remember(account?.id) { mutableStateOf(account?.let { MoneyAmount.format(it.openingBalanceMinor, it.currencyCode) } ?: "0") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (account == null) "添加账户" else "编辑账户") },
        text = {
            Column {
                OutlinedTextField(name, { name = it }, label = { Text("账户名称") }, singleLine = true)
                OutlinedTextField(currency, { currency = it.uppercase() }, label = { Text("币种代码（如 CNY）") }, singleLine = true)
                OutlinedTextField(opening, { opening = it }, label = { Text("期初余额") }, singleLine = true)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                try {
                    require(name.isNotBlank()) { "请输入账户名称" }
                    onSave(name, currency.trim(), MoneyAmount.parseBalanceMinor(opening.ifBlank { "0" }, currency.trim()))
                } catch (_: ArithmeticException) {
                    error = "期初余额超出范围或小数位过多"
                } catch (e: Exception) {
                    error = e.message ?: "输入无效"
                }
            }) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun CategoriesPage(state: DashboardState, modifier: Modifier, viewModel: MoneyBookViewModel, showMessage: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf<CategoryEntity?>(null) }
    var showDialog by remember { mutableStateOf(false) }
    Column(modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("分类管理", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
            Button(onClick = { editing = null; showDialog = true }) { Text("添加分类") }
        }
        if (state.categories.isEmpty()) EmptyState("暂无分类", "新增收入或支出分类后即可记账。", { showDialog = true }, Modifier.weight(1f))
        else LazyColumn(Modifier.weight(1f)) {
            items(state.categories, key = { it.id }) { category ->
                ListItem(
                    leadingContent = { Icon(Icons.Filled.Category, null) },
                    headlineContent = { Text(category.name) },
                    supportingContent = { Text("${if (category.kind == CategoryKind.INCOME) "收入" else "支出"} · ${if (category.isActive) "启用" else "已停用"}") },
                    trailingContent = {
                        Row {
                            IconButton(onClick = { editing = category; showDialog = true }) { Icon(Icons.Filled.Edit, "编辑分类") }
                            if (category.isActive) TextButton(onClick = {
                                scope.launch { try { viewModel.deactivateCategory(category.id); showMessage("分类已停用，历史账单引用保留") } catch (e: Exception) { showMessage(e.message ?: "操作失败") } }
                            }) { Text("停用") }
                        }
                    }
                )
                HorizontalDivider()
            }
        }
        Text("账单只保存本机；分类改名或停用不会删除历史账单。", Modifier.padding(16.dp), style = MaterialTheme.typography.bodySmall)
    }
    if (showDialog) CategoryDialog(editing, onDismiss = { showDialog = false }, onSave = { name, kind ->
        scope.launch { try { viewModel.saveCategory(editing?.id, name, kind); showMessage("分类已保存"); showDialog = false } catch (e: Exception) { showMessage(e.message ?: "保存失败") } }
    })
}

@Composable
private fun CategoryDialog(category: CategoryEntity?, onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var name by remember(category?.id) { mutableStateOf(category?.name.orEmpty()) }
    var kind by remember(category?.id) { mutableStateOf(category?.kind ?: CategoryKind.EXPENSE) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (category == null) "添加分类" else "编辑分类") },
        text = {
            Column {
                OutlinedTextField(name, { name = it }, label = { Text("分类名称") }, singleLine = true)
                if (category == null) Row {
                    FilterChip(kind == CategoryKind.EXPENSE, { kind = CategoryKind.EXPENSE }, label = { Text("支出") })
                    Spacer(Modifier.width(8.dp))
                    FilterChip(kind == CategoryKind.INCOME, { kind = CategoryKind.INCOME }, label = { Text("收入") })
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { TextButton(onClick = { if (name.isBlank()) error = "请输入分类名称" else onSave(name, kind) }) { Text("保存") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun EmptyState(title: String, message: String, button: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Text(message, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(16.dp))
        FilledTonalButton(onClick = button) { Text("开始设置") }
    }
}

@Composable
private fun PlaceholderPage(title: String, message: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(title, style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(12.dp))
        Text(message, style = MaterialTheme.typography.bodyLarge)
    }
}
