package com.personal.moneybook

import android.content.Context
import android.content.res.Configuration
import java.util.Locale
import android.os.Bundle
import android.view.View
import androidx.compose.runtime.saveable.rememberSaveable
import java.time.YearMonth
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.personal.moneybook.data.AccountBalance
import com.personal.moneybook.data.CategoryEntity
import com.personal.moneybook.data.CategoryKind
import com.personal.moneybook.data.MoneyAmount
import com.personal.moneybook.data.MoneyCalculator
import com.personal.moneybook.data.TransactionRow
import java.time.LocalDate
import kotlinx.coroutines.launch

private enum class AppTab(val title: String, val icon: ImageVector) {
    Entries("明细", Icons.Filled.ReceiptLong), Statistics("统计", Icons.Filled.PieChart), Mine("我的", Icons.Filled.Person)
}

private enum class AppScreen { Entries, Statistics, Mine, Transaction, Accounts, Categories, Data, Recurring }

class MainActivity : DirectoryHost() {
    // 仅设置本应用的资源语言，保持设备时区及系统语言设置不变。
    override fun attachBaseContext(newBase: Context) {
        val config = Configuration(newBase.resources.configuration)
        config.setLocale(Locale.SIMPLIFIED_CHINESE)
        super.attachBaseContext(newBase.createConfigurationContext(config))
    }

    // 新建时读取设备日历日。编辑时始终使用账单原有日期。
    internal var currentDate: () -> LocalDate = { LocalDate.now() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.WHITE
        window.decorView.systemUiVisibility = window.decorView.systemUiVisibility or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        setContent {
            val vm: MoneyBookViewModel = viewModel(factory = MoneyBookViewModelFactory(application))
            MoneyBookApp(vm) { currentDate() }
        }
    }
}

private class MoneyBookViewModelFactory(private val application: android.app.Application) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = MoneyBookViewModel(application) as T
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MoneyBookApp(viewModel: MoneyBookViewModel, currentDate: () -> LocalDate) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var selectedTab by rememberSaveable { mutableStateOf(AppTab.Entries) }
    val pages = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    var screen by rememberSaveable { mutableStateOf(AppScreen.Entries) }
    var editId by rememberSaveable { mutableStateOf<Long?>(null) }
    val editTransaction = state.transactions.firstOrNull { it.id == editId }
    var month by rememberSaveable { mutableStateOf<YearMonth?>(YearMonth.now()) }
    var balancesOpen by rememberSaveable { mutableStateOf(false) }
    var backupFromMine by rememberSaveable { mutableStateOf(false) }
    var savingTransaction by remember { mutableStateOf(false) }
    var deleteCandidate by remember { mutableStateOf<TransactionRow?>(null) }
    val showMessage: (String) -> Unit = { message -> scope.launch { snackbar.showSnackbar(message) } }

    // 共用的 SnackbarHost 会跨页面保留上一条提示，进入表单时让出底部保存区域。
    LaunchedEffect(screen) {
        if (screen == AppScreen.Transaction || screen == AppScreen.Categories) snackbar.currentSnackbarData?.dismiss()
    }
    LaunchedEffect(state.error) { state.error?.let { snackbar.showSnackbar(it) } }
    BackHandler(screen in setOf(AppScreen.Transaction, AppScreen.Accounts, AppScreen.Categories)) {
        screen = if (screen == AppScreen.Transaction) AppScreen.Entries else AppScreen.Mine
        if (screen == AppScreen.Entries) { editId = null; selectedTab = AppTab.Entries }
    }
    val preferences = androidx.compose.ui.platform.LocalContext.current.billSettings()
    var appearance by remember { mutableStateOf(preferences.getString("appearance","白银龙娘") ?: "白银龙娘") }
    val dark = appearance == "深色" || (appearance == "跟随系统" && androidx.compose.foundation.isSystemInDarkTheme())
    val view = androidx.compose.ui.platform.LocalView.current
    SideEffect {
        val window = (view.context as? android.app.Activity)?.window
        window?.let {
            it.statusBarColor = if (dark && appearance != "白银龙娘") android.graphics.Color.BLACK else android.graphics.Color.rgb(247, 245, 253)
            androidx.core.view.WindowCompat.getInsetsController(it, view).isAppearanceLightStatusBars = !(dark && appearance != "白银龙娘")
        }
    }
    androidx.lifecycle.compose.LifecycleResumeEffect(viewModel) {
        val task = scope.launch {
            try { viewModel.catchUp() } catch (_: Exception) { showMessage("周期账单检查失败，将在下次运行时重试") }
        }
        onPauseOrDispose { task.cancel() }
    }
    CompositionLocalProvider(LocalDragonTheme provides (appearance == "白银龙娘")) {
    MaterialTheme(colorScheme = bookColors(dark && appearance != "白银龙娘")) {
        if (screen == AppScreen.Recurring) {
            RecurringPage(state,viewModel) { screen = AppScreen.Mine }
            return@MaterialTheme
        }
        if (screen == AppScreen.Data) {
            Surface(Modifier.fillMaxSize()) {
                DataPage(state,viewModel.exchange,viewModel::reload, initialPage = if (backupFromMine) "自动备份设置" else "数据管理") { backupFromMine = false; screen = AppScreen.Mine }
            }
            return@MaterialTheme
        }
        val navigation: @Composable () -> Unit = {
            if (screen != AppScreen.Transaction) NavigationBar(Modifier.testTag("navigation")) {
                AppTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = (if (screen == AppScreen.Statistics) AppTab.Statistics else selectedTab) == tab,
                        onClick = {
                            editId = null
                            if (tab != AppTab.Statistics) selectedTab = tab
                            screen = when (tab) {
                                AppTab.Entries -> AppScreen.Entries
                                AppTab.Statistics -> AppScreen.Statistics
                                AppTab.Mine -> AppScreen.Mine
                            }
                        },
                        icon = {
                            Icon(tab.icon, contentDescription = tab.title,
                                modifier = Modifier.size(24.dp))
                        },
                        label = { Text(tab.title) },
                        alwaysShowLabel = true
                    )
                }
            }
        }
        if (screen == AppScreen.Statistics) {
            if (!state.loading) StatisticsPage(state,currentDate(),navigation) { screen = if (selectedTab == AppTab.Mine) AppScreen.Mine else AppScreen.Entries }
            return@MaterialTheme
        }
        Scaffold(
            topBar = { if (screen == AppScreen.Entries || screen == AppScreen.Mine) {
                DragonHeader(if (screen == AppScreen.Entries) "明细" else "我的", if (screen == AppScreen.Entries) "银白账簿" else "账簿与设置")
            } else CenterAlignedTopAppBar(
                title = {
                    if (screen == AppScreen.Entries && snackbar.currentSnackbarData != null) {
                        // 明细页用标题栏反馈操作结果，避免遮挡列表中的编辑和删除按钮。
                        SnackbarHost(snackbar, Modifier.testTag("message_host")) { message ->
                            Text(message.visuals.message, style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary)
                        }
                    } else Text(when (screen) { AppScreen.Accounts -> "账户管理"; AppScreen.Categories -> "分类管理"; AppScreen.Transaction -> if (editTransaction == null) "记一笔" else "编辑账单"; else -> "随心记账" }, fontWeight = FontWeight.SemiBold) },
                actions = {
                    if (screen == AppScreen.Transaction && LocalDragonTheme.current) {
                        Image(painterResource(R.drawable.dragon_chibi), null, Modifier.size(48.dp), contentScale = ContentScale.Fit)
                    }
                },
                navigationIcon = { if (screen in setOf(AppScreen.Accounts, AppScreen.Categories, AppScreen.Transaction)) IconButton(onClick = { screen = if (screen == AppScreen.Transaction) AppScreen.Entries else AppScreen.Mine }) { Icon(Icons.Filled.ArrowBack, "返回") } }
            ) },
            snackbarHost = {
                SnackbarHost(snackbar, Modifier.testTag("message_host"))
            },
            floatingActionButton = {
                if (screen == AppScreen.Entries && !state.loading) FloatingActionButton(modifier = Modifier.testTag("add_entry"), containerColor = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.primary, onClick = { editId = null; screen = AppScreen.Transaction }) {
                    Icon(Icons.Filled.Add, contentDescription = "记一笔", modifier = Modifier.size(30.dp))
                }
            },
            bottomBar = navigation
        ) { padding ->
            when (screen) {
                AppScreen.Entries -> pages.SaveableStateProvider("entries") { EntriesPage(
                    state = state,
                    month = month, selectMonth = { snackbar.currentSnackbarData?.dismiss(); month = it },
                    expanded = balancesOpen, toggle = { balancesOpen = !balancesOpen },
                    modifier = Modifier.padding(padding),
                    onEdit = { editId = it.id; screen = AppScreen.Transaction },
                    onDelete = { deleteCandidate = it }
                ) }
                AppScreen.Statistics -> Unit
                AppScreen.Transaction -> if (!state.loading && (editId == null || editTransaction != null)) {
                    // 同一张表单成功后永不再提交，连点回调即使晚于事务完成也不能重入。
                    val submitted = remember { java.util.concurrent.atomic.AtomicBoolean(false) }
                    TransactionForm(
                        saving = savingTransaction,
                        state = state,
                        currentDate = currentDate,
                        editing = editTransaction,
                        modifier = Modifier.padding(padding),
                        onCancel = { editId = null; screen = AppScreen.Entries; selectedTab = AppTab.Entries },
                        onSave = save@{ draft ->
                            if (savingTransaction || !submitted.compareAndSet(false, true)) return@save
                            savingTransaction = true
                            scope.launch {
                                try {
                                    viewModel.saveTransaction(draft)
                                    editId = null
                                    selectedTab = AppTab.Entries
                                    screen = AppScreen.Entries
                                    showMessage("账单已保存")
                                } catch (error: Exception) {
                                    submitted.set(false)
                                    showMessage(error.message ?: "账单保存失败")
                                } finally {
                                    savingTransaction = false
                                }
                            }
                        }
                    )
                }
                AppScreen.Accounts -> AccountsPage(state, Modifier.padding(padding), viewModel, showMessage)
                AppScreen.Categories -> CategoriesPage(state, Modifier.padding(padding), viewModel, showMessage)
                AppScreen.Data, AppScreen.Recurring -> Unit
                AppScreen.Mine -> MinePage(Modifier.padding(padding), state.ledgerName, onAccounts = { screen = AppScreen.Accounts }, onCategories = { screen = AppScreen.Categories }, onData = { backupFromMine = false; screen = AppScreen.Data },
                    recurring = { screen = AppScreen.Recurring }, onBackup = { backupFromMine = true; screen = AppScreen.Data }, appearance = appearance) {
                    appearance = it
                    preferences.edit().putString("appearance",it).apply()
                }
            }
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
internal fun CalculatorDialog(initial: String, currency: String, onCancel: () -> Unit, onComplete: (String) -> Unit) {
    var expression by rememberSaveable { mutableStateOf(initial) }
    val calculation = remember(expression, currency) {
        runCatching { MoneyCalculator.amountText(expression, currency) }
    }
    val result: String? = calculation.getOrNull()
    val keys = listOf("7", "8", "9", "÷", "4", "5", "6", "×", "1", "2", "3", "−", ".", "0", "00", "+")
    AlertDialog(
        modifier = Modifier.testTag("calculator_dialog"),
        onDismissRequest = onCancel,
        title = {
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.fillMaxWidth()) {
                val scroll = rememberScrollState()
                LaunchedEffect(expression) { scroll.scrollTo(Int.MAX_VALUE) }
                val lineHeight = with(LocalDensity.current) { 36.sp.toDp() }
                Text(expression.ifBlank { "0" }.replace('*', '×').replace('/', '÷'),
                    Modifier.fillMaxWidth().height(lineHeight).testTag("calculator_expression").horizontalScroll(scroll),
                    style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.End, maxLines = 1, softWrap = false)
                val preview = when {
                    result != null -> "= $result"
                    expression.isEmpty() || expression.last() in "+-*/" -> ""
                    else -> calculation.exceptionOrNull()?.message ?: "金额无效"
                }
                Text(preview, Modifier.fillMaxWidth().height(lineHeight).testTag("calculator_preview")
                    .horizontalScroll(rememberScrollState()), textAlign = TextAlign.End, maxLines = 1, softWrap = false,
                    color = if (result == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                keys.chunked(4).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { key ->
                            val op = when (key) { "÷" -> "/"; "×" -> "*"; "−" -> "-"; else -> key }
                            FilledTonalButton(onClick = {
                                expression = if (op in listOf("+", "-", "*", "/")) {
                                    val trimmed = expression.dropLastWhile { it in "+-*/" }
                                    trimmed + op
                                } else expression + op
                            }, contentPadding = PaddingValues(0.dp), modifier = Modifier.weight(1f).testTag("calculator_key_${key}")) { Text(key) }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { expression = "" }, modifier = Modifier.weight(1f).testTag("calculator_clear")) { Text("清除") }
                    IconButton(onClick = { expression = expression.dropLast(1) }, modifier = Modifier.testTag("calculator_backspace")) { Icon(Icons.Filled.Backspace, "退格") }
                    TextButton(onClick = { result?.let { expression = it } }, enabled = result != null, modifier = Modifier.weight(1f).testTag("calculator_equals")) { Text("=") }
                }
            }
        },
        confirmButton = {
            Button(modifier = Modifier.testTag("calculator_done"), onClick = { result?.let(onComplete) }, enabled = result != null) { Text("完成") }
        },
        dismissButton = { TextButton(onClick = onCancel, modifier = Modifier.testTag("calculator_cancel")) { Text("取消") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DropdownChoice(label: String, options: List<Pair<Long, String>>, selectedId: Long?, onSelect: (Long) -> Unit) {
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
            modifier = Modifier.fillMaxWidth().testTag(label).menuAnchor(MenuAnchorType.PrimaryNotEditable),
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { Icon(Icons.Filled.ExpandMore, null) }
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            if (options.isEmpty()) DropdownMenuItem(text = { Text("暂无可选项") }, onClick = { expanded = false }, enabled = false)
            options.forEach { option -> DropdownMenuItem(modifier = Modifier.testTag("option_${option.first}"), text = { Text(option.second) }, onClick = { onSelect(option.first); expanded = false }) }
        }
    }
}

@Composable
private fun AccountsPage(state: DashboardState, modifier: Modifier, viewModel: MoneyBookViewModel, showMessage: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf<AccountBalance?>(null) }
    var deleting by remember { mutableStateOf<AccountBalance?>(null) }
    var showAdd by remember { mutableStateOf(false) }
    Column(modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.weight(1f))
            Button(onClick = { editing = null; showAdd = true }) { Text("添加账户") }
        }
        if (state.accounts.isEmpty()) EmptyState("还没有账户", "账户余额由期初余额和账单自动计算。", { showAdd = true }, Modifier.weight(1f))
        else LazyColumn(Modifier.weight(1f)) {
            items(state.accounts, key = { it.id }) { account ->
                ListItem(
                    headlineContent = { Text(account.name) },
                    leadingContent = { Icon(Icons.Filled.AccountBalanceWallet, null) },
                    supportingContent = { Text("余额  ${account.currencyCode} ${MoneyAmount.format(account.balanceMinor, account.currencyCode)}") },
                    trailingContent = {
                        Row {
                            IconButton({ editing = account; showAdd = true }, Modifier.testTag("edit_account_${account.id}")) {
                                Icon(Icons.Filled.Edit, "编辑账户")
                            }
                            IconButton({ deleting = account }, Modifier.testTag("delete_account_${account.id}")) {
                                Icon(Icons.Filled.DeleteOutline, "删除账户")
                            }
                        }
                    }
                )
                HorizontalDivider()
            }
        }
    }
    deleting?.let { account ->
        AccountDeletion(account, state.transactions, { deleting = null }) {
            viewModel.deleteAccount(account.id)
            showMessage("账户已删除")
        }
    }
    if (showAdd) AccountDialog(editing, onDismiss = { showAdd = false }, onSave = { name, currency, opening ->
        scope.launch { try { viewModel.saveAccount(editing?.id, name, currency, opening); showMessage("账户已保存"); showAdd = false } catch (e: Exception) { showMessage(e.message ?: "保存失败") } }
    })
}

@Composable
private fun MinePage(modifier: Modifier, ledgerName: String, onAccounts: () -> Unit, onCategories: () -> Unit, onData: () -> Unit,
                     recurring: () -> Unit, onBackup: () -> Unit, appearance: String, change: (String) -> Unit) {
    var choosing by remember { mutableStateOf(false) }
    var about by remember { mutableStateOf(false) }
    if (about) AlertDialog(onDismissRequest = { about = false }, title = { Text("关于应用") },
        text = { Text("随心记账 · 本地账本") }, confirmButton = { TextButton({ about = false }) { Text("关闭") } })
    if (choosing) AlertDialog(onDismissRequest = { choosing = false }, title = { Text("外观模式") },
        text = { Column {
            listOf("白银龙娘","跟随系统","浅色","深色").forEach { label ->
                Row(Modifier.fillMaxWidth().clickable { change(label); choosing = false },
                    verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(appearance == label, null, Modifier.padding(12.dp))
                    Text(label)
                }
            }
        } }, confirmButton = { TextButton({ choosing = false }) { Text("关闭") } })
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            if (LocalDragonTheme.current) DragonAvatar()
            Column(Modifier.padding(start = 14.dp)) {
                Text(ledgerName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text("记录生活里的每一笔", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            val rows = listOf(
                Triple("账户管理", Icons.Filled.AccountBalanceWallet, onAccounts),
                Triple("分类管理", Icons.Filled.Category, onCategories),
                Triple("数据管理", Icons.Filled.ReceiptLong, onData),
                Triple("自动备份设置", Icons.Filled.AccountBalanceWallet, onBackup),
                Triple("周期账单", Icons.Filled.ReceiptLong, recurring),
                Triple("外观模式", Icons.Filled.Edit, { choosing = true }),
                Triple("关于应用", Icons.Filled.Person, { about = true })
            )
            rows.forEach { (label, icon, action) ->
                Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).clickable(onClick = action),
                    verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer) {
                        Icon(icon, null, Modifier.padding(10.dp), tint = MaterialTheme.colorScheme.primary)
                    }
                    Text(label, Modifier.weight(1f).padding(start = 12.dp), style = MaterialTheme.typography.titleMedium)
                    Icon(Icons.Filled.ArrowForward, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                HorizontalDivider()
            }
        }
        if (LocalDragonTheme.current) Image(painterResource(R.drawable.dragon_full), null, Modifier.align(Alignment.CenterHorizontally).height(180.dp).width(120.dp), contentScale = ContentScale.Fit)
    }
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
    var deleting by remember { mutableStateOf<CategoryEntity?>(null) }
    var showDialog by remember { mutableStateOf(false) }
    var kindFilter by remember { mutableStateOf(CategoryKind.EXPENSE) }
    Column(modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            FilterChip(kindFilter == CategoryKind.EXPENSE, { kindFilter = CategoryKind.EXPENSE }, label = { Text("支出") })
            Spacer(Modifier.width(8.dp))
            FilterChip(kindFilter == CategoryKind.INCOME, { kindFilter = CategoryKind.INCOME }, label = { Text("收入") })
            Spacer(Modifier.weight(1f))
            Button(onClick = { editing = null; showDialog = true }) { Text("添加分类") }
        }
        if (state.categories.none { it.kind == kindFilter }) EmptyState("暂无分类", "新增一级分类后即可记账。", { showDialog = true }, Modifier.weight(1f))
        else {
            val ordered = remember(state.categories, kindFilter) {
                val groups = state.categories.filter { it.kind == kindFilter }.groupBy { it.parentId }
                groups[null].orEmpty().flatMap { listOf(it) + groups[it.id].orEmpty() }
            }
            LazyColumn(Modifier.weight(1f)) {
                items(ordered, key = { it.id }) { category ->
                    CategoryManageRow(category, Modifier.padding(start = if (category.parentId == null) 0.dp else 28.dp),
                        onEdit = { editing = category; showDialog = true }, onDelete = { deleting = category })
                    HorizontalDivider()
                }
            }
        }
    }
    deleting?.let { category ->
        CategoryDeletion(category, state, { deleting = null }) { target, count ->
            viewModel.deleteCategory(category.id, target, count)
            showMessage(if (count > 0) "账单已迁移，分类已删除" else "分类已删除")
        }
    }
    if (showDialog) {
        val count = remember(state.transactions, editing) {
            editing?.let { category -> state.transactions.count { it.categoryId == category.id } } ?: 0
        }
        CategoryDialog(editing, state.categories, kindFilter, { showDialog = false }, count) { name, kind, parentId, icon, argb ->
            viewModel.saveCategory(editing?.id, name, kind, parentId, icon, argb, count)
            showDialog = false
            showMessage("分类已保存")
        }
    }
}

@Composable
private fun CategoryManageRow(category: CategoryEntity, modifier: Modifier, onEdit: () -> Unit, onDelete: () -> Unit) {
    ListItem(
        modifier = modifier.testTag("manage_${category.id}"),
        leadingContent = { CategoryIcon(category) },
        headlineContent = { Text(category.name) },
        supportingContent = { Text(if (category.parentId == null) "一级分类" else "二级分类") },
        trailingContent = {
            Row {
                IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_category_${category.id}")) { Icon(Icons.Filled.Edit, "编辑分类") }
                IconButton(onDelete, Modifier.testTag("delete_category_${category.id}")) { Icon(Icons.Filled.DeleteOutline, "删除分类") }
            }
        }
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
