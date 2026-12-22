package com.personal.moneybook

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.runtime.remember
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

internal val LocalDragonTheme = staticCompositionLocalOf { true }

@Composable
internal fun Modifier.silverWash() = if (!LocalDragonTheme.current) this else background(
    Brush.verticalGradient(listOf(Color(0xFFEDE9FE), Color(0xFFF9F8FE), Color(0xFFF4F3FD))))

@Composable
internal fun Pearl(modifier: Modifier = Modifier, scales: Boolean = false, content: @Composable () -> Unit) {
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface) {
        Box {
            if (scales) ScaleEdges()
            content()
        }
    }
}

@Composable
private fun BoxScope.ScaleEdges(onViolet: Boolean = false) {
    if (!LocalDragonTheme.current) return
    val tile = if (onViolet) R.drawable.silver_pearl else R.drawable.silver_scale
    for (right in listOf(false, true)) {
        Image(painterResource(tile), null, Modifier
            .align(if (right) Alignment.BottomEnd else Alignment.BottomStart)
            .width(if (onViolet) 106.dp else 66.dp).height(65.dp)
            .graphicsLayer { scaleX = if (right) -1f else 1f; alpha = if (onViolet) .7f else .62f },
            contentScale = ContentScale.FillBounds)
    }
}

@Composable
internal fun SilverAction(text: String, enabled: Boolean, modifier: Modifier, action: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val fill = if (LocalDragonTheme.current) violetGradient else Brush.horizontalGradient(listOf(colors.primary, colors.primary))
    Surface(modifier.clickable(enabled = enabled, role = Role.Button, onClick = action),
        shape = RoundedCornerShape(18.dp), color = colors.surface) {
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = if (enabled) 1f else .45f }
            .background(fill),
            contentAlignment = Alignment.Center) {
            ScaleEdges(true)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                if (LocalDragonTheme.current) Text("✦", color = Color.White, fontSize = 11.sp)
                Text(text, color = colors.onPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                if (LocalDragonTheme.current) Text("✦", color = Color.White, fontSize = 11.sp)
            }
        }
    }
}

@Composable
internal fun DragonTrim(width: Dp, horns: Boolean = false, content: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        val art = if (horns) R.drawable.silver_horn else R.drawable.silver_wing
        if (LocalDragonTheme.current) Image(painterResource(art), null, Modifier.width(width))
        content()
        if (LocalDragonTheme.current) Image(painterResource(art), null, Modifier.width(width).graphicsLayer { scaleX = -1f })
    }
}

@Composable
internal fun BoxScope.Horns(width: Dp) {
    if (!LocalDragonTheme.current) return
    for (right in listOf(false, true)) {
        Image(painterResource(R.drawable.silver_horn), null,
            Modifier.align(if (right) Alignment.TopEnd else Alignment.TopStart)
                .offset(if (right) width * .24f else -width * .24f, -width * .52f)
                .width(width).graphicsLayer { scaleX = if (right) -1f else 1f })
    }
}

@Composable
internal fun Castle(modifier: Modifier) {
    if (!LocalDragonTheme.current) return
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val ice = Color(0xFF9685D6)
        // 两层尖塔按容器尺寸绘制，不需要常驻动画或独立大图。
        for (layer in 0..1) {
            val count = if (layer == 0) 22 else 15
            val step = w / count
            val ink = ice.copy(alpha = if (layer == 0) .065f else .12f)
            for (i in 0..count) {
                val x = i * step
                val half = step * .45f
                val top = h * (.11f + ((i * 13 + layer * 7) % 17) * .031f + layer * .17f)
                val roof = top + (h - top) * .44f
                drawPath(Path().apply {
                    moveTo(x - half, h); lineTo(x - half, roof)
                    lineTo(x - half * 1.18f, roof); lineTo(x, top)
                    lineTo(x + half * 1.18f, roof); lineTo(x + half, roof)
                    lineTo(x + half, h); close()
                }, ink)
                drawRect(ink, Offset(x, roof), Size(half, h - roof))
                drawLine(ink, Offset(x, top - h * .06f), Offset(x, top), 1.dp.toPx())
                for (j in -1..1) {
                    val a = Offset(x + j * half * .54f, roof + h * .04f)
                    drawLine(Color.White.copy(alpha = .7f), a, a + Offset(0f,h * .07f), half * .19f, StrokeCap.Round)
                }
            }
        }
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color(0xA8F5F3FF))))
        for (i in 1..18) {
            val point = Offset(w * ((i*37)%100)/100f, h * ((i*61)%97)/100f)
            val ray = Offset(0f, (2+i%5).dp.toPx())
            val arm = Offset(ray.y*.6f,0f)
            drawLine(Color.White, point-ray, point+ray, 1.dp.toPx())
            drawLine(Color.White, point-arm, point+arm, 1.dp.toPx())
        }
    }
}

@Composable
internal fun MineBanner() {
    BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(1.87f)) {
        Image(painterResource(R.drawable.silver_profile), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
        val face = ImageBitmap.imageResource(R.drawable.silver_ledger)
        val portrait = remember(face) { BitmapPainter(face, IntOffset(842, 12), IntSize(716, 716)) }
        Box(Modifier.align(Alignment.CenterStart).offset(x = maxWidth * .07f, y = maxHeight * .08f)
            .size(maxWidth * .23f)) {
            Horns(31.dp)
            Surface(Modifier.matchParentSize(), shape = CircleShape, color = Color.White,
                border = BorderStroke(2.dp, Color.White)) {
                Image(portrait, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
    }
}

@Composable
internal fun DragonSky(chibi: Boolean = false, artwork: androidx.compose.ui.graphics.painter.Painter? = null, content: @Composable BoxScope.() -> Unit) {
    val silver = LocalDragonTheme.current
    Box(Modifier.fillMaxWidth().heightIn(min = when {
        !silver -> 0.dp
        chibi -> 148.dp
        else -> 174.dp
    }).clipToBounds()) {
        if (silver) {
            Image(artwork ?: painterResource(if (chibi) R.drawable.silver_statistics else R.drawable.silver_ledger),
                null, Modifier.matchParentSize(), contentScale = ContentScale.Crop, alignment = Alignment.CenterEnd)
            Box(Modifier.matchParentSize().background(Brush.horizontalGradient(
                0f to Color(0xFFF3F1FF), .34f to Color(0xDBF3F1FF), .6f to Color.Transparent))
                .background(Brush.verticalGradient(.80f to Color.Transparent, 1f to Color(0xFFF1EEFD))))
        }
        content()
    }
}

@Composable
internal fun Choice(title: String, active: Boolean, modifier: Modifier, click: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(selected = active, onClick = click, modifier = modifier.height(if (LocalDensity.current.fontScale > 1.15f) 48.dp else 38.dp),
        color = if (active) colors.primary else Color.Transparent,
        contentColor = if (active) colors.onPrimary else colors.onSurface,
        shape = RoundedCornerShape(14.dp),
        border = null) {
        Box(Modifier.heightIn(min = 34.dp).padding(vertical = 5.dp), contentAlignment = Alignment.Center) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        }
    }
}

internal val violetGradient = Brush.horizontalGradient(listOf(Color(0xFF9877E3), Color(0xFF6C4BC1), Color(0xFF7853CA), Color(0xFFA286EB)))

@Composable
internal fun FittedAmount(value: String, modifier: Modifier, size: Int, color: Color,
                         align: TextAlign = TextAlign.Center) = FittedText(value, modifier, size, color, align)

@Composable
internal fun FittedText(value: String, modifier: Modifier, size: Int, color: Color, align: TextAlign) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val style = MaterialTheme.typography.titleLarge.copy(fontSize = size.sp, letterSpacing = 0.sp,
        fontWeight = FontWeight.Bold, textAlign = align)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // 以实际字体和像素宽度适配，不改变金额精度。
        val fitted = remember(value, constraints.maxWidth, style, density, measurer) {
            val width = measurer.measure(value, style, softWrap = false).size.width.coerceAtLeast(1)
            val target = (constraints.maxWidth - 2).coerceAtLeast(1)
            var font = size * minOf(1f, target.toFloat() / width)
            while (width > target && font > 1f && measurer.measure(value, style.copy(fontSize = font.sp), softWrap = false).size.width > target) {
                font -= .25f
            }
            font.coerceAtLeast(1f)
        }
        Text(value, modifier.fillMaxWidth(), style = style.copy(fontSize = fitted.sp, lineHeight = (fitted + 5).sp),
            maxLines = 1, softWrap = false, color = color)
    }
}
