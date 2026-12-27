package com.nuvi.staylynf.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.nuvi.staylynf.core.designsystem.theme.StayLynfTheme

enum class StatusTone {
    PAID,       // Emerald: Paid, Vacant, Resolved
    PARTIAL,    // Amber: Partial, On Notice, Pending Approval
    OVERDUE,    // Rose: Overdue, Urgent, Error
    SYNCING,    // Indigo Blue: Offline, Syncing, Saved Locally
    NEUTRAL,    // Slate: Default metadata tag
}

@Composable
fun StatusPill(
    label: String,
    tone: StatusTone,
    modifier: Modifier = Modifier,
    icon: ImageVector? = defaultStatusIcon(tone),
) {
    val semantic = StayLynfTheme.semanticColors
    val (contentColor, containerColor) = when (tone) {
        StatusTone.PAID -> semantic.paid to semantic.paidBg
        StatusTone.PARTIAL -> semantic.partial to semantic.partialBg
        StatusTone.OVERDUE -> semantic.overdue to semantic.overdueBg
        StatusTone.SYNCING -> semantic.syncing to semantic.syncingBg
        StatusTone.NEUTRAL -> MaterialTheme.colorScheme.onSurfaceVariant to MaterialTheme.colorScheme.surfaceVariant
    }

    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(containerColor)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(14.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun StatusDot(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(color),
    )
}

@Composable
fun NumericBadge(
    count: Int,
    modifier: Modifier = Modifier,
    tone: StatusTone = StatusTone.OVERDUE,
) {
    val semantic = StayLynfTheme.semanticColors
    val (contentColor, containerColor) = when (tone) {
        StatusTone.PAID -> semantic.paid to semantic.paidBg
        StatusTone.PARTIAL -> semantic.partial to semantic.partialBg
        StatusTone.OVERDUE -> semantic.overdue to semantic.overdueBg
        StatusTone.SYNCING -> semantic.syncing to semantic.syncingBg
        StatusTone.NEUTRAL -> MaterialTheme.colorScheme.onSurfaceVariant to MaterialTheme.colorScheme.surfaceVariant
    }

    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(containerColor)
            .padding(horizontal = 7.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (count > 99) "99+" else count.toString(),
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
        )
    }
}

private fun defaultStatusIcon(tone: StatusTone): ImageVector? = when (tone) {
    StatusTone.PAID -> Icons.Outlined.CheckCircle
    StatusTone.PARTIAL -> Icons.Outlined.Schedule
    StatusTone.OVERDUE -> Icons.Outlined.ErrorOutline
    StatusTone.SYNCING -> Icons.Outlined.Sync
    StatusTone.NEUTRAL -> null
}

@Preview(showBackground = true)
@Composable
private fun StatusPillPreview() {
    StayLynfTheme {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StatusPill(label = "Paid", tone = StatusTone.PAID)
            StatusPill(label = "On notice", tone = StatusTone.PARTIAL)
            StatusPill(label = "Overdue", tone = StatusTone.OVERDUE)
            StatusPill(label = "Syncing", tone = StatusTone.SYNCING)
        }
    }
}
