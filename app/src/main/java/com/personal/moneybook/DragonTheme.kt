package com.personal.moneybook

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
        color = MaterialTheme.colorScheme.surface.copy(alpha = .91f), shadowElevation = 2.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = .55f)),
        content = content)
}

@Composable
internal fun DragonSky(chibi: Boolean = false, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().heightIn(min = if (chibi) 94.dp else 120.dp)
        .silverWash(), contentAlignment = Alignment.CenterStart) {
        if (LocalDragonTheme.current) {
            androidx.compose.foundation.Canvas(Modifier.matchParentSize()) {
                val ink = Color(0x206E63BE)
                for (i in 0..10) {
                    val left = size.width * (i * .09f)
                    val w = size.width * .046f
                    val foot = size.height
                    val roof = foot * (.70f - (i * 17 % 5) * .07f)
                    drawPath(Path().apply {
                        moveTo(left, foot)
                        lineTo(left, roof)
                        lineTo(left + w*.5f, roof - w*1.9f)
                        lineTo(left + w, roof)
                        lineTo(left + w, foot)
                        close()
                    }, ink.copy(alpha = if (i < 5) .034f else .085f))
                    drawLine(Color.White, androidx.compose.ui.geometry.Offset(left+w*.5f,roof+3.dp.toPx()),
                        androidx.compose.ui.geometry.Offset(left+w*.5f,roof+10.dp.toPx()), 2.dp.toPx())
                }
                val x = size.width * .67f
                val y = size.height * .55f
                drawCircle(Color.White.copy(alpha = .68f), size.height * .49f, androidx.compose.ui.geometry.Offset(x,y))
                for (i in 1..18) {
                    val point = androidx.compose.ui.geometry.Offset(size.width * ((i*37)%100)/100f, size.height * ((i*61)%97)/100f)
                    val ray = androidx.compose.ui.geometry.Offset(0f, (2+i%5).dp.toPx())
                    val arm = androidx.compose.ui.geometry.Offset(ray.y*.6f,0f)
                    drawLine(Color.White, point-ray, point+ray, 1.dp.toPx())
                    drawLine(Color.White, point-arm, point+arm, 1.dp.toPx())
                }
            }
            Image(if (chibi) painterResource(R.drawable.dragon_chibi) else silverArt(R.drawable.dragon_header),
                null, Modifier.align(Alignment.CenterEnd).fillMaxWidth(if (chibi) .32f else .42f)
                    .height(if (chibi) 94.dp else 120.dp),
                alignment = Alignment.Center, contentScale = ContentScale.Fit)
        }
        content()
    }
}

@Composable
internal fun DragonAvatar(modifier: Modifier = Modifier) {
    Image(painterResource(R.drawable.dragon_portrait), "白银龙娘头像",
        modifier.size(64.dp).clip(CircleShape), contentScale = ContentScale.Crop,
        alignment = Alignment.TopCenter)
}

// 只移除与边缘连通的白底，保留发丝和礼服内部的高光。
@Composable
internal fun silverArt(resource: Int): BitmapPainter {
    val resources = LocalContext.current.resources
    return remember(resources, resource) {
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
        BitmapPainter(android.graphics.Bitmap.createBitmap(pixels,w,h,android.graphics.Bitmap.Config.ARGB_8888).asImageBitmap())
    }
}
