package com.personal.moneybook

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.graphics.Color

internal val IncomeGreen = Color(0xFF108266)
internal val ExpenseRed = Color(0xFFD33C58)
internal val Lavender = Color(0xFF7049C0)
internal val Mist = Color(0xFFF4F1FC)

@Composable
internal fun bookColors(dark: Boolean): ColorScheme = if (dark) legacyBookColors(true) else lightColorScheme(
    primary = Lavender, onPrimary = Color.White,
    primaryContainer = Color(0xFFEBE4FF), onPrimaryContainer = Color(0xFF39276E),
    secondary = Color(0xFF665A8C), onSecondary = Color.White,
    secondaryContainer = Color(0xFFE8E3F7), onSecondaryContainer = Color(0xFF39304F),
    background = Color(0xFFF5F4FD), surface = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFF0ECFA), surfaceContainerHigh = Color(0xFFECE7F8),
    surfaceContainerHighest = Color(0xFFE8E2F5),
    onBackground = Color(0xFF282444), onSurface = Color(0xFF282444),
    onSurfaceVariant = Color(0xFF6D6888), outline = Color(0xFF81768F),
    outlineVariant = Color(0xFFDCD5EA), error = ExpenseRed
)

@Composable
internal fun legacyBookColors(dark: Boolean): ColorScheme {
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
