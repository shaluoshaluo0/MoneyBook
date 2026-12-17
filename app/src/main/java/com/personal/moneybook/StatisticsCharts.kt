package com.personal.moneybook

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.personal.moneybook.data.*
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.inset

@Composable
internal fun chartColor(c: CategoryEntity) =
    readable(c.colorArgb.takeIf { it in palette } ?: palette[defaults(c.name).second])

// 仅为本图分色，优先保留分类原色，冲突时从交错色相中分配。
@Composable
internal fun chartColors(ranks: List<Rank>): Map<Long,Color> {
    val tones = listOf(Color(0xFFAB9AE9), Color(0xFF9CC7EB), Color(0xFFE6B0D3),
        Color(0xFFBEB1DE), Color(0xFF9CB9D7), Color(0xFFD4A4C3), Color(0xFFB6A6EC))
    val dragon = LocalDragonTheme.current
    val choices = if (dragon) tones else listOf(1,7,3,9,5,0,6,2,8,4,10,11).map { readable(palette[it]) }
    val preferred = if (dragon) ranks.mapIndexed { index, _ -> tones[index % tones.size] }
        else ranks.map { chartColor(it.category) }
    val reserved = preferred.toSet()
    val used = mutableSetOf<Color>()
    var next = 0
    val result = mutableMapOf<Long,Color>()
    ranks.forEachIndexed { i, rank ->
        var color = preferred[i]
        if (color in used) {
            color = choices.firstOrNull { it !in used && it !in reserved } ?: run {
                var extra: Color
                do {
                    val hue = ((next * 137.508) % 360).toFloat().coerceAtMost(359.999f)
                    val lightness = .36f + (next++ / 360 % 23) * .012f
                    extra = if (dragon) Color.hsl(hue,.48f,.74f + (next % 8) * .012f)
                        else readable(Color.hsl(hue,.68f,lightness).toArgb().toLong() and 0xffffffffL)
                } while (next < 100000 && (extra in used || extra in reserved))
                extra
            }
        }
        used.add(color)
        result[rank.category.id] = color
    }
    return result
}

private fun BigDecimal.fraction(total: BigDecimal) =
    if (total.signum() == 0) 0f else (toDouble() / total.toDouble()).toFloat()

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Distribution(ranks: List<Rank>, label: String, code: String, tints: Map<Long,Color> = chartColors(ranks), open: (Long) -> Unit) {
    val total = ranks.sumOf { it.amount }
    val active = ranks.filter { it.amount.signum() > 0 }
    val colors = active.map { tints.getValue(it.category.id) }
    val empty = MaterialTheme.colorScheme.outlineVariant
    val select by rememberUpdatedState(open)
    val sweep = remember(active) { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(sweep) { sweep.animateTo(1f, androidx.compose.animation.core.tween(450)) }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(208.dp).testTag("ring").pointerInput(active) {
            detectTapGestures { point ->
                val offset = point - Offset(size.width / 2f, size.height / 2f)
                if (offset.getDistance() in size.width * .36f..size.width * .5f) {
                    var angle = (atan2(offset.y, offset.x) * 180f / PI.toFloat() + 450f) % 360f
                    for (rank in active) {
                        angle -= rank.amount.fraction(total) * 360
                        if (angle < 0) { select(rank.category.id); break }
                    }
                }
            }
        }) {
            val stroke = size.width * .14f
            drawCircle(empty, (size.width - stroke) / 2, style = Stroke(stroke))
            var start = -90f
            inset(stroke / 2) {
                active.forEachIndexed { i, rank ->
                    val angle = rank.amount.fraction(total) * 360
                    val gap = if (active.size > 1) minOf(.9f,angle * .12f) else 0f
                    drawArc(colors[i], start + gap/2, (angle - gap) * sweep.value, false, style = Stroke(stroke))
                    start += angle
                }
            }
        }
        Column(Modifier.width(132.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(total.display(code), color = if (label.contains("支出")) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary, modifier = Modifier.horizontalScroll(rememberScrollState()), maxLines = 1,
                style = MaterialTheme.typography.titleMedium)
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        active.forEachIndexed { i, rank ->
            Row(Modifier.clickable { open(rank.category.id) }.padding(vertical = 6.dp)) {
                Text("● ", color = colors[i])
                Text("${rank.category.name} ${rank.amount.share(total)}", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
internal fun RankingRow(rank: Rank, total: BigDecimal, code: String, tint: Color, open: (Long) -> Unit) {
    val c = rank.category
    Column(Modifier.fillMaxWidth().testTag("rank_${c.id}").clickable { open(c.id) }.padding(vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CategoryIcon(c,tint)
            Text(c.name, Modifier.weight(1f).padding(horizontal = 8.dp))
            Column(Modifier.weight(1.4f), horizontalAlignment = Alignment.End) {
                Text(rank.amount.display(code), color = if (c.kind == "expense") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                Text(rank.amount.share(total), color = tint, style = MaterialTheme.typography.labelMedium)
            }
            Text("  ›")
        }
        LinearProgressIndicator(progress = { rank.amount.fraction(total) },
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp), color = tint, drawStopIndicator = {})
    }
}

@Composable
internal fun AmountBars(data: List<Bar>, code: String, unit: String, single: Color? = null) {
    if (data.isEmpty()) return
    val growth = remember(data) { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(growth) { growth.animateTo(1f, androidx.compose.animation.core.tween(420)) }
    val first = single ?: readable(0xFF16834A)
    val second = readable(0xFFD92F3E)
    val max = data.maxOf { maxOf(it.first, it.second ?: BigDecimal.ZERO) }
    val step = if (max.signum() == 0) BigDecimal.TEN.pow(MoneyAmount.scale(code))
        else max.divide(4.toBigDecimal(), 0, RoundingMode.CEILING)
    val ceiling = step * 4.toBigDecimal()
    var selected by remember(data) { mutableStateOf<Bar?>(null) }
    val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val height = 158.dp * scale
    val axis = MaterialTheme.colorScheme.outline
    if (single == null) Row {
        Text("■ 收入    ", color = first)
        Text("■ 支出", color = second)
    }
    Row(Modifier.fillMaxWidth().testTag("bars").padding(top = 12.dp)) {
        Column(Modifier.height(height + 20.dp * scale), verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.End) {
            for (i in 4 downTo 0) {
                val value = (step * i.toBigDecimal()).movePointLeft(MoneyAmount.scale(code)).stripTrailingZeros()
                Text(if (value.toPlainString().length <= 8) value.toPlainString()
                    else value.round(java.math.MathContext(4)).toEngineeringString(),
                    style = MaterialTheme.typography.labelSmall)
            }
        }
        BoxWithConstraints(Modifier.weight(1f).padding(start = 6.dp, top = 10.dp * scale)) {
            val width = maxOf(maxWidth / data.size, (when (unit) { "年" -> 52.dp; "月" -> 20.dp; else -> 8.dp }) * scale)
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                data.forEach { bar ->
                    Column(Modifier.width(width).testTag("bar_${bar.period}").clickable { selected = bar },
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Canvas(Modifier.fillMaxWidth().height(height)) {
                            val w = size.width
                            val h = size.height
                            for (i in 0..4) drawLine(axis.copy(alpha = if (i == 4) 1f else .24f),
                                Offset(0f,h*i/4), Offset(w,h*i/4))
                            if (bar == data.first()) drawLine(axis, Offset.Zero, Offset(0f,h))
                            fun column(amount: BigDecimal, x: Float, color: Color) {
                                val high = h * amount.fraction(ceiling) * growth.value
                                drawRect(color, Offset(w*x,h-high), Size(w * (if (single == null) .34f else .56f),high))
                            }
                            column(bar.first, if (single == null) .12f else .22f, first)
                            bar.second?.let { column(it,.54f,second) }
                        }
                        if (unit != "日" || bar.period == 1 || bar.period % 5 == 0) {
                            Text(bar.period.toString(), Modifier.wrapContentWidth(unbounded = true),
                                style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
    selected?.let {
        Text("${it.period}$unit  " + (if (single == null) "收入 " else "") + it.first.display(code) +
            (it.second?.let { amount -> "  支出 " + amount.display(code) } ?: ""), Modifier.testTag("bar_hint"))
    } ?: Text("点击柱子查看金额（$unit）", style = MaterialTheme.typography.labelSmall)
}
