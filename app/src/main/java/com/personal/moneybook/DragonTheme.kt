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
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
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
    Brush.verticalGradient(listOf(Color(0xFFECE8FF), Color(0xFFFCFBFF), Color(0xFFF0EEFC))))

@Composable
internal fun Pearl(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = .55f)),
        content = content)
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
    BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(1792f / 878f)) {
        Image(painterResource(R.drawable.mine_sky), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
        // 复用明细头图原始 620 × 536 像素中的面部区域，头像独立裁圆。
        val face = rememberSilverBitmap(R.drawable.dragon_header)
        Surface(
            modifier = Modifier.align(Alignment.CenterStart).offset(x = maxWidth * .054f, y = maxHeight * .025f)
                .size(maxWidth * .24f),
            shape = CircleShape, color = Color.White, border = BorderStroke(2.dp, Color.White)
        ) {
            Image(remember(face) { BitmapPainter(face, IntOffset(103, 86), IntSize(430, 430)) }, null,
                Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}

@Composable
internal fun DragonSky(chibi: Boolean = false, content: @Composable BoxScope.() -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val silver = LocalDragonTheme.current
        val height = when {
            chibi -> 116.dp
            !silver -> 48.dp
            else -> (maxWidth * .39f).coerceIn(100.dp, 186.dp)
        }
        Box(Modifier.fillMaxWidth().heightIn(min = height).clipToBounds()) {
            if (silver) {
                Castle(Modifier.matchParentSize())
                if (chibi) {
                    Image(painterResource(R.drawable.dragon_chibi), null,
                        Modifier.align(Alignment.TopEnd).height(height).fillMaxWidth(.28f),
                        contentScale = ContentScale.Fit)
                } else {
                    Image(silverArt(R.drawable.dragon_header), null,
                        Modifier.align(Alignment.Center).widthIn(max = 360.dp).fillMaxWidth(.72f).height(height),
                        alignment = BiasAlignment(0f, .32f), contentScale = ContentScale.Crop)
                }
            }
            content()
        }
    }
}

@Composable
internal fun Choice(title: String, active: Boolean, modifier: Modifier, click: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(selected = active, onClick = click, modifier = modifier,
        color = if (active) colors.primary else colors.surface.copy(alpha = .75f),
        contentColor = if (active) colors.onPrimary else colors.onSurface,
        shape = RoundedCornerShape(14.dp),
        border = if (active) null else BorderStroke(1.dp, colors.outlineVariant)) {
        Box(Modifier.heightIn(min = 38.dp).padding(vertical = 5.dp), contentAlignment = Alignment.Center) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        }
    }
}

internal val violetGradient = Brush.horizontalGradient(listOf(Color(0xFF7957C9), Color(0xFF9D80E6)))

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
            while (font > 1f && measurer.measure(value, style.copy(fontSize = font.sp), softWrap = false).size.width > target) {
                font -= .25f
            }
            font.coerceAtLeast(1f)
        }
        Text(value, modifier.fillMaxWidth(), style = style.copy(fontSize = fitted.sp, lineHeight = (fitted + 5).sp),
            maxLines = 1, softWrap = false, color = color)
    }
}

private val silverCache = android.util.LruCache<Int, ImageBitmap>(2)

// 只移除与边缘连通的白底，保留发丝和礼服内部的高光。
@Composable
internal fun silverArt(resource: Int) = BitmapPainter(rememberSilverBitmap(resource))

@Composable
private fun rememberSilverBitmap(resource: Int): ImageBitmap {
    val resources = LocalContext.current.resources
    return remember(resources, resource) {
        silverCache.get(resource) ?: transparentArt(resources, resource).also {
            silverCache.put(resource, it)
        }
    }
}

private fun transparentArt(resources: android.content.res.Resources, resource: Int): ImageBitmap {
    val source = android.graphics.BitmapFactory.decodeResource(resources, resource)
    val w = source.width
    val h = source.height
    val pixels = IntArray(w*h)
    source.getPixels(pixels, 0, w, 0, 0, w, h)
    val queue = IntArray(pixels.size)
    var count = 0
    fun visit(i: Int) {
        val c = pixels[i]
        if (c == 0 || (c shr 16 and 255) < 247 || (c shr 8 and 255) < 247 || (c and 255) < 247) return
        pixels[i] = 0
        queue[count++] = i
    }
    for (y in 0 until h) { visit(y*w); visit(y*w+w-1) }
    for (x in 0 until w) { visit(x); visit((h-1)*w+x) }
    var next = 0
    while (next < count) {
        val i = queue[next++]
        if (i % w > 0) visit(i-1)
        if (i % w < w-1) visit(i+1)
        if (i >= w) visit(i-w)
        if (i < pixels.size-w) visit(i+w)
    }
    return android.graphics.Bitmap.createBitmap(pixels,w,h,android.graphics.Bitmap.Config.ARGB_8888).asImageBitmap()
}
