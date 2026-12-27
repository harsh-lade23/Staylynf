package com.nuvi.staylynf.core.designsystem.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * Corner radii from staylynf_design_system.md:
 * sm = 8dp, md/DEFAULT (buttons, inputs) = 12dp, lg (cards, sheets) = 16dp, xl = 24dp.
 */
internal val StayLynfShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)
