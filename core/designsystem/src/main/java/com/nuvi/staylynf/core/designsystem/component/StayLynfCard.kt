package com.nuvi.staylynf.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.nuvi.staylynf.core.designsystem.theme.StayLynfNumericTextStyles
import com.nuvi.staylynf.core.designsystem.theme.StayLynfTheme

private val CardShape = RoundedCornerShape(16.dp)

/**
 * Canonical StayLynf card: pure white surface, 1dp #E6E9EF border, 16dp corners, soft elevation.
 */
@Composable
fun StayLynfCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val border = BorderStroke(1.dp, StayLynfTheme.semanticColors.cardBorder)
    val colors = CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
    )
    val elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)

    if (onClick != null) {
        Card(
            onClick = onClick,
            modifier = modifier,
            shape = CardShape,
            colors = colors,
            border = border,
            elevation = elevation,
        ) {
            Column(
                modifier = Modifier.padding(StayLynfTheme.spacing.cardPad),
                content = content,
            )
        }
    } else {
        Card(
            modifier = modifier,
            shape = CardShape,
            colors = colors,
            border = border,
            elevation = elevation,
        ) {
            Column(
                modifier = Modifier.padding(StayLynfTheme.spacing.cardPad),
                content = content,
            )
        }
    }
}

/**
 * Deep teal gradient hero container used on Owner Home (Monthly Collection) & Resident Home.
 */
@Composable
fun StayLynfHeroCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val semantic = StayLynfTheme.semanticColors
    val gradient = Brush.linearGradient(
        colors = listOf(semantic.brandTeal, semantic.brandTealDark),
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(gradient)
            .padding(20.dp),
        content = content,
    )
}

/**
 * Matches the canonical "Rent collected · ₹1,53,000" metric card from docs/Style/Design Components.png.
 */
@Composable
fun MetricSummaryCard(
    title: String,
    subtitle: String,
    amountInRupees: Double,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    StayLynfCard(modifier = modifier.fillMaxWidth(), onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(StayLynfTheme.semanticColors.mintTeal),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = StayLynfTheme.semanticColors.brandTeal,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        MoneyText(
            amount = amountInRupees,
            style = StayLynfNumericTextStyles.DisplayAmount,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun StayLynfCardsPreview() {
    StayLynfTheme {
        Column(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            MetricSummaryCard(
                title = "Rent collected",
                subtitle = "December 2026 · 18 of 24 beds",
                amountInRupees = 153000.0,
                icon = Icons.Outlined.AccountBalanceWallet,
            )
            StayLynfHeroCard {
                Text(
                    text = "December 2026 Collection",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.85f),
                )
                Spacer(modifier = Modifier.height(4.dp))
                MoneyText(
                    amount = 142500.0,
                    style = StayLynfNumericTextStyles.DisplayAmount,
                    color = Color.White,
                )
            }
        }
    }
}
