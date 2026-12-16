package com.personal.moneybook

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.ui.platform.testTag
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
internal fun DragonHeader(title: String, subtitle: String, chibi: Boolean = false, onBack: (() -> Unit)? = null) {
    if (!LocalDragonTheme.current) {
        Text(title, Modifier.fillMaxWidth().padding(20.dp), style = MaterialTheme.typography.headlineMedium)
        return
    }
    Box(Modifier.fillMaxWidth().background(
        Brush.horizontalGradient(listOf(Color(0xFFFAF8FF), Color(0xFFE5DEFA), Color(0xFFF3EDFF)))
    ).windowInsetsPadding(WindowInsets.statusBars)) {
      Box(Modifier.fillMaxWidth().height(112.dp)) {
        Image(painterResource(if (chibi) R.drawable.dragon_chibi else R.drawable.dragon_header),
            null, Modifier.align(Alignment.CenterEnd).width(if (chibi) 105.dp else 160.dp).fillMaxHeight(),
            contentScale = if (chibi) ContentScale.Fit else ContentScale.Crop)
        if (onBack != null) IconButton(onBack, Modifier.align(Alignment.CenterEnd).testTag("stat_back")) {
            Icon(Icons.Default.ArrowBack, "返回")
        }
        Column(Modifier.align(Alignment.CenterStart).padding(start = 20.dp, end = 100.dp)) {
            Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    }
}

@Composable
internal fun DragonAvatar(modifier: Modifier = Modifier) {
    Image(painterResource(R.drawable.dragon_portrait), "白银龙娘头像",
        modifier.size(64.dp).clip(CircleShape), contentScale = ContentScale.Crop,
        alignment = Alignment.TopCenter)
}
