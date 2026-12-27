package com.nuvi.staylynf.core.designsystem.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Canonical palette from docs/designs/stitch_export/staylynf_design_system.md
val BrandTeal = Color(0xFF0F766E)
val BrandTealDark = Color(0xFF0B5A54)
val MintTeal = Color(0xFFE6F4F1)
val SecondarySlateTeal = Color(0xFF466460)
val SecondaryContainerTeal = Color(0xFFC8E9E4)

val LightBackground = Color(0xFFF7F8FA)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFF1F5F9)
val DeepSlateInk = Color(0xFF0F172A)
val MutedSlateInk = Color(0xFF627188)
val CardBorder = Color(0xFFE6E9EF)
val OutlineVariantColor = Color(0xFFCBD5E1)

// Semantic status tokens (always paired: ink + container)
val StatusPaid = Color(0xFF15803D)
val StatusPaidBg = Color(0xFFDCFCE7)
val StatusPartial = Color(0xFFB45309)
val StatusPartialBg = Color(0xFFFEF3C7)
val StatusOverdue = Color(0xFFBE123C)
val StatusOverdueBg = Color(0xFFFFE4E6)
val StatusSyncing = Color(0xFF1D4ED8)
val StatusSyncingBg = Color(0xFFDBEAFE)

// Dark mode equivalents (harmonized high-contrast slate & teal)
val DarkBackground = Color(0xFF0B1120)
val DarkSurface = Color(0xFF111827)
val DarkSurfaceVariant = Color(0xFF1E293B)
val DarkOnSurface = Color(0xFFF8FAFC)
val DarkOnSurfaceVariant = Color(0xFF94A3B8)
val DarkCardBorder = Color(0xFF263248)
val DarkPrimary = Color(0xFF2DD4BF)
val DarkOnPrimary = Color(0xFF00201D)
val DarkPrimaryContainer = Color(0xFF115E59)
val DarkOnPrimaryContainer = Color(0xFFCCFBF1)

internal val StayLynfLightColorScheme = lightColorScheme(
    primary = BrandTeal,
    onPrimary = Color.White,
    primaryContainer = MintTeal,
    onPrimaryContainer = Color(0xFF00201D),
    secondary = SecondarySlateTeal,
    onSecondary = Color.White,
    secondaryContainer = SecondaryContainerTeal,
    onSecondaryContainer = Color(0xFF173532),
    background = LightBackground,
    onBackground = DeepSlateInk,
    surface = LightSurface,
    onSurface = DeepSlateInk,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = MutedSlateInk,
    outline = CardBorder,
    outlineVariant = OutlineVariantColor,
    error = StatusOverdue,
    onError = Color.White,
    errorContainer = StatusOverdueBg,
    onErrorContainer = Color(0xFF410002),
)

internal val StayLynfDarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = Color(0xFF94B5B0),
    onSecondary = Color(0xFF102A27),
    secondaryContainer = Color(0xFF24433F),
    onSecondaryContainer = SecondaryContainerTeal,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkCardBorder,
    outlineVariant = Color(0xFF334155),
    error = Color(0xFFFB7185),
    onError = Color(0xFF4C0519),
    errorContainer = Color(0xFF881337),
    onErrorContainer = StatusOverdueBg,
)

@Immutable
data class StayLynfSemanticColors(
    val brandTeal: Color,
    val brandTealDark: Color,
    val mintTeal: Color,
    val cardBorder: Color,
    val paid: Color,
    val paidBg: Color,
    val partial: Color,
    val partialBg: Color,
    val overdue: Color,
    val overdueBg: Color,
    val syncing: Color,
    val syncingBg: Color,
)

val LightSemanticColors = StayLynfSemanticColors(
    brandTeal = BrandTeal,
    brandTealDark = BrandTealDark,
    mintTeal = MintTeal,
    cardBorder = CardBorder,
    paid = StatusPaid,
    paidBg = StatusPaidBg,
    partial = StatusPartial,
    partialBg = StatusPartialBg,
    overdue = StatusOverdue,
    overdueBg = StatusOverdueBg,
    syncing = StatusSyncing,
    syncingBg = StatusSyncingBg,
)

val DarkSemanticColors = StayLynfSemanticColors(
    brandTeal = DarkPrimary,
    brandTealDark = BrandTeal,
    mintTeal = DarkPrimaryContainer,
    cardBorder = DarkCardBorder,
    paid = Color(0xFF4ADE80),
    paidBg = Color(0xFF14532D),
    partial = Color(0xFFFBBF24),
    partialBg = Color(0xFF78350F),
    overdue = Color(0xFFFB7185),
    overdueBg = Color(0xFF881337),
    syncing = Color(0xFF60A5FA),
    syncingBg = Color(0xFF1E3A8A),
)

val LocalStayLynfSemanticColors = staticCompositionLocalOf { LightSemanticColors }
