package com.personal.moneybook

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import kotlin.math.abs
import kotlinx.coroutines.launch

@Composable
internal fun PeriodPill(label: String, tag: String, monthly: Boolean, prev: Boolean, next: Boolean,
                        move: (Long) -> Unit, open: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val unit = if (monthly) "个月" else "一年"
    Surface(Modifier.padding(start = 12.dp).widthIn(max = 244.dp).fillMaxWidth(),
        shape = RoundedCornerShape(50), color = colors.surface.copy(alpha = .85f),
        border = BorderStroke(1.dp, colors.primary.copy(alpha = .23f))) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton({ move(-1) }, enabled = prev, colors = IconButtonDefaults.iconButtonColors(contentColor = colors.primary)) {
                Icon(Icons.Default.ChevronLeft, "上$unit")
            }
            Box(Modifier.weight(1f).heightIn(min = 48.dp).testTag(tag).clickable(onClick = open),
                contentAlignment = Alignment.Center) {
                FittedText(label, Modifier, 23, colors.onSurface, TextAlign.Center)
            }
            IconButton({ move(1) }, enabled = next, colors = IconButtonDefaults.iconButtonColors(contentColor = colors.primary)) {
                Icon(Icons.Default.ChevronRight, "下$unit")
            }
        }
    }
}

// 上下内边距各两行，吸附后偏移量为零的条目正好在中央。
private fun LazyListState.centerIndex() =
    layoutInfo.visibleItemsInfo.minByOrNull { abs(it.offset) }?.index ?: firstVisibleItemIndex

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RowScope.DateWheel(state: LazyListState, year: Boolean) {
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val center by remember(state) { derivedStateOf { state.centerIndex() } }
    val shape = RoundedCornerShape(14.dp)
    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxWidth().height(46.dp).background(colors.primaryContainer.copy(alpha = .68f), shape))
        LazyColumn(Modifier.fillMaxWidth().height(230.dp).testTag(if (year) "year_wheel" else "month_wheel"),
            state = state, contentPadding = PaddingValues(vertical = 92.dp),
            flingBehavior = rememberSnapFlingBehavior(lazyListState = state)) {
            items(if (year) 9999 else 12012) { index ->
                val picked = index == center
                val text = if (year) "${index+1}年" else "${index%12+1}月"
                Box(Modifier.fillMaxWidth().height(46.dp).semantics { selected = picked }
                    .clickable { scope.launch { state.animateScrollToItem(index) } },
                    contentAlignment = Alignment.Center) {
                    Text(text, fontSize = if (picked) 21.sp else 17.sp,
                        fontWeight = if (picked) FontWeight.Bold else FontWeight.Normal,
                        color = if (picked) colors.onPrimaryContainer else colors.onSurface.copy(
                            alpha = if (abs(index-center) == 1) .68f else .36f))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PeriodPicker(day: LocalDate, monthly: Boolean, close: () -> Unit, showCurrent: Boolean = false, accept: (LocalDate) -> Unit) {
    val years = rememberLazyListState(day.year - 1)
    val months = rememberLazyListState(6000 + day.monthValue - 1)
    ModalBottomSheet(onDismissRequest = close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 16.dp)) {
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(if (monthly) "选择年月" else "选择年份", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    if (showCurrent) TextButton({ accept(LocalDate.now()) }) {
                        Text(if (monthly) "本月" else "本年")
                    }
                }
                Row(Modifier.padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DateWheel(years, true)
                    if (monthly) DateWheel(months, false)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(close, Modifier.weight(1f).heightIn(min = 48.dp)) { Text("取消") }
                Button({
                    accept(LocalDate.of(years.centerIndex()+1, if (monthly) months.centerIndex()%12+1 else 1, 1))
                }, Modifier.weight(1f).heightIn(min = 48.dp), enabled = !years.isScrollInProgress && !months.isScrollInProgress) {
                    Text("确定")
                }
            }
        }
    }
}
