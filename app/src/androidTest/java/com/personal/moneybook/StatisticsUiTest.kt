package com.personal.moneybook

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.personal.moneybook.data.*
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import org.junit.*

class StatisticsUiTest {
    @get:Rule val rule = createComposeRule()
    private val today = LocalDate.of(2026,12,13)
    private val cash = AccountBalance(1,1,"现金","CNY",0,0)
    private val meal = TransactionRow(1,"expense",2800,"CNY",1,3,today.toEpochDay(),"午餐","现金","午饭",43200)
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

    @Test fun newlyInitializedLedger() {
        val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(app,MoneyBookDatabase::class.java).build()
        try {
            kotlinx.coroutines.runBlocking {
                val repo = LedgerRepository(db)
                val ledger = repo.initialize()
                state = DashboardState(ledger,repo.observeBalances(ledger).first(),repo.observeCategories().first(),
                    repo.observeTransactions(ledger).first(),false)
            }
            Assert.assertTrue(state.accounts.isEmpty() && state.transactions.isEmpty())
            launchPage()
            for (label in listOf("收入","支出","结余")) tag("sum_$label").assertTextEquals("0.00")
            shot("B10")
            scroll("ring")
            shot("B11")
        } finally { db.close() }
    }

    @Test fun filterReplayCounts() {
        val starts = mutableListOf<String>()
        rule.setContent {
            CompositionLocalProvider(LocalChartStart provides { starts.add(it); Unit }) {
                MaterialTheme { StatisticsPage(state,today) {} }
            }
        }
        fun verify(bars: Int, rings: Int) {
            ready()
            scroll("ring")
            rule.runOnIdle {
                Assert.assertEquals(bars, starts.count { it == "bars" })
                Assert.assertEquals(rings, starts.count { it == "ring" })
            }
            tag("stats").performScrollToIndex(0)
        }
        verify(1,1)
        rule.onNodeWithContentDescription("上个月").performClick()
        verify(2,2)
        click("select_年度")
        verify(3,3)
        rule.onNodeWithContentDescription("上一年").performClick()
        verify(4,4)
        click("统计账户")
        click("option_2")
        verify(5,5)
        click("统计币种")
        click("option_0")
        verify(6,6)
        click("select_自定义")
        verify(6,7)
    }

    @Test fun modesAndFilters() {
        launchPage()
        tag("sum_支出").assertTextEquals("58.00")
        shot("S01")
        click("choose_period")
        tag("year_wheel").performScrollToIndex(2024)
        tag("month_wheel").performScrollToIndex(6001)
        rule.waitForIdle()
        rule.onNodeWithText("2月").assertIsSelected()
        rule.onNodeWithText("确定").assertIsEnabled().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        ready()
        tag("choose_period").assertTextEquals("2025年2月")
        tag("sum_支出").assertTextEquals("0.00")
        shot("S11")
        scroll("ring")
        shot("S14")
        tag("stats").performScrollToIndex(0)
        click("select_年度")
        shot("S02")
        click("choose_period")
        tag("month_wheel").assertDoesNotExist()
        tag("year_wheel").performScrollToIndex(2023)
        rule.waitForIdle()
        rule.onNodeWithText("确定").performClick()
        ready()
        tag("choose_period").assertTextEquals("2024年")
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
    @Test fun drillDownAndReturn() {
        launchPage()
        click("bar_13")
        tag("bar_hint").assertTextContains("58.00",substring = true)
        shot("S09")
        scroll("rank_5")
        shot("S12")
        click("rank_1")
        shot("S04")
        scroll("rank_3")
        click("rank_3")
        rule.waitUntil(10000) { rule.onAllNodesWithTag("amount_1").fetchSemanticsNodes().isNotEmpty() }
        tag("amount_2").assertDoesNotExist()
        shot("S10")
        click("stat_back")
        tag("rank_3").assertIsDisplayed()
        click("rank_1")
        rule.waitUntil(10000) { rule.onAllNodesWithTag("amount_2").fetchSemanticsNodes().isNotEmpty() }
        tag("amount_1").assertDoesNotExist()
        click("stat_back")
        click("stat_back")
        tag("rank_5").assertIsDisplayed()
        tag("stats").performScrollToIndex(0)
        click("select_年度")
        scroll("ring")
        tag("ring").performTouchInput { click(percentOffset(.93f,.5f)) }
        ready()
        tag("bar_1").assertExists()
        click("bar_12")
        tag("bar_hint").assertTextContains("40.00",substring = true)
        shot("S05")
        scroll("rank_1")
        click("rank_1")
        rule.onNodeWithContentDescription("上一年").performClick()
        ready()
        tag("choose_period").assertTextEquals("2025年")
        rule.onNodeWithText("总支出  0.00").assertExists()
        click("all_bills")
        rule.waitUntil(10000) { rule.onAllNodesWithText("暂无符合条件的账单").fetchSemanticsNodes().isNotEmpty() }
        click("stat_back")
        click("stat_back")
        scroll("choose_period")
        tag("choose_period").assertTextEquals("2026年")
        scroll("rank_3")
        click("rank_3")
        rule.waitUntil(10000) { rule.onAllNodesWithTag("bar_12").fetchSemanticsNodes().isNotEmpty() }
        click("bar_12")
        tag("bar_hint").assertTextContains("28.00",substring = true)
        shot("S07")
        scroll("period_12")
        click("period_12")
        rule.waitUntil(10000) { rule.onAllNodesWithTag("amount_1").fetchSemanticsNodes().isNotEmpty() }
        click("stat_back")
        click("stat_back")
        click("stat_back")
        tag("stats").performScrollToIndex(0)
        click("select_自定义")
        scroll("rank_1")
        click("rank_1")
        shot("S06")
        scroll("rank_3")
        click("rank_3")
        rule.waitUntil(10000) { rule.onAllNodesWithTag("bar_2026").fetchSemanticsNodes().isNotEmpty() }
        shot("S08")
        scroll("period_2026")
        click("period_2026")
        rule.waitUntil(10000) { rule.onAllNodesWithTag("amount_1").fetchSemanticsNodes().isNotEmpty() }
        tag("amount_5").assertDoesNotExist()
    }
}
