package com.personal.moneybook

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MoneyBookApp() }
    }
}

private enum class Tab(val title: String) { Entries("明细"), Statistics("统计"), Add("记账"), Accounts("账户"), Mine("我的") }

@Composable
private fun MoneyBookApp() {
    var selected by remember { mutableStateOf(Tab.Entries) }
    MaterialTheme {
        Scaffold(bottomBar = {
            NavigationBar {
                Tab.entries.forEach { tab ->
                    NavigationBarItem(selected == tab, onClick = { selected = tab },
                        icon = { Text(when (tab) { Tab.Entries -> "▤"; Tab.Statistics -> "◔"; Tab.Add -> "+"; Tab.Accounts -> "▣"; Tab.Mine -> "☺" }) },
                        label = { Text(tab.title) })
                }
            }
        }) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text("随心记账", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(12.dp))
                Text(when (selected) {
                    Tab.Entries -> "还没有账单，点击「记账」开始记录"
                    Tab.Statistics -> "统计页面将在后续阶段完善"
                    Tab.Add -> "记账功能将在第二阶段完善"
                    Tab.Accounts -> "账户管理将在第二阶段完善"
                    Tab.Mine -> "本地记账 · 无需登录"
                }, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}
