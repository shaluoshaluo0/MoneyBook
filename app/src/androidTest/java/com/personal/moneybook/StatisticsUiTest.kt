package com.personal.moneybook

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.personal.moneybook.data.*
import java.time.LocalDate
import org.junit.*

class StatisticsUiTest {
    @get:Rule val rule = createComposeRule()
    private val today = LocalDate.of(2026,12,13)
    private val cash = AccountBalance(1,1,"现金","CNY",0,0)
    private val meal = TransactionRow(1,"expense",2800,"CNY",1,null,3,today.toEpochDay(),"午餐","现金",null,"午饭",43200)
    private var state by mutableStateOf(DashboardState(1,listOf(cash,cash.copy(id=2,name="外币卡",currencyCode="USD")),
        listOf(CategoryEntity(1,"餐饮","expense"),CategoryEntity(2,"购物","expense"),
            CategoryEntity(3,"午饭","expense",1),CategoryEntity(4,"工资","income"),
            CategoryEntity(5,"交通","expense"),CategoryEntity(6,"早餐","expense",1)),
        listOf(meal,meal.copy(id=2,categoryId=1,amountMinor=1200),meal.copy(id=3,categoryId=2,amountMinor=1800),
            meal.copy(id=4,kind="income",categoryId=4,amountMinor=30000),
            meal.copy(id=5,currencyCode="USD",accountId=2,accountName="外币卡",amountMinor=900)),false))
    private fun tag(s: String) = rule.onNodeWithTag(s)
    private fun ready() {
        rule.waitUntil(10000) { rule.onAllNodesWithTag("stats").fetchSemanticsNodes().isNotEmpty() }
        rule.waitForIdle()
    }
    private fun launchPage() {
        rule.setContent { MaterialTheme(colorScheme = darkColorScheme()) { StatisticsPage(state,today) {} } }
        ready()
    }
    private fun click(s: String) { tag(s).performClick(); ready() }
    private fun scroll(s: String) { tag("stats").performScrollToNode(hasTestTag(s)); rule.waitForIdle() }
    private fun shot(s: String) { rule.waitForIdle(); captureWindow(s) }

    @Test fun modesAndFilters() {
        launchPage()
        tag("sum_支出").assertTextEquals("58.00")
        shot("S01")
        click("choose_period")
        tag("year_input").performTextReplacement("2025")
        rule.onNodeWithText("2月").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        rule.onNodeWithText("2月").assertIsSelected()
        rule.onNodeWithText("确定").assertIsEnabled().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        ready()
        tag("choose_period").assertTextEquals("2025年2月")
        tag("sum_支出").assertTextEquals("0.00")
        shot("S11")
        click("select_年度")
        shot("S02")
        click("select_自定义")
        tag("bars").assertDoesNotExist()
        shot("S03")
        click("start")
        rule.onNodeWithText("确定").assertIsEnabled().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        ready()
        click("统计账户")
        click("option_2")
        tag("sum_支出").assertTextEquals("9.00")
        shot("S13")
        click("统计币种")
        click("option_0")
        tag("sum_支出").assertTextEquals("58.00")
        scroll("select_收入")
        click("select_收入")
        scroll("rank_4")
        rule.runOnIdle { state = state.copy(transactions=emptyList()) }
        ready()
        tag("stats").performScrollToIndex(0)
        tag("sum_收入").assertTextEquals("0.00")
    }
}
