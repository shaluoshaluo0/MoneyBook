package com.personal.moneybook

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Backspace
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.personal.moneybook.data.MoneyCalculator

@Composable
internal fun CalculatorDialog(initial: String, currency: String, onCancel: () -> Unit, onComplete: (String) -> Unit) {
    var expression by rememberSaveable { mutableStateOf(initial) }
    val calculation = remember(expression, currency) {
        runCatching { MoneyCalculator.amountText(expression, currency) }
    }
    val result: String? = calculation.getOrNull()
    val keys = listOf("7", "8", "9", "÷", "4", "5", "6", "×", "1", "2", "3", "−", ".", "0", "00", "+")
    val colors = MaterialTheme.colorScheme
    Dialog(onDismissRequest = onCancel, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            val keyHeight = ((maxHeight - 432.dp) / 5).coerceIn(48.dp, 64.dp)
            Box(Modifier.matchParentSize().clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null, onClick = onCancel))
            Surface(Modifier.widthIn(max = 520.dp).fillMaxWidth().testTag("calculator_dialog"),
                shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp), color = colors.background) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(44.dp, 4.dp).background(colors.outlineVariant, RoundedCornerShape(2.dp)))
                    Spacer(Modifier.height(9.dp))
                    DragonTrim(38.dp) { Text("金额计算器", fontWeight = FontWeight.Bold, fontSize = 17.sp) }
                    Spacer(Modifier.height(15.dp))
                    Pearl(scales = true) {
                        Row(Modifier.fillMaxWidth().heightIn(min = 116.dp).padding(horizontal = 18.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            if (LocalDragonTheme.current) Image(painterResource(R.drawable.silver_moon), null, Modifier.size(82.dp))
                            Column(Modifier.weight(1f)) {
                                val scroll = rememberScrollState()
                                LaunchedEffect(expression, scroll.maxValue) { scroll.scrollTo(scroll.maxValue) }
                                val lineHeight = with(LocalDensity.current) { 32.sp.toDp() }
                                Text(expression.ifBlank { "0" }.replace('*', '×').replace('/', '÷'),
                                    Modifier.fillMaxWidth().height(lineHeight).testTag("calculator_expression")
                                        .horizontalScroll(scroll), color = colors.onSurfaceVariant,
                                    fontSize = 21.sp, textAlign = TextAlign.End, maxLines = 1, softWrap = false)
                                val incomplete = expression.isEmpty() || expression.last() in "+-*/"
                                val preview = when {
                                    result != null -> moneyLabel(result, currency)
                                    expression.isEmpty() -> moneyLabel("0.00", currency)
                                    incomplete -> "…"
                                    else -> calculation.exceptionOrNull()?.message ?: "金额无效"
                                }
                                Box(Modifier.fillMaxWidth().height(lineHeight * 1.65f), contentAlignment = Alignment.CenterEnd) {
                                    FittedAmount(preview, Modifier.testTag("calculator_preview").height(lineHeight * 1.5f),
                                        if (result == null && !incomplete) 15 else 38,
                                        if (result == null && !incomplete) colors.error else colors.onSurface, TextAlign.End)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    keys.chunked(4).forEach { row ->
                        Row(Modifier.padding(top = 9.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            row.forEachIndexed { index, key ->
                                CalcKey("key_$key", key, Modifier.weight(1f), keyHeight, index == 3) {
                                    val op = when (key) { "÷" -> "/"; "×" -> "*"; "−" -> "-"; else -> key }
                                    expression = if (index == 3) expression.dropLastWhile { it in "+-*/" } + op else expression + op
                                }
                            }
                        }
                    }
                    Row(Modifier.padding(top = 9.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        CalcKey("clear", "清除", Modifier.weight(1f), keyHeight) { expression = "" }
                        CalcKey("backspace", "", Modifier.weight(1f), keyHeight) { expression = expression.dropLast(1) }
                        CalcKey("equals", "=", Modifier.weight(2.1f), keyHeight, true, result != null) {
                            result?.let { expression = it }
                        }
                    }
                    HorizontalDivider(Modifier.padding(vertical = 15.dp), color = colors.outlineVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CalcKey("cancel", "取消", Modifier.weight(1f), 56.dp, action = onCancel)
                        SilverAction("完成", result != null, Modifier.weight(2.3f).height(56.dp).testTag("calculator_done")) {
                            result?.let(onComplete)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalcKey(tag: String, label: String, modifier: Modifier, height: Dp, accent: Boolean = false,
                    enabled: Boolean = true, action: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(onClick = action, modifier = modifier.height(height).testTag("calculator_$tag"), enabled = enabled,
        shape = RoundedCornerShape(18.dp), color = if (accent) colors.primaryContainer else colors.surface,
        contentColor = when {
            !enabled -> colors.primary.copy(alpha = .42f)
            accent -> colors.primary
            else -> colors.onSurface
        }) {
        Box(contentAlignment = Alignment.Center) {
            when {
                label.isEmpty() -> Icon(Icons.Outlined.Backspace, "退格", Modifier.size(22.dp))
                label == "取消" || label == "清除" -> Text(label, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                else -> Text(label, fontSize = if (accent) 29.sp else 24.sp)
            }
        }
    }
}
