package com.personal.moneybook

import androidx.compose.animation.animateColorAsState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color

@Composable
internal fun bookColors(dark: Boolean): ColorScheme {
    val base = if (dark) darkColorScheme(
        primary = Color(0xFF61EAC3), onPrimary = Color(0xFF002F27),
        primaryContainer = Color(0xFF10483F), onPrimaryContainer = Color(0xFFCBFFF1),
        secondaryContainer = Color(0xFF153F38), onSecondaryContainer = Color(0xFFAEFBE5),
        background = Color(0xFF101617), surface = Color(0xFF101617),
        surfaceContainer = Color(0xFF182223), surfaceContainerHighest = Color(0xFF173531),
        error = Color(0xFFFF8580)
    ) else lightColorScheme(
        primary = Color(0xFF00745C), onPrimary = Color.White,
        primaryContainer = Color(0xFFCEF5E9), onPrimaryContainer = Color(0xFF00392E),
        secondaryContainer = Color(0xFFD6F4EB), onSecondaryContainer = Color(0xFF005242),
        background = Color.White, surface = Color.White, surfaceContainer = Color(0xFFF4FAF8),
        surfaceContainerHighest = Color(0xFFE5F6F1), error = Color(0xFFBA3338)
    )
    return base.copy(surface = animateColorAsState(base.surface, label = "界面底色").value,
        background = animateColorAsState(base.background, label = "背景").value,
        primary = animateColorAsState(base.primary, label = "主题色").value)
}
