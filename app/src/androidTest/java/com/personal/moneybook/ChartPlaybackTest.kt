package com.personal.moneybook

import android.os.SystemClock
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.personal.moneybook.data.*
import java.io.File
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

internal val chartDay: LocalDate = LocalDate.of(2026, 6, 30)

internal fun chartFixture(count: Int): DashboardState {
    val labels = listOf("餐饮","交通","购物","居家","医疗","娱乐","旅行","学习","服饰","日用","水果","图书")
    val categories = (1..count).map {
        CategoryEntity(it.toLong(), labels.getOrNull(it - 1) ?: "分类$it", "expense")
    } + CategoryEntity(100,"工资","income")
    val rows = (0 until 30).map { i ->
        TransactionRow(i+1L,"expense",500L+(i*7919)%15000,"CNY",1,
            (i%count)+1L,chartDay.toEpochDay()-i,"合成","现金",null,3600)
    } + TransactionRow(31,"income",15500,"CNY",1,100,chartDay.toEpochDay()-9,"合成","现金",null,3600)
    return DashboardState(1,listOf(AccountBalance(1,1,"现金","CNY",0,0)),categories,rows,false)
}

class ChartPlaybackTest {
    @get:Rule val rule = createComposeRule()
    private val args get() = InstrumentationRegistry.getArguments()
    private val bars = AtomicInteger()
    private val rings = AtomicInteger()
    private var state by mutableStateOf(chartFixture(32))
    private fun mount() {
        rule.setContent {
            CompositionLocalProvider(LocalChartStart provides { type ->
                if (type == "bars") bars.incrementAndGet() else rings.incrementAndGet()
                Unit
            }, LocalDragonTheme provides true) {
                MaterialTheme(colorScheme = bookColors(false)) { StatisticsPage(state,chartDay) {} }
            }
        }
        ready()
    }
    private fun ready() {
        rule.waitUntil(30000) { rule.onAllNodesWithTag("stats").fetchSemanticsNodes().isNotEmpty() }
        rule.waitForIdle()
    }
    private fun at(index: Int) {
        rule.onNodeWithTag("stats").performScrollToIndex(index)
        rule.waitForIdle()
    }
    private fun charts() {
        at(2)
        rule.onNodeWithTag("bars").assertIsDisplayed()
        rule.onNodeWithTag("ring").assertIsDisplayed()
    }

    @Test fun twentyTrips() {
        val start = SystemClock.elapsedRealtime()
        mount()
        charts()
        val first = SystemClock.elapsedRealtime() - start
        val log = StringBuilder("cycle,bars,ring,readyMs\n0,${bars.get()},${rings.get()},$first\n")
        repeat(20) { round ->
            at(36)
            rule.onNodeWithTag("rank_32").assertIsDisplayed()
            rule.onNodeWithTag("bars").assertDoesNotExist()
            rule.onNodeWithTag("ring").assertDoesNotExist()
            val back = SystemClock.elapsedRealtime()
            at(0)
            charts()
            log.append("${round+1},${bars.get()},${rings.get()},${SystemClock.elapsedRealtime()-back}\n")
        }
        args.getString("additionalTestOutputDir")?.let {
            File(it,"charts.csv").apply { parentFile?.mkdirs(); writeText(log.toString()) }
        }
        if (args.getString("chartBaseline") == "31") {
            check(bars.get() > 1 && rings.get() > 1)
        } else {
            assertEquals(1,bars.get())
            assertEquals(1,rings.get())
        }
    }

    @Test fun changesAndBack() {
        mount()
        charts()
        rule.onNodeWithTag("select_收入").performClick()
        rule.waitForIdle()
        assertEquals(1,bars.get())
        assertEquals(2,rings.get())
        rule.onNodeWithTag("select_支出").performClick()
        rule.waitForIdle()
        assertEquals(3,rings.get())
        rule.onNodeWithTag("stats").performScrollToNode(hasTestTag("rank_1"))
        rule.onNodeWithTag("rank_1").performClick()
        ready()
        rule.onNodeWithTag("stats").performScrollToNode(hasTestTag("parent_bills"))
        rule.onNodeWithTag("parent_bills").performClick()
        repeat(2) { rule.onNodeWithTag("stat_back").performClick(); ready() }
        charts()
        val previous = rings.get()
        assertEquals(1,bars.get())
        assertEquals(4,previous)
        rule.runOnIdle {
            state = state.copy(transactions = state.transactions + state.transactions.first().copy(id=60,amountMinor=500))
        }
        ready()
        charts()
        rule.onNodeWithTag("bar_30").performClick()
        rule.onNodeWithTag("bar_hint").assertTextContains("10.00",substring=true)
        charts()
        assertEquals(1,bars.get())
        assertEquals(previous,rings.get())
        at(0)
        rule.onNodeWithTag("select_年度").performClick()
        ready()
        charts()
        assertEquals(2,bars.get())
        assertEquals(previous+1,rings.get())
    }
}
