package com.nuvi.staylynf.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable

/**
 * Canonical Material 3 theme for both StayLynf Manager and StayLynf Resident apps.
 * Light Mode is primary per docs/designs/stitch_export/staylynf_design_system.md.
 */
@Composable
fun StayLynfTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) StayLynfDarkColorScheme else StayLynfLightColorScheme
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(
        LocalStayLynfSemanticColors provides semanticColors,
        LocalStayLynfSpacing provides StayLynfSpacing(),
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = StayLynfTypography,
            shapes = StayLynfShapes,
            content = content,
        )
    }
}

object StayLynfTheme {
    val semanticColors: StayLynfSemanticColors
        @Composable
        @ReadOnlyComposable
        get() = LocalStayLynfSemanticColors.current

    val spacing: StayLynfSpacing
        @Composable
        @ReadOnlyComposable
        get() = LocalStayLynfSpacing.current
}
