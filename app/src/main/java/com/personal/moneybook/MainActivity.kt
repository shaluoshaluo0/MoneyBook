package com.personal.moneybook

import android.content.Context
import android.content.res.Configuration
import java.util.Locale
import android.os.Bundle
import android.view.View
import androidx.compose.runtime.saveable.rememberSaveable
import java.time.YearMonth
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import kotlinx.coroutines.flow.first
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandMore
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
import com.personal.moneybook.data.TransactionRow
import java.time.LocalDate
import kotlinx.coroutines.launch

private enum class AppTab(val title: String, val icon: ImageVector) {
    Entries("明细", Icons.Outlined.MenuBook), Statistics("统计", Icons.Outlined.PieChart), Mine("我的", Icons.Outlined.Person)
}

internal fun initialAppearance(installed: Long, updated: Long) =
    if (installed == updated) "跟随系统" else "白银龙娘"

private enum class AppScreen { Entries, Statistics, Mine, Transaction, Accounts, Categories, Data, Recurring }

class MainActivity : ComponentActivity() {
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

    var savingTransaction by remember { mutableStateOf(false) }
    var selecting by remember(screen) { mutableStateOf(false) }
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
    val context = androidx.compose.ui.platform.LocalContext.current
    var appearance by remember {
        mutableStateOf(preferences.getString("appearance", null) ?: run {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            val initial = initialAppearance(info.firstInstallTime, info.lastUpdateTime)
            preferences.edit().putString("appearance", initial).apply()
            initial
        })
    }
    var prompt by rememberSaveable { mutableStateOf(false) }
    var creating by rememberSaveable { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    val dark = appearance == "深色" || (appearance == "跟随系统" && androidx.compose.foundation.isSystemInDarkTheme())
    val plainMine = screen == AppScreen.Mine && appearance != "白银龙娘"
    val palette = bookColors(dark && appearance != "白银龙娘")
    val mineBackground = if (dark) Color(0xFF13171B) else Color(0xFFF1EFFB)
    val view = androidx.compose.ui.platform.LocalView.current
    SideEffect {
        val window = (view.context as? android.app.Activity)?.window
        window?.let {
            it.statusBarColor = if (plainMine) mineBackground.toArgb() else if (dark && appearance != "白银龙娘") android.graphics.Color.BLACK else android.graphics.Color.rgb(247, 245, 253)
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
    MaterialTheme(colorScheme = if (plainMine) palette.copy(
        background = mineBackground,
        surface = if (dark) Color(0xFF292E34) else Color.White,
        primary = if (dark) Color(0xFF94E7BF) else palette.primary,
        primaryContainer = if (dark) Color(0xFF94E7BF) else Color(0xFFE5DAFF),
        onPrimaryContainer = if (dark) Color(0xFF092C22) else palette.onPrimaryContainer
    ) else palette) {
        if (prompt) AlertDialog(
            onDismissRequest = { prompt = false },
            title = { Text("尚未创建账户") },
            text = { Text("请先在「我的 → 账户管理」中添加账户。\n是否现在创建账户？") },
            dismissButton = { TextButton({ prompt = false }) { Text("取消") } },
            confirmButton = { TextButton({ prompt = false; creating = true }) { Text("创建") } }
        )
        if (creating) AccountDialog(null, onDismiss = { if (!submitting) creating = false }) { name, currency, opening ->
            if (!submitting) {
                submitting = true
                scope.launch {
                    try {
                        viewModel.saveAccount(null, name, currency, opening)
                        // 等待 Room 推送首个账户，避免表单记住空的默认选择。
                        viewModel.state.first { !it.loading && it.accounts.isNotEmpty() }
                        creating = false
                        screen = AppScreen.Transaction
                    } catch (e: Exception) {
                        showMessage(e.message ?: "保存失败")
                    } finally {
                        submitting = false
                    }
                }
            }
        }
        if (screen == AppScreen.Recurring) {
            RecurringPage(state,viewModel) { screen = AppScreen.Mine }
            return@MaterialTheme
        }
        if (screen == AppScreen.Data) {
            Surface(Modifier.fillMaxSize()) {
                DataPage(state,viewModel.exchange,viewModel::reload, initialPage = "数据管理") { screen = AppScreen.Mine }
            }
            return@MaterialTheme
        }
        val navigation: @Composable () -> Unit = {
            if (screen != AppScreen.Transaction && !selecting) {
                Surface(Modifier.navigationBarsPadding().padding(horizontal = 15.dp, vertical = 5.dp)
                    .testTag("navigation"), shape = RoundedCornerShape(24.dp), shadowElevation = if (plainMine) 4.dp else 0.dp) {
                    Row(Modifier.fillMaxWidth()) {
                        AppTab.entries.forEach { tab ->
                            val active = (if (screen == AppScreen.Statistics) AppTab.Statistics else selectedTab) == tab
                            val colors = MaterialTheme.colorScheme
                            val ink = if (plainMine && active) colors.onPrimaryContainer else if (active) colors.primary else colors.onSurfaceVariant
                            Column(Modifier.weight(1f).selectable(active, role = Role.Tab) {
                                editId = null
                                if (tab != AppTab.Statistics) selectedTab = tab
                                screen = when (tab) {
                                    AppTab.Entries -> AppScreen.Entries
                                    AppTab.Statistics -> AppScreen.Statistics
                                    AppTab.Mine -> AppScreen.Mine
                                }
                            }.padding(vertical = if (plainMine) 4.dp else 6.dp)
                                .then(if (plainMine && active) Modifier.background(colors.primaryContainer, RoundedCornerShape(16.dp)) else Modifier)
                                .padding(vertical = if (plainMine) 5.dp else 0.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.size(50.dp, 30.dp).background(
                                    if (active && !plainMine) colors.primaryContainer else Color.Transparent, RoundedCornerShape(16.dp)),
                                    contentAlignment = Alignment.Center) {
                                    Icon(tab.icon, tab.title, Modifier.size(22.dp), tint = ink)
                                }
                                Text(tab.title, fontSize = 12.sp, lineHeight = 20.sp, color = ink,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
                            }
                        }
                    }
                }
            }
        }
        if (screen == AppScreen.Statistics) {
            if (!state.loading) StatisticsPage(state,currentDate(),navigation) { screen = if (selectedTab == AppTab.Mine) AppScreen.Mine else AppScreen.Entries }
            return@MaterialTheme
        }
        Scaffold(
            topBar = {
                if (screen == AppScreen.Accounts || screen == AppScreen.Categories) CenterAlignedTopAppBar(
                    title = { Text(if (screen == AppScreen.Accounts) "账户管理" else "分类管理", fontWeight = FontWeight.SemiBold) },
                    navigationIcon = { IconButton({ screen = AppScreen.Mine }) { Icon(Icons.Filled.ArrowBack, "返回") } }
                )
            },
            snackbarHost = {
                if (screen != AppScreen.Entries) SnackbarHost(snackbar, Modifier.testTag("message_host"))
            },
            bottomBar = navigation
        ) { padding ->
            when (screen) {
                AppScreen.Entries -> pages.SaveableStateProvider("entries") { EntriesPage(
                    state = state,
                    month = month, selectMonth = { snackbar.currentSnackbarData?.dismiss(); month = it },
                    onAdd = {
                        editId = null
                        if (state.accounts.isEmpty()) prompt = true else screen = AppScreen.Transaction
                    },
                    modifier = Modifier.padding(padding),
                    onEdit = { editId = it.id; screen = AppScreen.Transaction },
                    onDelete = viewModel::deleteSelected, selectionChanged = { selecting = it }, messages = snackbar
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
                        modifier = Modifier.padding(padding).consumeWindowInsets(padding),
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
                AppScreen.Mine -> MinePage(Modifier.padding(padding), onAccounts = { screen = AppScreen.Accounts }, onCategories = { screen = AppScreen.Categories }, onData = { screen = AppScreen.Data },
                    recurring = { screen = AppScreen.Recurring }, appearance = appearance) {
                    appearance = it
                    preferences.edit().putString("appearance",it).apply()
                }
            }
        }
    }

    }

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
            shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant),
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
private fun MinePage(modifier: Modifier, onAccounts: () -> Unit, onCategories: () -> Unit, onData: () -> Unit,
                     recurring: () -> Unit, appearance: String, change: (String) -> Unit) {
    var choosing by remember { mutableStateOf(false) }
    var about by remember { mutableStateOf(false) }
    if (about) AlertDialog(onDismissRequest = { about = false }, title = { Text("关于应用") },
        text = { Text("随心记账 · 本地账本") }, confirmButton = { TextButton({ about = false }) { Text("关闭") } })
    if (choosing) AlertDialog(onDismissRequest = { choosing = false }, title = { Text("外观模式") },
        text = { Column {
            listOf("跟随系统","浅色","深色","白银龙娘").forEach { label ->
                Row(Modifier.fillMaxWidth().clickable { change(label); choosing = false },
                    verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(appearance == label, null, Modifier.padding(12.dp))
                    Text(label)
                }
            }
        } }, confirmButton = { TextButton({ choosing = false }) { Text("关闭") } })
    val colors = MaterialTheme.colorScheme
    val silver = LocalDragonTheme.current
    val blue = if (silver) Color(0xFF4773C9) else Color(0xFFC5E6FF)
    val rose = if (silver) Color(0xFFC24682) else Color(0xFFFFCDE2)
    Box(modifier.fillMaxSize().silverWash()) {
        if (silver) Castle(Modifier.fillMaxWidth().height(120.dp).align(Alignment.BottomCenter))
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            verticalArrangement = if (silver) Arrangement.Top else Arrangement.spacedBy(
                0.dp, androidx.compose.ui.BiasAlignment.Vertical(.32f)),
            horizontalAlignment = Alignment.CenterHorizontally) {
            if (silver) MineBanner() else Spacer(Modifier.height(16.dp))
            Column(Modifier.padding(horizontal = 15.dp).offset(y = if (silver) (-20).dp else 0.dp)) {
                Pearl(scales = silver) {
                    Row(Modifier.fillMaxWidth().padding(vertical = if (silver) 8.dp else 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        val quick = listOf(Triple("账户管理", Icons.Outlined.AccountBalanceWallet, onAccounts),
                            Triple("分类管理", Icons.Outlined.Category, onCategories),
                            Triple("数据管理", Icons.Outlined.Storage, onData))
                        quick.forEachIndexed { index, (label, icon, action) ->
                            if (index > 0) VerticalDivider(Modifier.height(48.dp), color = colors.outlineVariant.copy(alpha = .55f))
                            Column(Modifier.weight(1f).clickable(onClick = action).padding(vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally) {
                                val tiles = if (silver) listOf(colors.primary, blue, rose)
                                    else listOf(Color(0xFFC6FAD9), Color(0xFFFFE6CB), blue)
                                MenuIcon(icon, tiles[index], large = true)
                                Text(label, Modifier.padding(top = 8.dp), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            }
                        }
                    }
                }
                GroupLabel("账本设置")
                Pearl {
                    Column {
                        SettingRow("周期账单", Icons.Outlined.EventRepeat, blue, "", recurring)
                    }
                }
                GroupLabel("应用设置")
                Pearl {
                    Column {
                        SettingRow("外观模式", Icons.Outlined.Palette, rose, appearance) { choosing = true }
                        HorizontalDivider(Modifier.padding(start = 66.dp, end = 16.dp), color = colors.outlineVariant.copy(alpha = .55f))
                        SettingRow("关于应用", Icons.Outlined.Info, if (silver) colors.primary else Color(0xFFE0D3FF), "") { about = true }
                    }
                }
                if (silver) Image(painterResource(R.drawable.silver_signet), null,
                    Modifier.align(Alignment.CenterHorizontally).padding(top = 24.dp).width(126.dp))
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun GroupLabel(label: String) {
    Text("✦  $label", Modifier.padding(start = 8.dp, top = if (LocalDragonTheme.current) 18.dp else 26.dp, bottom = 7.dp),
        fontSize = 13.sp, color = MaterialTheme.colorScheme.secondary)
}

@Composable
private fun MenuIcon(icon: ImageVector, tint: Color, large: Boolean = false) {
    val silver = LocalDragonTheme.current
    val size = if (silver) (if (large) 48.dp else 36.dp) else (if (large) 66.dp else 48.dp)
    Box(Modifier.size(size)
        .background(if (!silver) tint else tint.copy(alpha = if (large) .17f else .11f), RoundedCornerShape(if (large) 16.dp else 12.dp)),
        contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(if (silver) (if (large) 25.dp else 20.dp) else size * .55f), tint = if (silver) tint else Color(0xFF191821))
    }
}

@Composable
private fun SettingRow(label: String, icon: ImageVector, tint: Color, detail: String, action: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = if (LocalDragonTheme.current) 65.dp else 80.dp).clickable(onClick = action).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically) {
        MenuIcon(icon, tint)
        Text(label, Modifier.weight(1f).padding(horizontal = 12.dp), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        if (detail.isNotEmpty()) Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        Icon(Icons.Outlined.ChevronRight, null, Modifier.padding(start = 8.dp).size(17.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant)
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
                if (account == null) Text("名称可以是银行卡、微信、支付宝。", color = MaterialTheme.colorScheme.error)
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
            CategoryType(kindFilter) { kindFilter = it }
            Spacer(Modifier.weight(1f))
            Button(onClick = { editing = null; showDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = categoryPrimary(), contentColor = Color.White)) {
                Text("添加分类")
            }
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
