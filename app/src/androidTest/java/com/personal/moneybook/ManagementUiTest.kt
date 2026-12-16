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
        tag("edit_selected").assertDoesNotExist()
        captureWindow("多选")
        tag("bill_1").performClick()
        tag("edit_selected").assertExists()
        rule.onNodeWithText("取消选择").performClick()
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
        rule.onNodeWithText("取消").performClick()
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
        tag("kind_expense").assertIsSelected()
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
        rule.onNodeWithText("账户实际余额").performClick()
        tag("balance_1").assertTextEquals("CNY 1195.00")
        tag("balance_2").assertTextEquals("CNY 0.00")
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
