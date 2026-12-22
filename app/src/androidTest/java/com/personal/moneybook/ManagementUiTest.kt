package com.personal.moneybook

import android.app.Application
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.personal.moneybook.data.*
import java.time.LocalDate
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import androidx.test.platform.app.InstrumentationRegistry
import android.graphics.Bitmap
import java.io.File

class ManagementUiTest {
    @get:Rule val rule = createComposeRule()
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val db = Room.inMemoryDatabaseBuilder(app, MoneyBookDatabase::class.java).build()
    private lateinit var vm: MoneyBookViewModel
    private fun tag(name: String) = rule.onNodeWithTag(name)
    private fun waitFor(condition: (DashboardState) -> Boolean) {
        rule.waitUntil(12000) { condition(vm.state.value) }
        rule.waitForIdle()
    }

    @Before fun open() {
        runBlocking {
            val repo = LedgerRepository(db)
            val ledger = repo.initialize()
            repo.saveAccount(null, "微信", "CNY", 120000)
            repo.saveAccount(null, "支付宝", "CNY", 0)
            repo.saveCategory(null, "水果", "expense", 1, "apple", 0xFF2563EB)
            repo.saveTransaction(ledger, TransactionDraft(kind = "expense", accountId = 1, categoryId = 12,
                amountMinor = 1000, date = LocalDate.now(), note = "午餐", secondOfDay = 0))
        }
        vm = MoneyBookViewModel(app, db)
        rule.setContent { MoneyBookApp(vm) { LocalDate.now() } }
        waitFor { !it.loading }
    }

    @After fun close() {
        if (::vm.isInitialized) vm.viewModelScope.cancel()
        db.close()
    }

    @Test fun appearanceDefaultsAndChanges() {
        assertEquals("跟随系统",initialAppearance(10,10))
        assertEquals("白银龙娘",initialAppearance(10,20))
        for (night in listOf(false,true,false)) {
            assertEquals(night,usesDarkPalette("跟随系统",night))
            assertTrue(usesDarkPalette("深色",night))
            assertFalse(usesDarkPalette("白银龙娘",night))
            assertFalse(usesDarkPalette("浅色",night))
        }
    }

    @Test fun firstAccount() {
        val device = InstrumentationRegistry.getInstrumentation().uiAutomation
        val out = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")
        fun capture(name: String) {
            rule.waitForIdle()
            if (out == null) return
            android.os.SystemClock.sleep(550)
            val bitmap = checkNotNull(device.takeScreenshot())
            try {
                File(out, "$name.png").outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            } finally { bitmap.recycle() }
        }
        val repo = LedgerRepository(db)
        runBlocking {
            repo.deleteTransaction(1)
            repo.saveAccount(1,"微信","CNY",0)
            repo.deleteAccount(1)
            repo.deleteAccount(2)
        }
        waitFor { !it.loading && it.accounts.isEmpty() }
        tag("add_entry").performClick()
        rule.onNodeWithText("尚未创建账户").assertIsDisplayed()
        capture("29_prompt")
        rule.onNodeWithText("取消").performClick()
        tag("add_entry").performClick()
        rule.onNodeWithText("创建").performClick()
        rule.onNodeWithText("名称可以是银行卡、微信、支付宝。").assertIsDisplayed()
        capture("29_create")
        rule.onNodeWithText("取消").performClick()
        tag("add_entry").performClick()
        rule.onNodeWithText("创建").performClick()
        rule.onAllNodes(hasSetTextAction())[0].performTextInput("测试钱包")
        rule.onNodeWithText("保存").performClick()
        waitFor { it.accounts.singleOrNull()?.name == "测试钱包" }
        rule.waitUntil(10000) { rule.onAllNodesWithText("添加账户").fetchSemanticsNodes().isEmpty() }
        tag("add_entry").assertDoesNotExist()
        capture("29_entry")
    }

    @Test fun rangesAndSearchShareRowsAndTotals() {
        val today = LocalDate.now()
        val ledger = checkNotNull(vm.state.value.ledgerId)
        runBlocking {
            val repo = LedgerRepository(db)
            for ((date, amount) in listOf(today.withDayOfMonth(1).withMonth(if (today.monthValue == 1) 2 else 1) to 2000L,
                today.minusYears(1) to 3000L)) {
                repo.saveTransaction(ledger, TransactionDraft(kind = "expense", accountId = 1, categoryId = 1,
                    amountMinor = amount, date = date, note = "早餐"))
            }
        }
        waitFor { it.transactions.size == 3 }
        tag("CNY_支出").assertTextEquals("¥10.00")
        tag("month").performClick()
        tag("range_3").performClick()
        tag("start").assertExists()
        tag("end").assertExists()
        rule.onNodeWithText("确定").performClick()
        tag("CNY_支出").assertTextEquals("¥10.00")
        tag("month").performClick()
        tag("range_3").assertIsSelected()
        tag("range_1").performClick()
        rule.onNodeWithText("本年").performClick()
        tag("CNY_支出").assertTextEquals("¥30.00")
        tag("bill_3").assertDoesNotExist()
        tag("month").performClick()
        rule.onNodeWithText("取消").performClick()
        tag("month").assertTextEquals("${today.year}年")
        tag("month").performClick()
        tag("range_2").performClick()
        tag("CNY_支出").assertTextEquals("¥60.00")
        tag("bill_3").assertExists()
        tag("month").performClick()
        tag("range_0").performClick()
        rule.onNodeWithText("本月").performClick()
        tag("CNY_支出").assertTextEquals("¥10.00")
        rule.onNodeWithContentDescription("搜索账单").performClick()
        rule.onNode(hasSetTextAction()).performTextInput("早餐")
        tag("CNY_支出").assertTextEquals("¥50.00")
        rule.onNodeWithContentDescription("高级筛选").performClick()
        rule.onNodeWithText("最低金额").performTextInput("25")
        rule.onNodeWithText("确定").performClick()
        tag("CNY_支出").assertTextEquals("¥30.00")
        tag("bill_3").assertIsDisplayed()
        tag("bill_2").assertDoesNotExist()
        rule.onAllNodesWithText("CNY", substring = true).assertCountEquals(0)
    }

    // 设备原生截屏，包含底部弹窗、输入法和系统栏。只在隔离模拟器上切换测试键盘。
    @Test fun silverScreens() {
        val device = InstrumentationRegistry.getInstrumentation().uiAutomation
        val out = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")
        fun capture(name: String) {
            rule.waitForIdle()
            if (out == null) return
            android.os.SystemClock.sleep(550)
            val bitmap = checkNotNull(device.takeScreenshot())
            try {
                File(out, "$name.png").outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            } finally { bitmap.recycle() }
        }
        val ledger = checkNotNull(vm.state.value.ledgerId)
        val day = LocalDate.now().withDayOfMonth(16)
        val repo = LedgerRepository(db)
        runBlocking {
            repo.saveTransaction(ledger, TransactionDraft(1, "expense", 4800, 1, 1, day, "午餐", 46000))
            repo.saveTransaction(ledger, TransactionDraft(null, "income", 850000, 2, 8, day, "工资收入", 35000))
            repo.saveTransaction(ledger, TransactionDraft(null, "expense", 3200, 1, 3, day.minusDays(1), "日用品", 36000))
        }
        waitFor { it.transactions.size == 3 && it.transactions.any { row -> row.amountMinor == 4800L } }
        tag("CNY_收入").assertTextEquals("¥8,500.00")
        rule.onAllNodesWithText("CNY", substring = true).assertCountEquals(0)
        fun amount(id: Int) = rule.onNodeWithTag("amount_$id", useUnmergedTree = true)
        assertEquals(amount(1).fetchSemanticsNode().boundsInRoot.right, amount(2).fetchSemanticsNode().boundsInRoot.right, 1f)
        capture("01_明细页面")
        // 多日模拟账单让趋势图同时出现可核对的收入、支出柱。
        runBlocking {
            repo.saveTransaction(ledger, TransactionDraft(null, "expense", 350000, 1, 4, day.minusDays(12), "房租", 32000))
            repo.saveTransaction(ledger, TransactionDraft(null, "expense", 150000, 2, 2, day.minusDays(7), "车票", 33000))
        }
        waitFor { it.transactions.size == 5 }
        rule.onNodeWithText("统计").performClick()
        rule.waitUntil(12000) { rule.onAllNodesWithTag("bars").fetchSemanticsNodes().isNotEmpty() }
        capture("02_统计页面")
        tag("choose_period").performClick()
        tag("month_wheel").assertIsDisplayed()
        capture("19_选择年月")
        rule.onNodeWithText("取消").performClick()
        tag("stats").performScrollToNode(hasTestTag("rank_1"))
        rule.onNodeWithText("分类排行榜").assertIsDisplayed()
        tag("rank_1").assertHasClickAction().assertTextContains("餐饮")
        capture("18_分类排行榜")
        tag("stats").performScrollToIndex(0)
        tag("select_年度").performClick()
        rule.waitUntil(12000) { rule.onAllNodesWithTag("choose_period").fetchSemanticsNodes().isNotEmpty() }
        val yearLeft = tag("choose_period").fetchSemanticsNode().boundsInRoot.left
        val switchTop = tag("select_年度").fetchSemanticsNode().boundsInRoot.top
        capture("11_年度")
        tag("choose_period").performClick()
        tag("year_wheel").assertIsDisplayed()
        capture("20_选择年份")
        rule.onNodeWithText("取消").performClick()
        tag("select_自定义").performClick()
        rule.waitUntil(12000) { rule.onAllNodesWithTag("start").fetchSemanticsNodes().isNotEmpty() }
        val start = tag("start").assertHasClickAction().fetchSemanticsNode().boundsInRoot
        val end = tag("end").assertHasClickAction().fetchSemanticsNode().boundsInRoot
        assertEquals(yearLeft, start.left, 1f)
        assertEquals(yearLeft, end.left, 1f)
        assertTrue(start.bottom <= end.top)
        assertEquals(switchTop, tag("select_年度").fetchSemanticsNode().boundsInRoot.top, 1f)
        capture("12_自定义")
        rule.onNodeWithText("我的").performClick()
        rule.onNodeWithText("自动备份设置").assertDoesNotExist()
        capture("03_我的页面")
        for (mode in listOf("浅色", "深色", "白银龙娘")) {
            rule.onNodeWithText("外观模式").performScrollTo().performClick()
            rule.onNodeWithText(mode).performClick()
            rule.onNodeWithText(mode).assertExists()
            capture("我的_$mode")
        }
        rule.onNodeWithText("分类管理").performClick()
        rule.onNodeWithText("支出").assertIsSelected()
        capture("28_expense")
        rule.onNodeWithText("收入").performClick().assertIsSelected()
        capture("28_income")
        rule.onNodeWithText("支出").performClick()
        rule.onNodeWithText("添加分类").performClick()
        rule.onNodeWithText("添加一级分类").assertIsSelected()
        tag("所属一级分类").assertDoesNotExist()
        tag("icon_save").assertIsNotEnabled()
        fun checkCategoryButtons() {
            val height = device.takeScreenshot()?.let { bitmap ->
                try { bitmap.height } finally { bitmap.recycle() }
            } ?: error("无法读取模拟器屏幕高度")
            for (button in listOf("icon_cancel", "icon_save")) {
                val bounds = tag(button).assertIsDisplayed().fetchSemanticsNode().boundsInWindow
                assertTrue("分类按钮越界", bounds.bottom <= height && bounds.top >= 0)
            }
        }
        checkCategoryButtons()
        capture("28_root")
        rule.onNodeWithText("添加二级分类").performClick()
        tag("所属一级分类").assertIsDisplayed()
        checkCategoryButtons()
        capture("28_child")
        tag("所属一级分类").performClick()
        tag("option_1").assertIsDisplayed()
        tag("option_12").assertDoesNotExist()
        capture("28_parent")
        tag("option_1").performClick()
        tag("category_name").performTextInput("水果")
        androidx.test.espresso.Espresso.closeSoftKeyboard()
        tag("icon_save").assertIsNotEnabled()
        tag("category_name").performTextReplacement("新分类")
        androidx.test.espresso.Espresso.closeSoftKeyboard()
        tag("icon_save").assertIsEnabled()
        rule.onNode(hasText("收入") and hasAnyAncestor(isDialog())).performClick()
        tag("icon_save").assertIsNotEnabled()
        tag("所属一级分类").performClick()
        tag("option_1").assertDoesNotExist()
        tag("option_8").performClick()
        tag("icon_save").assertIsEnabled()
        rule.onNodeWithText("添加一级分类").performClick()
        tag("所属一级分类").assertDoesNotExist()
        tag("icon_cancel").performClick()
        rule.onNodeWithContentDescription("返回").performClick()
        rule.onNodeWithText("数据管理").performClick()
        rule.onNodeWithText("目录选择对照测试").assertDoesNotExist()
        capture("13_数据管理")
        rule.onNodeWithText("自动备份设置").performClick()
        rule.onNodeWithText("查看目录诊断").assertDoesNotExist()
        rule.onNodeWithText("选择备份目录").assertIsEnabled()
        capture("14_自动备份设置")
        rule.onNodeWithContentDescription("返回").performClick()
        rule.onNodeWithContentDescription("返回").performClick()
        rule.onNodeWithText("明细").performClick()
        tag("month").performClick()
        tag("range_0").assertIsSelected()
        capture("04_账单范围选择")
        tag("range_0").performClick()
        capture("15_选择月份")
        rule.onNodeWithText("取消").performClick()
        tag("month").performClick()
        tag("range_1").performClick()
        tag("month_wheel").assertDoesNotExist()
        capture("16_选择年份")
        tag("year_wheel").performScrollToIndex(2020)
        rule.onNodeWithText("取消").performClick()
        tag("month").performClick()
        tag("range_3").performClick()
        capture("17_自定义日期")
        rule.onNodeWithText("取消").performClick()
        tag("bill_1").performTouchInput { longClick() }
        tag("bill_2").performClick()
        tag("bill_3").performClick()
        tag("edit_selected").assertIsNotEnabled()
        capture("05_账单多选状态")
        rule.onNodeWithText("取消").performClick()
        tag("add_entry").performClick()
        val bottom = tag("calculator_dialog").fetchSemanticsNode().boundsInWindow.bottom
        listOf("calculator_cancel", "calculator_done").forEach { control ->
            val bounds = tag(control).assertIsDisplayed().fetchSemanticsNode().boundsInWindow
            assertTrue(bounds.bottom <= bottom && bounds.height > 0f)
        }
        capture("16_金额计算器")
        listOf("1","8",".","5","0","+","6",".","5","0").forEach { tag("calculator_key_$it").performClick() }
        tag("calculator_preview").assertTextEquals("¥25.00")
        capture("17_计算过程")
        tag("calculator_cancel").performClick()
        tag("transaction_amount").assertTextContains("¥0.00")
        capture("06_记账页面")
        tag("kind_income").performClick()
        tag("category_8").performClick()
        capture("07_收入记账")
        tag("kind_expense").performClick()
        tag("category_1").performClick()
        tag("category_12").performClick().assertIsSelected()
        capture("08_二级分类选择")
        tag("transaction_cancel").performClick()
        runBlocking {
            repo.saveTransaction(ledger, TransactionDraft(1, "expense", 9496799, 1, 1, day, "测试金额", 46000))
        }
        waitFor { it.transactions.any { row -> row.amountMinor == 9496799L } }
        tag("entries").performScrollToIndex(0)
        tag("CNY_支出").assertTextEquals("¥99,999.99").assertIsDisplayed()
        tag("CNY_结余").assertTextEquals("-¥91,499.99")
        listOf(tag("CNY_支出"), tag("CNY_结余"), amount(1)).forEach { node ->
            val results = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
            node.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { it(results) }
            assertFalse(results.single().hasVisualOverflow)
        }
        capture("09_五位数金额显示")
        tag("entries").performTouchInput { swipeUp() }
        rule.waitForIdle()
        assertTrue(tag("bill_4").assertIsDisplayed().fetchSemanticsNode().boundsInRoot.bottom <=
            tag("add_entry").fetchSemanticsNode().boundsInRoot.top)
        capture("15_明细底部")
        tag("add_entry").performClick()
        tag("calculator_cancel").performClick()
        if (out != null && android.os.Build.VERSION.SDK_INT >= 30 && android.os.Build.MODEL.contains("sdk", ignoreCase = true)) {
            fun keyboard(enabled: Int) {
                android.os.ParcelFileDescriptor.AutoCloseInputStream(
                    device.executeShellCommand("settings put secure show_ime_with_hard_keyboard $enabled")).use { it.readBytes() }
            }
            try {
                keyboard(1)
                android.os.SystemClock.sleep(600)
                tag("note").performTouchInput { click() }
                tag("note").assertIsFocused()
                val window = rule.runOnIdle {
                    android.view.inspector.WindowInspector.getGlobalWindowViews().first { it.hasWindowFocus() }
                }
                val ime = android.view.WindowInsets.Type.ime()
                rule.runOnIdle { window.windowInsetsController?.show(ime) }
                rule.waitUntil(15000) {
                    rule.runOnIdle { window.rootWindowInsets?.isVisible(ime) == true }
                }
                tag("note").performTextInput("午餐")
                tag("transaction_amount").assertIsDisplayed()
                tag("transaction_date").assertIsDisplayed()
                tag("source").assertIsDisplayed()
                capture("10_键盘弹出状态")
                val keyboardTop = rule.runOnIdle {
                    window.height - checkNotNull(window.rootWindowInsets).getInsets(ime).bottom
                }
                val save = tag("transaction_save").assertIsDisplayed().fetchSemanticsNode()
                assertTrue("键盘挡住保存按钮", save.boundsInWindow.bottom <= keyboardTop + 1)
            } finally {
                androidx.test.espresso.Espresso.closeSoftKeyboard()
                keyboard(0)
            }
        }
    }

    @Test fun saveParentAndMoveChild() {
        tag("add_entry").performClick()
        tag("calculator_key_5").performClick()
        tag("calculator_done").performClick()
        rule.waitForIdle()
        captureWindow("记账全页")
        tag("category_1").performClick()
        tag("category_1").assertIsSelected()
        rule.waitForIdle()
        captureWindow("分类选择")
        tag("note").performTextInput("午餐")
        androidx.test.espresso.Espresso.closeSoftKeyboard()
        rule.waitForIdle()
        captureWindow("日期账户备注")
        tag("transaction_save").performClick()
        waitFor { it.transactions.size == 2 }
        assertEquals(1L, vm.state.value.transactions.first().categoryId)
        tag("bill_2").assertIsDisplayed()
        captureWindow("R08")
        rule.onNodeWithText("我的").performClick()
        rule.onNodeWithText("分类管理").performClick()
        rule.onAllNodesWithText("分类管理").assertCountEquals(1)
        tag("edit_category_12").performClick()
        tag("所属一级分类").assertIsDisplayed()
        rule.waitForIdle()
        captureWindow("R15")
        tag("所属一级分类").performClick()
        tag("option_3").assertIsDisplayed()
        captureWindow("R16")
        tag("option_3").performClick()
        tag("icon_save").performClick()
        tag("confirm_move").assertIsDisplayed().performClick()
        waitFor { state -> state.categories.single { it.id == 12L }.parentId == 3L }
        val child = tag("manage_12").performScrollTo().fetchSemanticsNode()
        assertTrue(child.boundsInRoot.top >= tag("manage_3").fetchSemanticsNode().boundsInRoot.bottom)
        tag("icon_save").assertDoesNotExist()
        captureWindow("R17")
        rule.onNodeWithText("明细").performClick()
        tag("bill_1").performScrollTo().performTouchInput { longClick() }
        tag("edit_selected").performClick()
        tag("category_path").assertTextEquals("分类：购物 › 水果")
    }

    @Test fun categoryConfirmationAndMigration() {
        rule.onNodeWithText("我的").performClick()
        rule.onNodeWithText("分类管理").performClick()
        captureWindow("R09")
        rule.onNodeWithText("停用").assertDoesNotExist()
        rule.onNodeWithText("启用").assertDoesNotExist()
        tag("delete_category_1").performClick()
        tag("confirm_delete").assertDoesNotExist()
        tag("cancel_delete").performClick()
        tag("delete_category_2").performClick()
        tag("confirm_delete").assertIsDisplayed()
        rule.waitForIdle()
        captureWindow("R10")
        tag("cancel_delete").performClick()
        tag("delete_category_2").assertIsDisplayed().performClick()
        tag("confirm_delete").performClick()
        waitFor { state -> state.categories.none { it.id == 2L } }
        tag("delete_category_12").performClick()
        tag("confirm_delete").assertIsNotEnabled()
        captureWindow("R11")
        tag("请选择目标分类").performClick()
        tag("option_12").assertDoesNotExist()
        tag("option_8").assertDoesNotExist()
        tag("option_1").performClick()
        tag("confirm_delete").performClick()
        waitFor { state -> state.categories.none { it.id == 12L } && state.transactions.single().categoryId == 1L }
        assertEquals(119000L, vm.state.value.accounts.first().balanceMinor)
    }

    @Test fun batchSelectionAndRollback() {
        runBlocking {
            val repo = LedgerRepository(db)
            val ledger = checkNotNull(vm.state.value.ledgerId)
            assertTrue(runCatching { repo.deleteSelected(ledger, linkedSetOf(1L,999L)) }.isFailure)
            repo.saveTransaction(ledger, TransactionDraft(kind = "expense", accountId = 1, categoryId = 12,
                amountMinor = 500, date = LocalDate.now(), note = "测试", secondOfDay = 1))
        }
        waitFor { it.transactions.size == 2 }
        tag("bill_2").performScrollTo().performTouchInput { longClick() }
        tag("bill_1").performScrollTo().performClick()
        tag("edit_selected").assertIsNotEnabled()
        tag("navigation").assertDoesNotExist()
        tag("add_entry").assertDoesNotExist()
        captureWindow("多选")
        tag("bill_1").performClick()
        tag("edit_selected").assertExists()
        rule.onNodeWithContentDescription("取消选择").performClick()
        tag("delete_selected").assertDoesNotExist()
        tag("bill_2").performScrollTo().performTouchInput { longClick() }
        tag("bill_1").performScrollTo().performClick()
        tag("delete_selected").performClick()
        rule.onNodeWithText("删除选中的 2 笔账单？").assertExists()
        tag("confirm_batch").performClick()
        waitFor { it.transactions.isEmpty() && it.accounts.first().balanceMinor == 120000L }
    }

    @Test fun deleteLastEntryAfterScrolling() {
        tag("delete_selected").assertDoesNotExist()
        tag("bill_1").performScrollTo().performTouchInput { longClick() }
        tag("delete_selected").performClick()
        rule.onNode(hasText("取消") and hasAnyAncestor(isDialog())).performClick()
        assertEquals(1, vm.state.value.transactions.size)
        tag("delete_selected").performClick()
        tag("confirm_batch").performClick()
        waitFor { it.transactions.isEmpty() }
        assertEquals(120000L, vm.state.value.accounts.first().balanceMinor)
    }

    @Test fun accountConfirmationAndProtection() {
        rule.onNodeWithText("我的").performClick()
        rule.onNodeWithText("账户管理").performClick()
        captureWindow("R12")
        rule.onNodeWithText("停用").assertDoesNotExist()
        tag("delete_account_2").performClick()
        tag("confirm_delete").assertIsDisplayed()
        rule.waitForIdle()
        captureWindow("R13")
        tag("cancel_delete").performClick()
        assertEquals(2, vm.state.value.accounts.size)
        tag("delete_account_1").performClick()
        tag("confirm_delete").assertDoesNotExist()
        rule.onNodeWithText("请先处理 1 笔收支账单。").assertIsDisplayed()
        captureWindow("R14")
        tag("cancel_delete").performClick()
        tag("delete_account_2").performClick()
        tag("confirm_delete").performClick()
        waitFor { it.accounts.size == 1 }
        assertEquals(1L, vm.state.value.accounts.single().id)
    }
    @Test fun twoEqualKindsAndAccountTotals() {
        fun checkKinds() {
            val left = tag("kind_expense").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            val right = tag("kind_income").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            assertEquals(left.width, right.width, 1f)
            assertTrue(left.right <= right.left)
            rule.onAllNodes(SemanticsMatcher("账单类型") {
                it.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.TestTag)
                    ?.startsWith("kind_") == true
            }).assertCountEquals(2)
        }
        tag("add_entry").performClick()
        tag("calculator_dialog").assertIsDisplayed()
        // 计算器显示时，读屏只能访问面板，底层表单仍保有默认支出选中状态。
        tag("kind_expense").assertDoesNotExist()
        rule.onNodeWithTag("kind_expense", useUnmergedTree = true).assertIsSelected()
        rule.waitForIdle()
        captureWindow("B00")
        captureWindow("B02")
        tag("calculator_key_5").performClick()
        tag("calculator_done").performClick()
        checkKinds()
        tag("kind_expense").assertIsSelected()
        captureWindow("B01")
        tag("kind_income").performClick().assertIsSelected()
        tag("category_8").assertIsDisplayed()
        captureWindow("B03")
        tag("category_8").performClick()
        tag("transaction_save").performClick()
        waitFor { it.transactions.size == 2 && it.accounts.first().balanceMinor == 119500L }
        tag("bill_2").assertIsDisplayed()
        captureWindow("B05")
        rule.onNodeWithText("账户实际余额").assertDoesNotExist()
        rule.onNodeWithText("我的").performClick()
        rule.onNodeWithText("账户管理").performClick()
        rule.onNodeWithText("余额  CNY 1195.00").assertIsDisplayed()
        rule.onNodeWithText("余额  CNY 0.00").assertIsDisplayed()
        rule.onNodeWithText("明细").performClick()
        captureWindow("B06")
        tag("entries").performScrollToNode(hasTestTag("bill_2"))
        tag("bill_2").performScrollTo().performTouchInput { longClick() }
        tag("edit_selected").performClick()
        checkKinds()
        tag("kind_income").assertIsSelected()
        captureWindow("B04")
        tag("source").performClick()
        rule.onNodeWithText("支付宝（CNY）").performClick()
        tag("transaction_save").performClick()
        waitFor { it.transactions.any { row -> row.id == 2L && row.accountId == 2L } &&
            it.accounts.map { account -> account.balanceMinor } == listOf(119000L,500L) }
        tag("entries").performScrollToNode(hasTestTag("bill_2"))
        tag("bill_2").performScrollTo().performTouchInput { longClick() }
        tag("edit_selected").performClick()
        tag("source").performClick()
        rule.onNodeWithText("微信（CNY）").performClick()
        tag("kind_expense").performClick()
        tag("category_1").performClick()
        tag("transaction_save").performClick()
        waitFor { it.transactions.find { row -> row.id == 2L }?.kind == "expense" &&
            it.accounts.first().balanceMinor == 118500L }
    }

    @Test fun repeatedNavigationAndThemes() {
        val out = androidx.test.platform.app.InstrumentationRegistry.getArguments()
            .getString("additionalTestOutputDir")
        fun sample(step: Int) {
            rule.waitForIdle()
            android.os.SystemClock.sleep(400)
            val runtime = Runtime.getRuntime()
            out?.let {
                java.io.File(it, "navigation.csv").appendText(
                    "$step,${android.os.Debug.getPss()},${runtime.totalMemory()-runtime.freeMemory()}\n")
            }
        }
        sample(0)
        repeat(9) { index ->
            rule.onNodeWithText("统计").performClick()
            rule.waitUntil(10000) { rule.onAllNodesWithTag("bars").fetchSemanticsNodes().isNotEmpty() }
            rule.onNodeWithText("我的").performClick()
            val mode = listOf("浅色","深色","白银龙娘")[index % 3]
            rule.onNodeWithText("外观模式").performScrollTo().performClick()
            rule.onNodeWithText(mode).performClick()
            rule.onNodeWithText("明细").performClick()
            tag("add_entry").performClick()
            tag("calculator_cancel").performClick()
            tag("transaction_cancel").performClick()
            tag("add_entry").assertExists()
            sample(index + 1)
        }
    }

    @Test fun statisticsBackNavigation() {
        rule.onNodeWithText("统计").performClick()
        fun tab(label: String) = rule.onNode(hasText(label) and hasAnyAncestor(hasTestTag("navigation")))
        tab("统计").assertIsDisplayed().assertIsSelected()
        tab("明细").performClick()
        tab("明细").assertIsSelected()
        tab("统计").performClick()
        tab("我的").performClick()
        tab("我的").assertIsSelected()
        tab("统计").performClick()
        tab("统计").assertIsSelected()
        tag("stat_back").assertDoesNotExist()
        captureWindow("统计首页")
        androidx.test.espresso.Espresso.pressBack()
        tag("navigation").assertExists()
        tab("我的").assertIsSelected()
        captureWindow("我的首页")
        tab("明细").performClick()
        tab("我的").performClick()
        rule.onNodeWithText("统计").performClick()
        androidx.test.espresso.Espresso.pressBack()
        tag("navigation").assertExists()
    }

    @Test fun invalidDirectoryDoesNotReplaceSavedSettings() {
        val backup = LocalBackup(app, Exchange(db))
        val before = backup.local.all
        val grants = app.contentResolver.persistedUriPermissions.map { it.uri }
        val uri = android.net.Uri.parse("content://invalid.moneybook.test/tree/denied")
        val intent = android.content.Intent().setData(uri)
        fun result(code: Int) = androidx.activity.result.ActivityResult(code, intent)
        assertNull(backup.receiveDirectory(result(android.app.Activity.RESULT_CANCELED)))
        val ok = result(android.app.Activity.RESULT_OK)
        assertTrue(runCatching { backup.receiveDirectory(ok) }.exceptionOrNull() is DirectoryFailure)
        intent.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
            android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        assertTrue(runCatching { backup.receiveDirectory(ok) }.exceptionOrNull() is DirectoryFailure)
        assertTrue(runCatching { runBlocking { backup.saveSettings(uri.toString(), "每天", 5) } }
            .exceptionOrNull() is DirectoryFailure)
        assertEquals(before, backup.local.all)
        assertEquals(grants, app.contentResolver.persistedUriPermissions.map { it.uri })
    }

    @Test fun dataScrollAcrossWidth() {
        rule.onNodeWithText("我的").performClick()
        rule.onNodeWithText("数据管理").performClick()
        rule.onNodeWithText("CSV 账单导出").performScrollTo().performClick()
        val area = tag("data_scroll")
        val key = androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange
        for (fraction in listOf(0.02f,0.5f,0.98f)) {
            area.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.ScrollBy) { it(0f,-10000f) }
            rule.waitForIdle()
            area.performTouchInput {
                val x = width * fraction
                swipe(androidx.compose.ui.geometry.Offset(x,height*0.84f),
                    androidx.compose.ui.geometry.Offset(x,height*0.24f),500)
            }
            rule.waitForIdle()
            assertTrue(area.fetchSemanticsNode().config[key].value() > 0f)
        }
    }

    @Test fun dataManagementAndCancellation() {
        rule.onNodeWithText("我的").performClick()
        rule.onNodeWithText("数据管理").performClick()
        rule.onNodeWithText("CSV 账单导入").assertIsDisplayed()
        rule.waitForIdle()
        captureWindow("D01")
        for ((i,page) in listOf("CSV 账单导入","CSV 账单导出","完整数据备份","完整数据恢复","自动备份设置","清除全部数据").withIndex()) {
            rule.onNodeWithText(page).performScrollTo().performClick()
            rule.waitForIdle()
            captureWindow("D0"+(i+2))
            if (i == 0) rule.onAllNodesWithText("下载模板").assertCountEquals(2)
            if (i == 5) {
                rule.onAllNodesWithText(page).onLast().performScrollTo().performClick()
                rule.onNodeWithText("取消").performClick()
                assertEquals(1,vm.state.value.transactions.size)
                rule.onAllNodesWithText(page).onLast().performScrollTo().performClick()
                rule.onNodeWithText("继续").performClick()
                rule.onNodeWithText("备份并清除").assertIsDisplayed()
                rule.onNodeWithText("直接清除").assertIsDisplayed()
                rule.onNodeWithText("取消").performClick()
                assertEquals(1,vm.state.value.transactions.size)
            }
            rule.onNodeWithContentDescription("返回").performClick()
        }
    }
}
