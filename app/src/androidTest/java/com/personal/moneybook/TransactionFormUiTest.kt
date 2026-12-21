package com.personal.moneybook

import android.util.Log
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.*
import androidx.compose.ui.test.printToLog
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.room.Room
import com.personal.moneybook.data.DatePickerDate
import com.personal.moneybook.data.MoneyBookDatabase
import com.personal.moneybook.data.TransactionEntity
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TransactionFormUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun automaticCalculatorAndAmountBodyReturnExactResult() {
        openTransactionForm()
        compose.onNodeWithTag("transaction_amount").performClick()
        compose.onNodeWithTag("calculator_clear").assertIsDisplayed()
        listOf("5", "0").forEach { compose.onNodeWithTag("calculator_key_$it").performClick() }
        compose.onNodeWithText("完成").performClick()
        compose.onNodeWithTag("transaction_amount").assertTextContains("¥50.00")

        compose.onNodeWithTag("transaction_amount").performClick()
        compose.onNodeWithTag("calculator_expression").assertTextContains("50.00")
        compose.onNodeWithTag("calculator_clear").performClick()
        listOf("1", "0", "÷", "2").forEach { compose.onNodeWithTag("calculator_key_$it").performClick() }
        compose.onNodeWithText("完成").performClick()
        compose.onNodeWithTag("transaction_amount").assertTextContains("¥5.00")

        compose.onNodeWithTag("transaction_amount").performClick()
        compose.onNodeWithTag("calculator_clear").performClick()
        listOf("1", "0", "+", "5", "×", "2").forEach { compose.onNodeWithTag("calculator_key_$it").performClick() }
        compose.onNodeWithTag("calculator_equals").performClick()
        compose.onNodeWithTag("calculator_expression").assertTextContains("20.00")
        compose.onNodeWithText("完成").performClick()
        compose.onNodeWithTag("transaction_amount").assertTextContains("¥20.00")

        compose.onNodeWithTag("transaction_amount").performClick()
        compose.onNodeWithTag("calculator_clear").performClick()
        listOf("0", ".", "1").forEach { compose.onNodeWithTag("calculator_key_$it").performClick() }
        compose.onNodeWithTag("calculator_cancel").performClick()
        compose.onNodeWithTag("transaction_amount").assertTextContains("¥20.00")

        compose.onNodeWithTag("transaction_amount").performClick()
        compose.onNodeWithTag("calculator_key_÷").performClick()
        compose.onNodeWithTag("calculator_key_0").performClick()
        compose.onNodeWithText("不能除以 0").assertIsDisplayed()
        compose.onNodeWithText("完成").assertIsNotEnabled()
        compose.onNodeWithTag("calculator_backspace").performClick()
        compose.onNodeWithTag("calculator_key_2").performClick()
        compose.onNodeWithText("完成").performClick()
        compose.onNodeWithTag("transaction_amount").assertTextContains("¥10.00")
    }

    // 固定测试时钟的日历起点，目标日按当月长度推算，不依赖运行时的月份或语言。
    private val initial = LocalDate.ofEpochDay(0)
    private val chosen = initial.plusDays(initial.lengthOfMonth() / 2L)
    private val date get() = compose.onNodeWithTag("transaction_date")

    @Test fun dateBodyOpensPicker() {
        startDateForm()
        openPicker(arrow = false)
    }

    @Test fun dateArrowOpensPicker() {
        startDateForm()
        openPicker(arrow = true)
    }

    @Test fun dateSelectionChangesSelectedCell() {
        startDateForm()
        openPicker(arrow = false)
        selectDay()
    }

    @Test fun dateConfirmationClosesDialog() {
        startDateForm()
        openPicker(arrow = true)
        selectDay()
        confirmDay()
    }

    @Test fun confirmedDateReturnsToField() {
        startDateForm()
        openPicker(arrow = false)
        selectDay()
        confirmDay()
        checkReturnedDate()
    }

    @Test fun dateCancellationRetainsOriginalDate() {
        startDateForm()
        openPicker(arrow = true)
        selectDay()
        cancelDay()
        openPicker(arrow = false)
    }

    @Test fun dateBodyAndArrowOpenPickerAndConfirmedDateIsSaved() {
        val id = saveAndVerifyDate()
        reopen(id)
    }

    @Test fun savedDateSurvivesActivityRecreationAndEditing() {
        val id = saveAndVerifyDate()
        step("重建界面后加载同一笔明细") {
            compose.activityRule.scenario.recreate()
            awaitNode(hasTestTag("bill_$id"))
        }
        reopen(id)
    }

    private fun startDateForm() = step("进入新账单并核对初始日期") {
        val activity = compose.activity
        compose.runOnIdle { activity.currentDate = { initial } }
        Log.d("MoneyBookDateTest", "语言=${activity.resources.configuration.locales[0]} 时区=${ZoneId.systemDefault()}")
        awaitNode(hasContentDescription("记一笔"))
        compose.onNodeWithContentDescription("记一笔").performClick()
        if (compose.onAllNodes(hasText("尚未创建账户")).fetchSemanticsNodes().isNotEmpty()) {
            compose.onNodeWithText("创建").performClick()
            compose.onNodeWithText("账户名称").performTextInput("日期测试账户")
            compose.onNodeWithText("保存").performClick()
        }
        awaitNode(hasTestTag("calculator_cancel"))
        compose.onNodeWithTag("calculator_cancel").assertIsDisplayed().performClick()
        compose.onNodeWithTag("calculator_button").assertDoesNotExist()
        compose.onNodeWithTag("navigation").assertDoesNotExist()
        date.assertTextContains(initial.toString())
    }

    private fun openPicker(arrow: Boolean) = step(if (arrow) "箭头打开日期弹窗" else "主体打开日期弹窗") {
        date.assertIsDisplayed()
        if (arrow) compose.onNodeWithTag("date_picker_button").assertIsDisplayed().performClick()
        else date.performClick()
        compose.onNode(isDialog()).assertExists()
        compose.onNodeWithTag("date_picker").assertIsDisplayed()
        assertEquals("zh", compose.activity.resources.configuration.locales[0].language)
        compose.onNodeWithText("Select date").assertDoesNotExist()
        compose.onNodeWithTag("date_confirm").assertTextContains("确定").assertIsDisplayed().assertIsEnabled()
        compose.onNodeWithTag("date_cancel").assertIsDisplayed()
        compose.onNode(dayCell(initial)).assertIsSelected()
    }

    @OptIn(ExperimentalMaterial3Api::class)
    private fun dayCell(value: LocalDate): SemanticsMatcher {
        // Material 3 1.3.1 将完整日期放在可点击日期格的 Text，而非数字子节点或 ContentDescription。
        val locale = compose.activity.resources.configuration.locales[0]
        val label = checkNotNull(DatePickerDefaults.dateFormatter().formatDate(
            DatePickerDate.toMillis(value), locale, forContentDescription = true
        ))
        return hasAnyAncestor(isDialog()) and hasClickAction() and hasText(label)
    }

    private fun selectDay() = step("匹配唯一可点击日期格并检查选中状态变化") {
        val cell = dayCell(chosen)
        awaitNode(cell)
        val day = compose.onNode(cell)
        day.assertIsDisplayed().assertIsNotSelected().performClick()
        day.assertIsSelected()
        compose.onNode(dayCell(initial)).assertIsNotSelected()
        day.printToLog("MoneyBookDateTest")
        compose.onNode(cell, useUnmergedTree = true).assertIsSelected().printToLog("MoneyBookDateTest")
    }

    private fun confirmDay() = step("确认日期后关闭弹窗") {
        compose.onNodeWithTag("date_confirm").assertIsEnabled().performClick()
        compose.onNode(isDialog()).assertDoesNotExist()
    }

    private fun checkReturnedDate() = step("确认后回填所选日期") {
        date.assertTextContains(chosen.toString())
    }

    private fun cancelDay() = step("取消关闭弹窗并保留原日期") {
        compose.onNodeWithTag("date_cancel").assertIsDisplayed().performClick()
        compose.onNode(isDialog()).assertDoesNotExist()
        date.assertTextContains(initial.toString())
    }

    private fun saveAndVerifyDate(): Long {
        val previousMessage = openTransactionForm()
        captureWindow("form")
        step("用内置计算器输入测试金额") {
            compose.onNodeWithTag("transaction_amount").performClick()
            compose.onNodeWithTag("calculator_clear").performClick()
            listOf("1", ".", "0", "0").forEach { compose.onNodeWithTag("calculator_key_$it").performClick() }
            compose.onNodeWithText("完成").performClick()
            compose.onNodeWithTag("transaction_amount").assertTextContains("¥1.00")
        }
        openPicker(arrow = false)
        captureWindow("date")
        selectDay()
        cancelDay()
        openPicker(arrow = true)
        selectDay()
        confirmDay()
        checkReturnedDate()

        compose.onNodeWithTag("category_path").assertTextContains("分类：请选择")
        compose.onNodeWithText("交通").performClick()
        compose.onNodeWithTag("category_path").assertTextContains("分类：交通")
        setTime()
        date.assertTextContains(chosen.toString())
        val before = step("读取保存前的账单编号") { readRows().map { it.id }.toSet() }
        step("旧提示已消失，保存按钮可见且可用") {
            compose.onNodeWithText("账户已保存").assertDoesNotExist()
            val save = compose.onNodeWithTag("transaction_save")
                .assertTextContains("保存").assertIsDisplayed().assertIsEnabled()
            val center = save.fetchSemanticsNode().boundsInRoot.center
            Log.d("MoneyBookDateTest", "原提示区包含保存中心=${previousMessage.contains(center)}")
            save.performClick()
        }
        step("保存返回明细") {
            try {
                awaitNode(hasTestTag("entries_title"))
            } catch (e: Exception) {
                val added = readRows().count { it.id !in before }
                val tags = listOf("navigation", "calculator_expression", "transaction_save", "category_path", "month")
                    .filter { compose.onAllNodes(hasTestTag(it)).fetchSemanticsNodes().isNotEmpty() }
                throw AssertionError("保存后新增 $added 行，可见节点 $tags", e)
            }
            compose.onNodeWithTag("entries_title").assertIsDisplayed()
        }
        step("显示账单保存成功提示") {
            awaitNode(hasText("账单已保存"))
            compose.onNodeWithText("账单已保存").assertIsDisplayed()
        }
        val id = step("独立 Room 连接核对唯一新增行、日期和金额") {
            val added = readRows().filterNot { it.id in before }
            assertEquals("新增行数", 1, added.size)
            val row = added.single()
            assertEquals("入库日期", chosen.toEpochDay(), row.occurredAtEpochDay)
            assertEquals("入库金额（分）", 100L, row.amountMinor)
            assertEquals(4 * 3600 + 40 * 60 + 25, row.secondOfDay)
            row.id
        }
        compose.onNodeWithTag("month").performClick()
        compose.onNodeWithTag("range_2").performClick()
        compose.onNodeWithText("账单已保存").assertDoesNotExist()
        awaitNode(hasTestTag("bill_$id"))
        compose.onNodeWithTag("bill_$id").performScrollTo()
        captureWindow("entries")
        step("明细流显示同一笔支出及所选日期") {
            awaitNode(hasTestTag("bill_$id"))
            compose.onNodeWithTag("amount_$id", useUnmergedTree = true)
                .assertTextEquals("-¥1.00").assertIsDisplayed()
            compose.onNodeWithTag("detail_$id", useUnmergedTree = true)
                .assert(hasText(chosen.toString(), substring = true).not()).assertIsDisplayed()
            compose.onNodeWithTag("day_${chosen.toEpochDay()}").assertTextEquals(chosen.toString())
        }
        return id
    }

    private fun reopen(id: Long) {
        step("重新编辑同一笔账单并核对日期") {
            compose.onNodeWithTag("bill_$id").performScrollTo().performTouchInput { longClick() }
            val edit = compose.onNodeWithTag("edit_selected").assertContentDescriptionEquals("编辑账单")
            val center = edit.fetchSemanticsNode().boundsInRoot.center
            val covers = compose.onAllNodes(hasTestTag("message_host") or hasTestTag("add_entry"))
                .fetchSemanticsNodes().any { it.boundsInRoot.contains(center) }
            assertEquals("提示或悬浮按钮挡住编辑操作", false, covers)
            edit.performClick()
            compose.onNodeWithText("编辑账单").assertIsDisplayed()
            date.assertTextContains(chosen.toString())
            compose.onNodeWithTag("transaction_time").assertTextContains("04:40:25")
            compose.onNodeWithTag("calculator_expression").assertDoesNotExist()
            compose.onNodeWithTag("category_path").assertTextContains("分类：交通")
        }
        step("重新打开计算器保留原金额") {
            compose.onNodeWithTag("transaction_amount").performClick()
            compose.onNodeWithTag("calculator_expression").assertTextContains("1.00")
        }
    }

    private fun setTime() {
        compose.onNodeWithTag("transaction_time").performClick()
        listOf("04", "40", "25").forEachIndexed { i, value ->
            compose.onNodeWithTag("time_$i").performTextReplacement(value)
        }
        compose.onNodeWithTag("time_confirm").performClick()
        compose.onNodeWithTag("transaction_time").assertTextContains("04:40:25")
    }

    @Test fun rapidRepeatSaveWritesExactlyOneRow() {
        openTransactionForm()
        compose.onNodeWithTag("transaction_amount").performClick()
        compose.onNodeWithTag("calculator_key_5").performClick()
        compose.onNodeWithText("完成").performClick()
        compose.onNodeWithText("购物").performClick()
        compose.onNodeWithTag("category_path").assertTextContains("分类：购物")
        val before = readRows().map { it.id }.toSet()
        val save = compose.onNodeWithTag("transaction_save").assertIsEnabled()
        // 同一帧连续触发两次保存事件，第二次不会误点返回后同一坐标的导航。
        val action = checkNotNull(save.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsActions.OnClick].action)
        compose.runOnIdle { action(); action() }
        awaitNode(hasTestTag("entries_title"))
        // 回放来自已完成页面的迟到事件，验证成功后不会重新开放提交。
        compose.runOnIdle { action() }
        compose.waitForIdle()
        val added = readRows().filterNot { it.id in before }
        assertEquals(1, added.size)
        assertEquals(500L, added.single().amountMinor)
    }

    @Test fun timeCancelRecreateAndAccountDoNotReopenCalculator() {
        openTransactionForm()
        val before = readRows()
        setTime()
        compose.onNodeWithTag("transaction_time").performClick()
        compose.onNodeWithTag("time_2").performTextReplacement("60")
        compose.onNodeWithTag("time_confirm").assertIsNotEnabled()
        compose.onNodeWithTag("time_cancel").performClick()
        compose.activityRule.scenario.recreate()
        compose.onNodeWithTag("transaction_time").assertTextContains("04:40:25")
        compose.onNodeWithTag("source").performClick()
        compose.onNodeWithTag("calculator_expression").assertDoesNotExist()
        androidx.test.espresso.Espresso.pressBack()
        compose.onNodeWithTag("transaction_cancel").performClick()
        assertEquals(before, readRows())
    }

    private fun readRows(): List<TransactionEntity> {
        val db = Room.databaseBuilder(compose.activity.applicationContext, MoneyBookDatabase::class.java, "moneybook.db")
            .addMigrations(MoneyBookDatabase.MIGRATION_1_2, MoneyBookDatabase.MIGRATION_2_3, MoneyBookDatabase.MIGRATION_3_4, MoneyBookDatabase.MIGRATION_4_5, MoneyBookDatabase.MIGRATION_5_6).build()
        return try {
            runBlocking {
                val ledger = checkNotNull(db.ledgerDao().firstActive())
                db.transactionDao().observeByLedger(ledger.id).first()
            }
        } finally {
            db.close()
        }
    }

    private fun awaitNode(matcher: SemanticsMatcher) {
        compose.waitUntil(timeoutMillis = 12_000) {
            compose.onAllNodes(matcher).fetchSemanticsNodes().size == 1
        }
    }

    private fun <T> step(label: String, action: () -> T): T {
        Log.d("MoneyBookDateTest", "检查：$label")
        try {
            return action()
        } catch (error: AssertionError) {
            throw AssertionError("断言失败：$label", error)
        } catch (error: Exception) {
            throw AssertionError("步骤失败：$label", error)
        }
    }

    private fun openTransactionForm() = step("创建账户、核对保存提示并进入记账") {
        compose.onNodeWithText("我的").performClick()
        compose.onNodeWithText("账户管理").performClick()
        compose.onNodeWithText("添加账户").performClick()
        val name = "测试现金${System.nanoTime()}"
        compose.onNodeWithText("账户名称").performTextInput(name)
        compose.onNodeWithText("保存").performClick()
        awaitNode(hasText("账户已保存"))
        compose.onNode(isDialog()).assertDoesNotExist()
        awaitNode(hasText(name))
        val bounds = compose.onNodeWithTag("message_host").fetchSemanticsNode().boundsInRoot
        compose.onNodeWithText("明细").performClick()
        startDateForm()
        compose.onNodeWithText("账户已保存").assertDoesNotExist()
        bounds
    }
}
