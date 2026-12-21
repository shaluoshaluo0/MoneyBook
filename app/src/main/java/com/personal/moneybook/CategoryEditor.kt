package com.personal.moneybook

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.personal.moneybook.data.CategoryEntity
import com.personal.moneybook.data.CategoryKind
import kotlinx.coroutines.launch

internal val palette = listOf(0xFF6750A4, 0xFF2563EB, 0xFF0891B2, 0xFF0D9488, 0xFF16A34A, 0xFF65A30D,
    0xFFB45309, 0xFFEA580C, 0xFFDC2626, 0xFFDB2777, 0xFF795548, 0xFF64748B)
private val colorNames = listOf("紫", "蓝", "青", "青绿", "绿", "黄绿", "金黄", "橙", "红", "粉", "棕", "灰")
private val byKey = glyphs.associateBy { it.key }

internal fun defaults(name: String) = when (name.trim()) {
    "餐饮" -> "tools-kitchen" to 7
    "交通" -> "bus" to 1
    "购物" -> "shopping-cart" to 9
    "居家" -> "home" to 3
    "医疗" -> "first-aid-kit" to 8
    "娱乐" -> "device-gamepad-2" to 0
    "工资" -> "wallet" to 4
    "奖金" -> "gift" to 6
    "兼职" -> "briefcase" to 2
    "其他支出" -> "dots" to 11
    "其他收入" -> "coin" to 4
    else -> "tag" to 0
}

internal fun resolvedGlyph(key: String?, name: String) = byKey[key] ?: byKey.getValue(defaults(name).first)

@Composable
internal fun readable(argb: Long): Color {
    val surface = MaterialTheme.colorScheme.surface
    return remember(argb, surface) { readableOn(argb, surface) }
}

internal fun readableOn(argb: Long, surface: Color): Color {
    val bg = surface.luminance()
    val original = Color(argb)
    val end = if (bg < 0.5f) Color.White else Color.Black
    for (step in 0..10) {
        val candidate = lerp(original, end, step / 10f)
        val fg = candidate.luminance()
        if ((maxOf(fg, bg) + .05f) / (minOf(fg, bg) + .05f) >= 3.5f) return candidate
    }
    return end
}

@Composable
internal fun CategoryIcon(category: CategoryEntity?, chartTint: Color? = null, size: androidx.compose.ui.unit.Dp = 26.dp) {
    val name = category?.name.orEmpty()
    val glyph = resolvedGlyph(category?.icon, name)
    val argb = category?.colorArgb?.takeIf { it in palette } ?: palette[defaults(name).second]
    val tint = chartTint ?: readable(argb)
    // 仅为未指定图标的分类补充默认图案，保留用户自选图标。
    val fallback = if (category?.icon != null) null else when (name) {
        "三餐" -> Icons.Outlined.RamenDining
        "聚会" -> Icons.Outlined.LocalBar
        "饮料" -> Icons.Outlined.LocalCafe
        "夜宵" -> Icons.Outlined.NightsStay
        "烟酒零食" -> Icons.Outlined.Cookie
        "通讯" -> Icons.Outlined.Smartphone
        "人际关系" -> Icons.Outlined.People
        "住房" -> Icons.Outlined.Apartment
        "生活" -> Icons.Outlined.Spa
        "旅行" -> Icons.Outlined.Flight
        "学习" -> Icons.Outlined.MenuBook
        "柴米油盐" -> Icons.Outlined.Grass
        else -> null
    }
    if (fallback != null) Icon(fallback, "分类图标，$name", Modifier.size(size), tint = tint)
    else Icon(painterResource(glyph.drawable), "分类图标，${glyph.label}", Modifier.size(size), tint = tint)
}

@Composable
internal fun CategoryBadge(category: CategoryEntity?, size: androidx.compose.ui.unit.Dp, circle: Boolean = false) {
    val tint = readable(category?.colorArgb?.takeIf { it in palette } ?: palette[defaults(category?.name.orEmpty()).second])
    Box(Modifier.size(size).background(tint.copy(alpha = .11f),
        if (circle) CircleShape else androidx.compose.foundation.shape.RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center) {
        CategoryIcon(category, tint, size.coerceAtMost(35.dp) * .6f)
    }
}

@Composable
internal fun categoryPrimary(): Color {
    val colors = MaterialTheme.colorScheme
    // 深色主题的薄荷主色较亮，压暗到白字对比度至少 4.5:1。
    for (step in 0..10) {
        val fill = lerp(colors.primary, colors.primaryContainer, step / 10f)
        if (1.05f / (fill.luminance() + .05f) >= 4.5f) return fill
    }
    return colors.primaryContainer
}

@Composable
internal fun CategoryOption(label: String, active: Boolean, click: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    FilterChip(selected = active, onClick = click, label = { Text(label) },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = colors.surfaceContainer, labelColor = colors.onSurface,
            selectedContainerColor = categoryPrimary(), selectedLabelColor = Color.White))
}

@Composable
internal fun CategoryType(kind: String, select: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CategoryOption("支出", kind == CategoryKind.EXPENSE) { select(CategoryKind.EXPENSE) }
        CategoryOption("收入", kind == CategoryKind.INCOME) { select(CategoryKind.INCOME) }
    }
}

@Composable
internal fun CategoryDialog(
    category: CategoryEntity?, categories: List<CategoryEntity>, initialKind: String,
    onDismiss: () -> Unit, linkedRows: Int = 0, onSave: suspend (String, String, Long?, String, Long) -> Unit
) {
    var name by rememberSaveable { mutableStateOf(category?.name.orEmpty()) }
    var kind by rememberSaveable { mutableStateOf(category?.kind ?: initialKind) }
    var parentId by rememberSaveable { mutableStateOf(category?.parentId) }
    var child by rememberSaveable { mutableStateOf(category?.parentId != null) }
    val parents = remember(categories, kind, category) {
        categories.filter { it.kind == kind && it.parentId == null && it.id != category?.id &&
            (it.isActive || it.id == category?.parentId) }.map { it.id to it.name }
    }
    val duplicate = name.isNotBlank() && categories.any {
        it.id != category?.id && it.kind == kind && it.parentId == parentId && it.name == name.trim()
    } && (!child || parentId != null)
    val valid = name.isNotBlank() && !duplicate && (!child || parents.any { it.first == parentId })
    var key by rememberSaveable { mutableStateOf(category?.icon?.takeIf { it in byKey }) }
    var color by rememberSaveable { mutableStateOf(category?.colorArgb?.takeIf { it in palette }) }
    var reset by rememberSaveable { mutableStateOf(false) }
    var group by rememberSaveable { mutableStateOf("全部") }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val glyph = resolvedGlyph(key, name)
    val argb = color ?: palette[defaults(name).second]
    val tint = readable(argb)
    val options = remember(group) { glyphs.filter { group == "全部" || it.group == group } }
    var confirmMove by remember(parentId, linkedRows) { mutableStateOf(false) }
    fun save() {
        if (saving || !valid) return
        saving = true
        scope.launch {
            try {
                val savedIcon = key ?: category?.icon?.takeUnless { reset } ?: glyph.key
                val savedColor = color ?: category?.colorArgb?.takeUnless { reset } ?: argb
                onSave(name, kind, parentId, savedIcon, savedColor)
            } catch (e: Exception) { error = e.message ?: "保存失败"; saving = false }
        }
    }
    Dialog(onDismissRequest = { if (!saving) onDismiss() }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding().imePadding().padding(horizontal = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onDismiss, enabled = !saving) { Icon(Icons.Default.ArrowBack, "返回") }
                    Text(if (category == null) "添加分类" else if (category.parentId != null) "编辑二级分类" else "编辑分类", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.weight(1f))
                    Icon(painterResource(glyph.drawable), "预览，${glyph.label}", Modifier.size(36.dp).testTag("preview"), tint)
                }
                BoxWithConstraints(Modifier.weight(1f)) {
                    val count = (maxWidth / 50.dp).toInt().coerceIn(2, 6)
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                        Text("收支类型")
                        if (category == null) CategoryType(kind) {
                            if (kind != it) { kind = it; parentId = null; error = null }
                        } else Text(if (kind == CategoryKind.EXPENSE) "支出" else "收入",
                            Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.primary)
                        Text("分类名称", Modifier.padding(top = 6.dp, bottom = 4.dp))
                        OutlinedTextField(name, { name = it; error = null },
                            Modifier.fillMaxWidth().testTag("category_name"),
                            placeholder = { Text("请输入分类名称") },
                            isError = duplicate, singleLine = true)
                        if (duplicate) Text("同一层级已有同名分类，请修改名称", color = MaterialTheme.colorScheme.error)
                        Text("选择分类", Modifier.padding(top = 12.dp))
                        when {
                            category?.parentId != null -> Text("二级分类")
                            category != null && categories.any { it.parentId == category.id } -> Text("一级分类")
                            else -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CategoryOption(if (category == null) "添加一级分类" else "一级分类", !child) {
                                    child = false; parentId = null; error = null
                                }
                                CategoryOption(if (category == null) "添加二级分类" else "二级分类", child) {
                                    child = true; error = null
                                }
                            }
                        }
                        if (child) {
                            if (parents.isEmpty()) Text("暂无可用的一级分类，请先添加同类型一级分类",
                                color = MaterialTheme.colorScheme.error)
                            else DropdownChoice("所属一级分类", parents, parentId) { parentId = it; error = null }
                        }
                        Text("分类图标", Modifier.padding(top = 12.dp))
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            (listOf("全部") + glyphs.map { it.group }.distinct()).forEach { title ->
                                FilterChip(group == title, { group = title }, { Text(title) })
                            }
                        }
                        LazyColumn(Modifier.fillMaxWidth().height(156.dp).testTag("icon_list")) {
                            items(options.chunked(count)) { line ->
                                Row {
                                    line.forEach { item ->
                                        val selected = glyph == item
                                        Surface(onClick = { key = item.key }, shape = MaterialTheme.shapes.medium,
                                            modifier = Modifier.weight(1f).height(52.dp).testTag("glyph_${item.key}")
                                                .semantics { this.selected = selected },
                                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                                            border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(painterResource(item.drawable), item.label, Modifier.size(26.dp), tint)
                                            }
                                        }
                                    }
                                    if (line.size < count) Spacer(Modifier.weight((count - line.size).toFloat()))
                                }
                            }
                        }
                        Text("图标颜色", Modifier.padding(top = 8.dp))
                        palette.indices.chunked(count).forEach { line ->
                            Row {
                                line.forEach { index ->
                                    val value = palette[index]
                                    Box(Modifier.weight(1f).heightIn(min = 48.dp).testTag("color_$index")
                                        .semantics { contentDescription = colorNames[index] + "色"; selected = value == argb }
                                        .clickable { color = value }, contentAlignment = Alignment.Center) {
                                        Box(Modifier.size(32.dp).background(Color(value), CircleShape), contentAlignment = Alignment.Center) {
                                            if (value == argb) Icon(Icons.Default.Check, null,
                                                tint = if (Color(value).luminance() > .18f) Color.Black else Color.White)
                                        }
                                    }
                                }
                                if (line.size < count) Spacer(Modifier.weight((count - line.size).toFloat()))
                            }
                        }
                        TextButton({ reset = true; key = null; color = null; group = "全部" },
                            Modifier.align(Alignment.CenterHorizontally).testTag("reset_icon")) {
                            Text("恢复默认图标和颜色")
                        }
                        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                        Row(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedButton(onDismiss, Modifier.weight(1f).testTag("icon_cancel"), enabled = !saving) { Text("取消") }
                            Button({
                                if (category != null && parentId != category.parentId && linkedRows > 0) confirmMove = true
                                else save()
                            }, Modifier.weight(1f).testTag("icon_save"), enabled = valid && !saving) { Text("保存") }
                        }
                    }
                }
            }
        }
    }
    if (confirmMove) AlertDialog(onDismissRequest = { confirmMove = false }, title = { Text("确认移动分类") },
        text = { Text("移动后，关联的 $linkedRows 笔历史账单将同时改变一级分类归属。") },
        confirmButton = { TextButton({ confirmMove = false; save() }, Modifier.testTag("confirm_move")) { Text("确认移动") } },
        dismissButton = { TextButton({ confirmMove = false }) { Text("取消") } })
}
