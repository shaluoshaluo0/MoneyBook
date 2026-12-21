package com.personal.moneybook

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.UiController
import androidx.test.espresso.ViewAction
import androidx.test.espresso.matcher.ViewMatchers.isRoot
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.size
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.personal.moneybook.data.*
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class StageTwoUiTest {
    @get:Rule val rule = createComposeRule()
    private val today = LocalDate.now()
    private val cash = AccountBalance(1, 1, "现金", "CNY", 10000, 8000)
    private val categories = (1L..64L).map {
        CategoryEntity(it, listOf("餐饮","交通","购物","居家","医疗","娱乐","其他支出").getOrNull(it.toInt()-1) ?: "分类$it", "expense")
    } + (101L..180L).map { CategoryEntity(it, if (it == 101L) "三餐" else "子项$it", "expense", 1) } +
        CategoryEntity(200, "公交", "expense", 2) + CategoryEntity(201, "工资", "income")
    private val state = DashboardState(1, listOf(cash, cash.copy(id = 2, name = "银行卡")), categories,
        listOf(TransactionRow(1, "expense", 2000, "CNY", 1, 101, today.toEpochDay(), "午餐", "现金", "三餐", 43200)),
        loading = false)
    private fun tag(s: String) = rule.onNodeWithTag(s, useUnmergedTree = s.startsWith("title_") || s.startsWith("detail_") || s.startsWith("amount_"))
    private fun shot(name: String) {
        rule.waitForIdle()
        captureWindow(name)
    }

    @Test fun calculatorBoundsAndKeysStayFixed() {
        rule.setContent { MaterialTheme { TransactionForm(state, { today }, null, Modifier, false, {}, {}) } }
        val keys = listOf("dialog", "expression", "preview", "backspace", "clear", "equals", "cancel", "done") +
            ("789÷456×123−.0+".map { "key_$it" } + "key_00")
        fun bounds() = keys.associateWith { tag("calculator_$it").fetchSemanticsNode().boundsInWindow }
        val initial = bounds()
        fun verify(value: String, name: String? = null) {
            tag("calculator_expression").assertTextEquals(value)
            assertEquals(initial, bounds())
            if (name != null) shot(name)
        }
        verify("0", "R01")
        tag("calculator_key_1").performClick()
        verify("1", "R02")
        tag("calculator_key_×").performClick()
        verify("1×", "R03")
        tag("calculator_done").assertIsNotEnabled()
        tag("calculator_key_5").performClick()
        tag("calculator_preview").assertTextEquals("¥5.00")
        verify("1×5", "R04")
        tag("calculator_equals").performClick()
        verify("5.00", "R05")
        tag("calculator_done").performClick()
        tag("transaction_amount").assertTextContains("¥5.00").performClick()
        tag("calculator_backspace").performClick()
        verify("5.0")
        tag("calculator_clear").performClick()
        verify("0")
        repeat(12) { tag("calculator_key_00").performClick() }
        verify("00".repeat(12))
        val scroll = tag("calculator_expression").fetchSemanticsNode().config[
            androidx.compose.ui.semantics.SemanticsProperties.HorizontalScrollAxisRange]
        assertTrue(scroll.maxValue() > 0f)
        assertEquals(scroll.maxValue(), scroll.value(), 0f)
    }

    @Test fun detailsByCurrencyAndLargeAmount() {
        val bill = state.transactions.first()
        val data = state.copy(categories = categories + CategoryEntity(300, "家庭日用品及节日赠礼采购超长分类名称", "expense", 3),
            transactions = listOf(bill, bill.copy(id = 2, kind = "income", currencyCode = "USD", categoryId = 201),
                bill.copy(id = 3, accountId = 2, accountName = "银行卡"),
                bill.copy(id = 4, categoryId = 300, amountMinor = 999999999999999999L)))
        rule.setContent { MaterialTheme { EntriesPage(data, null, {}, Modifier, {}, {}) } }
        tag("title_1").assertTextEquals("餐饮 › 三餐")
        tag("detail_1").assertTextEquals("现金")
        rule.onAllNodesWithText("CNY", substring = true).assertCountEquals(0)
        tag("amount_2").assertTextEquals("+USD 20.00")
        tag("entries").performScrollToNode(hasTestTag("bill_3"))
        tag("amount_3").assertTextEquals("-¥20.00")
        tag("detail_3").assertTextEquals("银行卡")
        shot("R18")
        tag("entries").performScrollToNode(hasTestTag("bill_4"))
        val amount = tag("amount_4").assertTextEquals("-¥9,999,999,999,999,999.99").assertIsDisplayed()
        val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        amount.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { it(layouts) }
        shot("R19")
        val result = layouts.single()
        assertFalse("布局 ${result.size} 可用 ${result.layoutInput.constraints} 字号 ${result.layoutInput.style.fontSize} 实宽 ${result.multiParagraph.width} 高 ${result.multiParagraph.height} 超宽 ${result.didOverflowWidth} 超高 ${result.didOverflowHeight}", result.hasVisualOverflow)
        assertEquals(1, layouts.single().lineCount)
        assertTrue(amount.fetchSemanticsNode().boundsInRoot.right <= tag("bill_4").fetchSemanticsNode().boundsInRoot.right)
    }

    @Test fun largeListRefreshesAfterInsertEditAndDelete() {
        val seed = state.transactions.first()
        val original = List(1000) { seed.copy(id = it + 1L, amountMinor = 100) }
        val data = mutableStateOf(state.copy(transactions = original))
        rule.setContent { MaterialTheme { EntriesPage(data.value, null, {}, Modifier, {}, {}) } }
        fun awaitExpense(value: String) {
            rule.waitUntil(10000) {
                rule.onAllNodes(hasTestTag("CNY_支出") and hasText(value)).fetchSemanticsNodes().size == 1
            }
        }
        awaitExpense("¥1,000.00")
        val added = seed.copy(id = 1001, amountMinor = 200)
        rule.runOnIdle { data.value = state.copy(transactions = listOf(added) + original) }
        awaitExpense("¥1,002.00")
        rule.runOnIdle { data.value = state.copy(transactions = listOf(added.copy(amountMinor = 300)) + original) }
        awaitExpense("¥1,003.00")
        rule.runOnIdle { data.value = state.copy(transactions = original) }
        awaitExpense("¥1,000.00")
        tag("bill_1001").assertDoesNotExist()
    }

    @Test fun monthNavigationAndRangeTotals() {
        rule.setContent {
            var month by remember { mutableStateOf<YearMonth?>(YearMonth.now()) }
            MaterialTheme { EntriesPage(state, month, { month = it }, Modifier, {}, {}) }
        }
        tag("CNY_结余").assertTextContains("-¥20.00")
        shot("01")
        tag("month").performClick()
        shot("02")
        tag("range_0").performClick()
        tag("year_wheel").performScrollToIndex(today.year - 2)
        tag("month_wheel").performScrollToIndex(6011)
        rule.onNodeWithText("确定").performClick()
        tag("CNY_收入").assertTextContains("¥0.00")
        rule.onNodeWithContentDescription("下个月").performClick()
        tag("month").assertTextContains("${today.year}年1月")
        rule.onNodeWithContentDescription("上个月").performClick()
        rule.onNodeWithText("账户实际余额").assertDoesNotExist()
        tag("month").performClick()
        tag("range_2").performClick()
        tag("CNY_支出").assertTextContains("¥20.00")
        tag("month").performClick()
        tag("range_0").performClick()
        rule.onNodeWithText("本月").performClick()
        tag("month").assertTextContains("${today.year}年${today.monthValue}月")
        assertTrue(state.accounts.all { it.balanceMinor == 8000L })
    }

    @Test fun gridExpansionScrollingAndType() {
        rule.setContent { MaterialTheme { TransactionForm(state, { today }, null, Modifier, false, {}, {}) } }
        shot("03")
        tag("calculator_key_5").performClick()
        tag("calculator_key_0").performClick()
        rule.onNodeWithText("完成").performClick()
        val grid = tag("category_grid").fetchSemanticsNode().boundsInRoot
        val cells = (1..20).map { tag("category_$it").assertIsDisplayed().fetchSemanticsNode().boundsInRoot }
        assertEquals(4, cells.map { it.top }.distinct().size)
        assertEquals(5, cells.map { it.left }.distinct().size)
        assertTrue(cells.last().bottom <= grid.bottom)
        shot("04")
        val top = tag("transaction_amount").fetchSemanticsNode().boundsInRoot
        assertTrue(top.bottom <= tag("source").fetchSemanticsNode().boundsInRoot.top)
        assertTrue(top.bottom <= tag("category_1").fetchSemanticsNode().boundsInRoot.top)
        tag("category_1").performClick()
        assertTrue(tag("category_101").fetchSemanticsNode().boundsInRoot.top >= tag("category_4").fetchSemanticsNode().boundsInRoot.bottom)
        val icon = rule.onNode(hasContentDescription("分类图标，", substring = true) and
            hasAnyAncestor(hasTestTag("category_101")), useUnmergedTree = true)
        val label = rule.onNodeWithText("三餐", useUnmergedTree = true)
        assertTrue(icon.fetchSemanticsNode().boundsInRoot.bottom <= label.fetchSemanticsNode().boundsInRoot.top)
        tag("category_101").performClick()
        tag("category_path").assertTextContains("分类：餐饮 › 三餐")
        shot("05")
        tag("category_2").performClick()
        tag("category_101").assertDoesNotExist()
        tag("category_200").assertIsDisplayed()
        tag("category_2").performClick()
        tag("category_200").assertDoesNotExist()
        tag("category_3").performClick()
        tag("category_3").assertIsSelected()
        tag("category_1").performClick()
        rule.onNodeWithText("仅使用一级分类").assertDoesNotExist()
        tag("category_grid").performScrollToNode(hasTestTag("category_180"))
        tag("category_180").performClick()
        tag("category_grid").performScrollToNode(hasTestTag("category_64"))
        tag("category_64").assertIsDisplayed()
        shot("06")
        assertEquals(top, tag("transaction_amount").fetchSemanticsNode().boundsInRoot)
        tag("transaction_save").assertIsDisplayed()
        tag("transaction_cancel").assertIsDisplayed()
        tag("transaction_time").performClick()
        shot("07")
        tag("time_cancel").performClick()
        tag("kind_income").performClick()
        tag("category_201").assertIsDisplayed()
        tag("category_path").assertTextContains("分类：请选择")
        tag("kind_expense").performClick().assertIsSelected()
        tag("category_path").assertIsDisplayed()
        tag("source").assertIsDisplayed()
        shot("10")
        tag("note").performClick().performTextInput("测试")
        tag("transaction_save").assertIsDisplayed()
    }

    @Test fun selectParentChildAndRestoreEdit() {
        var saved: TransactionDraft? = null
        var editing by mutableStateOf<TransactionRow?>(null)
        val incomeChild = CategoryEntity(202, "基本工资", "income", 201)
        val data = state.copy(categories = state.categories + incomeChild)
        rule.setContent {
            MaterialTheme {
                key(editing) {
                    TransactionForm(data, { today }, editing, Modifier, false, {}, { saved = it })
                }
            }
        }
        fun save(id: Long) {
            tag("category_$id").assertIsSelected()
            tag("transaction_save").performClick()
            rule.runOnIdle {
                assertEquals(id, saved?.categoryId)
                assertEquals(editing?.id, saved?.id)
                saved = null
            }
        }
        tag("calculator_key_5").performClick()
        tag("calculator_done").performClick()
        tag("transaction_save").performClick()
        rule.onNodeWithText("请选择分类").assertIsDisplayed()
        rule.runOnIdle { assertNull(saved) }
        tag("category_1").performClick()
        tag("category_path").assertTextEquals("分类：餐饮")
        tag("category_101").assertIsDisplayed().assertIsNotSelected()
        shot("R06")
        save(1)
        tag("category_101").performClick()
        tag("category_1").assertIsNotSelected()
        tag("category_path").assertTextEquals("分类：餐饮 › 三餐")
        shot("R07")
        save(101)
        tag("category_1").performClick()
        tag("category_101").assertIsNotSelected()
        save(1)
        tag("category_101").performClick()
        tag("category_3").performClick()
        tag("category_101").assertDoesNotExist()
        tag("category_path").assertTextEquals("分类：购物")
        save(3)
        tag("kind_income").performClick()
        tag("category_201").performClick()
        save(201)
        tag("category_202").performClick()
        save(202)
        rule.runOnIdle { editing = state.transactions.single() }
        tag("category_101").assertIsSelected()
        tag("category_1").performClick()
        save(1)
        rule.runOnIdle { editing = state.transactions.single().copy(categoryId = 1, categoryName = "餐饮") }
        tag("category_1").assertIsSelected()
        tag("category_101").performClick()
        save(101)
    }

    @Test fun noAvailableRootCannotSaveChild() {
        rule.setContent {
            MaterialTheme {
                CategoryDialog(null, listOf(categories.first().copy(isActive = false)), "expense", {}) { _,_,_,_,_ ->
                    fail("禁止保存无父分类的二级分类")
                }
            }
        }
        tag("category_name").performTextInput("早餐")
        androidx.test.espresso.Espresso.closeSoftKeyboard()
        rule.onNodeWithText("添加二级分类").performClick()
        rule.onNodeWithText("暂无可用的一级分类，请先添加同类型一级分类").assertIsDisplayed()
        tag("icon_save").assertIsNotEnabled()
        rule.onNodeWithText("添加一级分类").performClick()
        tag("icon_save").assertIsEnabled()
    }

    @Test fun iconsPreviewCancelResetSave() {
        var saved: Pair<String, Long>? = null
        var showing by mutableStateOf(true)
        rule.setContent {
            MaterialTheme {
                if (showing) CategoryDialog(categories.first(), categories, "expense", { showing = false }) { _, _, _, key, value ->
                    saved = key to value
                }
            }
        }
        tag("preview").assertContentDescriptionEquals("预览，餐饮")
        shot("08")
        tag("color_1").performScrollTo().performClick()
        tag("icon_list").performScrollToNode(hasTestTag("glyph_soup"))
        tag("glyph_soup").performScrollTo().performClick()
        tag("preview").assertContentDescriptionEquals("预览，汤、火锅")
        shot("09")
        tag("icon_cancel").performClick()
        rule.runOnIdle { assertNull(saved); showing = true }
        tag("icon_list").performScrollToNode(hasTestTag("glyph_soup"))
        tag("glyph_soup").performScrollTo().performClick()
        tag("reset_icon").performClick()
        tag("preview").assertContentDescriptionEquals("预览，餐饮")
        tag("color_1").performScrollTo().performClick()
        tag("icon_list").performScrollToNode(hasTestTag("glyph_soup"))
        tag("glyph_soup").performScrollTo().performClick()
        tag("icon_save").performClick()
        rule.runOnIdle { assertEquals("soup" to 0xFF2563EB, saved) }
    }

    @Test fun compactLargeTextStillAllowsSaving() {
        var saved: TransactionDraft? = null
        rule.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, 1.5f)) {
                MaterialTheme {
                    TransactionForm(state, { today }, null, Modifier.size(320.dp, 450.dp), false, {}, { saved = it })
                }
            }
        }
        tag("calculator_key_5").performClick()
        rule.onNodeWithText("完成").performClick()
        tag("category_grid").performScrollToNode(hasTestTag("category_3"))
        tag("category_3").performClick()
        tag("transaction_save").assertIsDisplayed().performClick()
        rule.runOnIdle {
            assertEquals(500L, saved?.amountMinor)
            assertEquals(3L, saved?.categoryId)
            assertEquals(today, saved?.date)
            assertNotNull(saved?.secondOfDay)
        }
    }

    @Test fun compactFiveDigitAmounts() {
        val data = state.copy(transactions = listOf(state.transactions.single().copy(amountMinor = 9999999L)))
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(2f, 1.2f)) {
                MaterialTheme { EntriesPage(data, null, {}, Modifier.size(320.dp, 640.dp), {}, {}) }
            }
        }
        for (node in listOf(tag("CNY_结余"), tag("amount_1"))) {
            node.assertTextEquals("-¥99,999.99")
            val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
            node.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { it(layouts) }
            assertFalse(layouts.single().hasVisualOverflow)
            assertEquals(1, layouts.single().lineCount)
        }
    }

    @Test fun allResourcesLoadOffline() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        glyphs.forEach { assertNotNull(it.key, context.getDrawable(it.drawable)) }
    }
}

internal fun captureWindow(name: String) {
        val folder = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir") ?: return
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            // 下拉菜单有独立窗口，Espresso 默认根匹配会等待被遮挡的 Activity 获取焦点。
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                val windows = android.view.inspector.WindowInspector.getGlobalWindowViews()
                    .filter { it.isShown && it.width > 0 && it.height > 0 &&
                        (name != "R16" || it.javaClass.simpleName.contains("Popup")) }
                // 自动计算器弹出时分别记录 Activity 和对话框，均为原始窗口。
                val window = if (name == "B00") windows.first() else windows.last()
                val image = Bitmap.createBitmap(window.width, window.height, Bitmap.Config.ARGB_8888)
                window.draw(Canvas(image))
                File(folder, "$name.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
                image.recycle()
            }
            return
        }
        // ATD 没有可读的显示缓冲区，从当前活动窗口的真实视图树直接绘制。
        onView(isRoot()).perform(object : ViewAction {
            override fun getConstraints() = isRoot()
            override fun getDescription() = "采集测试窗口"
            override fun perform(controller: UiController, view: View) {
                val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
                view.draw(Canvas(bitmap))
                File(folder, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                bitmap.recycle()
            }
        })
    }
