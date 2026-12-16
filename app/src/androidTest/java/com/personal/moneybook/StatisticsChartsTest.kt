package com.personal.moneybook

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.personal.moneybook.data.*
import org.junit.*

class StatisticsChartsTest {
    @get:Rule val rule = createComposeRule()
    @Test fun duplicateColors() {
        val ranks = (1L..24L).map { Rank(CategoryEntity(it,"分类"+it,"expense"),it.toBigDecimal()) }
        rule.setContent {
            val colors = chartColors(ranks)
            Assert.assertEquals(24,colors.values.toSet().size)
        }
    }

    @Test fun sectorsAndBars() {
        var opened = 0L
        val rank = Rank(CategoryEntity(1,"交通","expense"),120.toBigDecimal())
        rule.setContent {
            Column {
                Distribution(listOf(rank),"支出","CNY") { opened = it }
                AmountBars(listOf(Bar(1,rank.amount,0.toBigDecimal())),"CNY","日")
            }
        }
        rule.onNodeWithTag("ring").performTouchInput { click(percentOffset(.93f,.5f)) }
        rule.runOnIdle { Assert.assertEquals(1L,opened) }
        rule.onNodeWithTag("bar_1").performClick()
        rule.onNodeWithTag("bar_hint").assertTextContains("收入 1.20  支出 0.00", substring = true)
    }
}
