package com.personal.moneybook

import androidx.compose.ui.test.assertIsDisplayed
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
        compose.onNodeWithTag("calculator_clear").performClick()
        listOf("1", "0", "÷", "2").forEach { compose.onNodeWithTag("calculator_key_$it").performClick() }
        compose.onNodeWithText("完成").performClick()
        compose.onNodeWithTag("transaction_amount").assertTextContains("5.00")

        compose.onNodeWithTag("calculator_button").performClick()
        compose.onNodeWithTag("calculator_clear").performClick()
        listOf("1", "0", "+", "5", "×", "2").forEach { compose.onNodeWithTag("calculator_key_$it").performClick() }
        compose.onNodeWithText("完成").performClick()
        compose.onNodeWithTag("transaction_amount").assertTextContains("20.00")

        compose.onNodeWithTag("transaction_amount").performClick()
        compose.onNodeWithTag("calculator_clear").performClick()
        listOf("0", ".", "1").forEach { compose.onNodeWithTag("calculator_key_$it").performClick() }
        compose.onNodeWithText("取消").performClick()
        compose.onNodeWithTag("transaction_amount").assertTextContains("20.00")
    }

    @Test fun dateBodyAndArrowOpenPickerAndConfirmedDateIsSaved() {
        openTransactionForm()
        compose.onNodeWithTag("calculator_button").performClick()
        compose.onNodeWithTag("calculator_clear").performClick()
        listOf("1", ".", "0", "0").forEach { compose.onNodeWithTag("calculator_key_$it").performClick() }
        compose.onNodeWithText("完成").performClick()
        compose.onNodeWithTag("transaction_date").performClick()
        compose.onNodeWithText("确定").assertIsDisplayed()
        compose.onNodeWithText("取消").performClick()

        compose.onNodeWithTag("date_picker_button").performClick()
        compose.onNodeWithText("确定").performClick()
        compose.onNodeWithText("保存").performClick()
        compose.onNodeWithText("账单已保存").assertIsDisplayed()
        compose.onNodeWithText("CNY 1.00", substring = true).assertIsDisplayed()
    }

    private fun openTransactionForm() {
        compose.onNodeWithText("我的").performClick()
        compose.onNodeWithText("账户管理").performClick()
        compose.onNodeWithText("添加账户").performClick()
        compose.onNodeWithText("账户名称").performTextInput("测试现金${System.nanoTime()}")
        compose.onNodeWithText("保存").performClick()
        compose.onNodeWithText("明细").performClick()
        compose.onNodeWithContentDescription("记一笔").performClick()
    }
}

