package com.personal.moneybook

import androidx.compose.foundation.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.take
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp

// 页面持有一次入场机会。列表项只持有本次绘制的进度，不把动画协程留在屏幕外。
internal class ChartEntrance(val list: LazyListState? = null, val key: String = "") {
    var started = false
        private set

    fun begin() { started = true }
}

internal val LocalChartStart = staticCompositionLocalOf<(String) -> Unit> { {} }

@Composable
internal fun chartProgress(entrance: ChartEntrance, type: String, duration: Int): State<Float> {
    val progress = remember(entrance) { Animatable(if (entrance.started) 1f else 0f) }
    val notify by rememberUpdatedState(LocalChartStart.current)
    LaunchedEffect(entrance) {
        if (entrance.started) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        // 预取不消耗入场机会。即使列表保留离屏项，第一次滑出也会结束动画。
        snapshotFlow {
            entrance.list?.layoutInfo?.visibleItemsInfo?.any { it.key == entrance.key } ?: true
        }.dropWhile { !it }.take(2).collectLatest { visible ->
            if (visible && !entrance.started) {
                entrance.begin()
                notify(type)
                progress.animateTo(1f, tween(duration))
            } else {
                progress.snapTo(1f)
            }
        }
    }
    return progress.asState()
}

// 仅为本图分色，优先保留分类原色，冲突时从交错色相中分配。
@Composable
internal fun chartColors(ranks: List<Rank>): Map<Long,Color> {
    val dragon = LocalDragonTheme.current
    val surface = MaterialTheme.colorScheme.surface
    return remember(ranks, dragon, surface) { rankColors(ranks, dragon, surface) }
}

private fun rankColors(ranks: List<Rank>, dragon: Boolean, surface: Color): Map<Long, Color> {
    fun readable(argb: Long) = readableOn(argb, surface)
    val tones = listOf(Color(0xFF926BDD), Color(0xFF72B7EB), Color(0xFFF69EBE),
        Color(0xFFF5C079), Color(0xFF78CAAA), Color(0xFFC390C2), Color(0xFF8396E7))
    val choices = if (dragon) tones else listOf(1,7,3,9,5,0,6,2,8,4,10,11).map { readable(palette[it]) }
    val preferred = if (dragon) ranks.mapIndexed { index, _ -> tones[index % tones.size] }
        else ranks.map { (category) ->
            readable(category.colorArgb.takeIf { it in palette } ?: palette[defaults(category.name).second])
        }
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
internal fun Distribution(ranks: List<Rank>, label: String, code: String, tints: Map<Long,Color> = chartColors(ranks),
    entrance: ChartEntrance = remember { ChartEntrance() }, open: (Long) -> Unit) {
    val total = remember(ranks) { ranks.sumOf { it.amount } }
    val active = remember(ranks) { ranks.filter { it.amount.signum() > 0 } }
    val colors = remember(active, tints) { active.map { tints.getValue(it.category.id) } }
    val angles = remember(active, total) { active.map { it.amount.fraction(total) * 360 } }
    val empty = MaterialTheme.colorScheme.outlineVariant
    val select by rememberUpdatedState(open)
    val sweep = chartProgress(entrance, "ring", 450)
    val ring: @Composable () -> Unit = {
        Box(Modifier.size(122.dp), contentAlignment = Alignment.Center) {
            Spacer(Modifier.fillMaxSize().testTag("ring").pointerInput(active) {
                detectTapGestures { point ->
                    val offset = point - Offset(size.width / 2f, size.height / 2f)
                    if (offset.getDistance() in size.width * .36f..size.width * .5f) {
                        var angle = (atan2(offset.y, offset.x) * 180f / PI.toFloat() + 450f) % 360f
                        for ((index, rank) in active.withIndex()) {
                            angle -= angles[index]
                            if (angle < 0) { select(rank.category.id); break }
                        }
                    }
                }
            }.drawWithCache {
                val stroke = size.width * .12f
                val outline = Stroke(stroke)
                var start = -90f
                val arcs = angles.map { angle ->
                    val gap = if (angles.size > 1) minOf(.9f, angle * .12f) else 0f
                    val arc = (start + gap / 2) to (angle - gap)
                    start += angle
                    arc
                }
                onDrawBehind {
                    drawCircle(empty, (size.width - stroke) / 2, style = outline)
                    inset(stroke / 2) {
                        arcs.forEachIndexed { i, (angle, span) ->
                            drawArc(colors[i], angle, span * sweep.value, false, style = outline)
                        }
                    }
                }
            })
            Column(Modifier.width(83.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FittedAmount(moneyLabel(total.display(code), code), Modifier, 15, MaterialTheme.colorScheme.onSurface)
            }
        }
    }
    val legend: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth()) {
            if (active.isEmpty()) Text("暂无记录", style = MaterialTheme.typography.bodySmall)
            active.take(4).forEachIndexed { i, rank ->
                Row(Modifier.fillMaxWidth().heightIn(min = 34.dp).clickable { open(rank.category.id) },
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).background(colors[i], RoundedCornerShape(4.dp)))
                    Text(rank.category.name, Modifier.weight(1f).padding(start = 6.dp),
                        style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Box(Modifier.weight(1.25f)) {
                        FittedAmount(moneyLabel(rank.amount.display(code), code), Modifier, 12,
                            MaterialTheme.colorScheme.onSurface, TextAlign.End)
                    }
                    Text(rank.amount.share(total), Modifier.padding(start = 8.dp),
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth < 300.dp || LocalDensity.current.fontScale > 1.18f) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) { ring(); legend() }
        } else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            ring()
            Box(Modifier.weight(1f)) { legend() }
        }
    }
}

@Composable
internal fun RankingRow(rank: Rank, total: BigDecimal, code: String, tint: Color, position: Int, open: (Long) -> Unit) {
    val fraction = remember(rank.amount, total) { rank.amount.fraction(total) }
    val c = rank.category
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().background(colors.surface, RoundedCornerShape(17.dp)).testTag("rank_${c.id}")
        .clickable { open(c.id) }.padding(horizontal = 13.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(position.toString().padStart(2, '0'), color = if (position <= 3) colors.primary else colors.onSurfaceVariant,
            fontWeight = FontWeight.Bold, fontSize = 14.sp)
        CategoryBadge(c, 36.dp)
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(c.name, Modifier.weight(1f), fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                Box(Modifier.weight(1.15f)) {
                    FittedAmount(moneyLabel(rank.amount.display(code), code), Modifier, 15, colors.onSurface, TextAlign.End)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                LinearProgressIndicator(progress = { fraction },
                    modifier = Modifier.weight(1f).height(5.dp), color = tint, trackColor = colors.surfaceContainer,
                    drawStopIndicator = {})
                Text(rank.amount.share(total), Modifier.padding(start = 10.dp), color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium)
            }
        }
        Text("›", color = colors.onSurfaceVariant, fontSize = 20.sp)
    }
}

@Composable
internal fun AmountBars(data: List<Bar>, code: String, unit: String, single: Color? = null,
    entrance: ChartEntrance = remember { ChartEntrance() }) {
    if (data.isEmpty()) return
    val growth = chartProgress(entrance, "bars", 420)
    val first = single ?: if (LocalDragonTheme.current) Color(0xFF34AC87) else IncomeGreen
    val second = if (LocalDragonTheme.current) Color(0xFFF46682) else MaterialTheme.colorScheme.error
    val max = data.maxOf { maxOf(it.first, it.second ?: BigDecimal.ZERO) }
    val step = if (max.signum() == 0) BigDecimal.TEN.pow(MoneyAmount.scale(code))
        else max.divide(4.toBigDecimal(), 0, RoundingMode.CEILING)
    val ceiling = step * 4.toBigDecimal()
    var selected by remember(data) { mutableStateOf<Bar?>(null) }
    val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val height = 116.dp * scale
    val axis = MaterialTheme.colorScheme.outline
    if (single == null) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("收支趋势", Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text("● ", color = first, fontSize = 12.sp)
        Text("收入    ", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        Text("● ", color = second, fontSize = 12.sp)
        Text("支出", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
    }
    Row(Modifier.fillMaxWidth().testTag("bars").padding(top = 6.dp)) {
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
                        Spacer(Modifier.fillMaxWidth().height(height).drawWithCache {
                            val w = size.width
                            val h = size.height
                            val grid = axis.copy(alpha = .24f)
                            val lines = (0..4).map { i -> Offset(0f, h*i/4) to Offset(w, h*i/4) }
                            val radius = androidx.compose.ui.geometry.CornerRadius(1.5.dp.toPx())
                            val barWidth = w * (if (single == null) .36f else .56f)
                            val left = w * (if (single == null) .12f else .22f)
                            val right = w * .54f
                            val firstHeight = h * bar.first.fraction(ceiling)
                            val secondHeight = h * (bar.second?.fraction(ceiling) ?: 0f)
                            onDrawBehind {
                                lines.forEachIndexed { i, (from, to) ->
                                    drawLine(if (i == 4) axis else grid, from, to)
                                }
                                val a = firstHeight * growth.value
                                val b = secondHeight * growth.value
                                if (a > 0f) drawRoundRect(first, Offset(left,h-a), Size(barWidth,a), radius)
                                if (b > 0f) drawRoundRect(second, Offset(right,h-b), Size(barWidth,b), radius)
                            }
                        })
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
