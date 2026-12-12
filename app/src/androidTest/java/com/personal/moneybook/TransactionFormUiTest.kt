package com.personal.moneybook

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performScrollTo
import java.time.LocalDate
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TransactionFormUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun amountBodyAndCalculatorIconOpenCalculatorAndReturnExactResult() {
        openTransactionForm()
        compose.onNodeWithTag("transaction_amount").performClick()
        compose.onNodeWithTag("calculator_clear").assertIsDisplayed()
        listOf("5", "0").forEach { compose.onNodeWithTag("calculator_key_$it").performClick() }
        compose.onNodeWithText("完成").performClick()
        compose.onNodeWithTag("transaction_amount").assertTextContains("50.00")

        compose.onNodeWithTag("calculator_button").performClick()
        compose.onNodeWithTag("calculator_expression").assertTextContains("50.00")
        compose.onNodeWithTag("calculator_clear").performClick()
        listOf("1", "0", "÷", "2").forEach { compose.onNodeWithTag("calculator_key_$it").performClick() }
        compose.onNodeWithText("完成").performClick()
        compose.onNodeWithTag("transaction_amount").assertTextContains("5.00")

        compose.onNodeWithTag("calculator_button").performClick()
        compose.onNodeWithTag("calculator_clear").performClick()
        listOf("1", "0", "+", "5", "×", "2").forEach { compose.onNodeWithTag("calculator_key_$it").performClick() }
        compose.onNodeWithTag("calculator_equals").performClick()
        compose.onNodeWithTag("calculator_expression").assertTextContains("20.00")
        compose.onNodeWithText("完成").performClick()
        compose.onNodeWithTag("transaction_amount").assertTextContains("20.00")

        compose.onNodeWithTag("transaction_amount").performClick()
        compose.onNodeWithTag("calculator_clear").performClick()
        listOf("0", ".", "1").forEach { compose.onNodeWithTag("calculator_key_$it").performClick() }
        compose.onNodeWithTag("calculator_cancel").performClick()
        compose.onNodeWithTag("transaction_amount").assertTextContains("20.00")

        compose.onNodeWithTag("transaction_amount").performClick()
        compose.onNodeWithTag("calculator_key_÷").performClick()
        compose.onNodeWithTag("calculator_key_0").performClick()
        compose.onNodeWithText("不能除以 0").assertIsDisplayed()
        compose.onNodeWithText("完成").assertIsNotEnabled()
        compose.onNodeWithTag("calculator_backspace").performClick()
        compose.onNodeWithTag("calculator_key_2").performClick()
        compose.onNodeWithText("完成").performClick()
        compose.onNodeWithTag("transaction_amount").assertTextContains("10.00")
    }

    @Test fun dateBodyAndArrowOpenPickerAndConfirmedDateIsSaved() {
        openTransactionForm()
        compose.onNodeWithTag("calculator_button").performClick()
        compose.onNodeWithTag("calculator_clear").performClick()
        listOf("1", ".", "0", "0").forEach { compose.onNodeWithTag("calculator_key_$it").performClick() }
        compose.onNodeWithText("完成").performClick()
        val today = LocalDate.now()
        val chosen = today.withDayOfMonth(if (today.dayOfMonth == 15) 16 else 15)
        // Material 3 日期格使用完整日期的无障碍描述，数字文本不单独暴露。
        val day = compose.onNode(hasClickAction() and
            hasContentDescription(chosen.dayOfMonth.toString(), substring = true))
        val date = compose.onNodeWithTag("transaction_date")
        date.performScrollTo().performClick()
        compose.onNodeWithText("确定").assertIsDisplayed()
        day.assertIsDisplayed().performClick()
        compose.onNodeWithTag("date_cancel").performClick()
        date.assertTextContains(today.toString())

        compose.onNodeWithTag("date_picker_button").performClick()
        day.assertIsDisplayed().performClick()
        compose.onNodeWithText("确定").performClick()
        date.assertTextContains(chosen.toString())
        compose.onNodeWithText("保存").performScrollTo().performClick()
        waitForText("账单已保存")
        compose.onNodeWithText("账单已保存").assertIsDisplayed()
        compose.onNodeWithText("CNY 1.00", substring = true).assertIsDisplayed()
        compose.onNodeWithText(chosen.toString(), substring = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("编辑账单").performClick()
        date.assertTextContains(chosen.toString())
        compose.onNodeWithTag("transaction_amount").performClick()
        compose.onNodeWithTag("calculator_expression").assertTextContains("1.00")
    }

    private fun waitForText(text: String) {
        compose.waitUntil(timeoutMillis = 12_000) {
            compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun openTransactionForm() {
        compose.onNodeWithText("我的").performClick()
        compose.onNodeWithText("账户管理").performClick()
        compose.onNodeWithText("添加账户").performClick()
        val name = "测试现金${System.nanoTime()}"
        compose.onNodeWithText("账户名称").performTextInput(name)
        compose.onNodeWithText("保存").performClick()
        waitForText(name)
        compose.onNodeWithText("明细").performClick()
        compose.onNodeWithContentDescription("记一笔").performClick()
    }
}

