package com.nuvi.staylynf.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 8dp base spacing grid (with 4dp micro-step) & 48dp minimum touch target.
 */
@Immutable
data class StayLynfSpacing(
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 12.dp,
    val lg: Dp = 16.dp,
    val xl: Dp = 24.dp,
    val xxl: Dp = 32.dp,
    val pageMargin: Dp = 16.dp,
    val cardPad: Dp = 16.dp,
    val touchMin: Dp = 48.dp,
)

val LocalStayLynfSpacing = staticCompositionLocalOf { StayLynfSpacing() }
