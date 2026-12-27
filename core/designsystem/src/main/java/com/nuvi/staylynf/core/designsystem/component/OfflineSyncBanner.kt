package com.nuvi.staylynf.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.nuvi.staylynf.core.designsystem.theme.StayLynfTheme

/**
 * Compact sync status pill for Top App Bars (Owner & Resident).
 */
@Composable
fun SyncStatusPill(
    isOnline: Boolean,
    pendingCount: Int,
    modifier: Modifier = Modifier,
) {
    when {
        !isOnline -> StatusPill(
            label = if (pendingCount > 0) "Offline · $pendingCount pending" else "Offline",
            tone = StatusTone.SYNCING,
            icon = Icons.Outlined.CloudOff,
            modifier = modifier,
        )
        pendingCount > 0 -> StatusPill(
            label = "Syncing $pendingCount",
            tone = StatusTone.SYNCING,
            icon = Icons.Outlined.Sync,
            modifier = modifier,
        )
        else -> StatusPill(
            label = "Synced",
            tone = StatusTone.PAID,
            icon = Icons.Outlined.CloudDone,
            modifier = modifier,
        )
    }
}

/**
 * Non-blocking offline banner reassuring caretakers/owners in low-network corridors.
 */
@Composable
fun OfflineSyncBanner(
    pendingCount: Int,
    onRetrySync: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val semantic = StayLynfTheme.semanticColors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(semantic.syncingBg)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.CloudOff,
            contentDescription = null,
            tint = semantic.syncing,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = if (pendingCount > 0) {
                "Offline · $pendingCount updates saved locally, will sync automatically"
            } else {
                "You are offline · Showing saved local data"
            },
            style = MaterialTheme.typography.bodySmall,
            color = semantic.syncing,
            modifier = Modifier.weight(1f),
        )
        if (onRetrySync != null && pendingCount > 0) {
            TextButton(onClick = onRetrySync) {
                Text(
                    text = "Sync",
                    style = MaterialTheme.typography.labelMedium,
                    color = semantic.syncing,
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun OfflineSyncPreview() {
    StayLynfTheme {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SyncStatusPill(isOnline = true, pendingCount = 0)
                SyncStatusPill(isOnline = false, pendingCount = 2)
            }
            OfflineSyncBanner(pendingCount = 2, onRetrySync = {})
        }
    }
}
