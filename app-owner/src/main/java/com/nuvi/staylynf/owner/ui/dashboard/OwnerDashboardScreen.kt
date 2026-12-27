package com.nuvi.staylynf.owner.ui.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ElectricMeter
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PendingActions
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvi.staylynf.core.designsystem.component.MoneyText
import com.nuvi.staylynf.core.designsystem.component.StayLynfCard
import com.nuvi.staylynf.core.designsystem.component.StayLynfErrorBanner
import com.nuvi.staylynf.core.designsystem.component.StayLynfHeroCard
import com.nuvi.staylynf.core.designsystem.component.StayLynfLoadingBanner
import com.nuvi.staylynf.core.designsystem.component.SyncStatusPill
import com.nuvi.staylynf.core.designsystem.theme.StayLynfNumericTextStyles
import com.nuvi.staylynf.core.designsystem.theme.StayLynfTheme
import com.nuvi.staylynf.core.model.UserRole

@Composable
fun OwnerDashboardRoute(
    viewModel: OwnerDashboardViewModel,
    onOpenSettings: () -> Unit,
    onOpenRentLedger: () -> Unit,
    onOpenRooms: () -> Unit,
    onOpenIssues: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    OwnerDashboardScreen(
        uiState = uiState,
        onPropertySwitcherClick = viewModel::toggleRolePreview,
        onRetrySync = viewModel::refreshFromCloud,
        onSettingsClick = onOpenSettings,
        onReviewUpiClick = onOpenRentLedger,
        onRecordPaymentClick = onOpenRentLedger,
        onMeterReadingClick = onOpenRentLedger,
        onAddTenantClick = onOpenRooms,
        onPostNoticeClick = onOpenIssues,
        onViewAllActivityClick = onOpenRentLedger,
        modifier = modifier,
    )
}

/**
 * Figma Frames `1:133` (Owner Home Dashboard) & `1:283` (Warden Home Dashboard).
 * Automatically adapts Hero Card & Urgent Strip based on RBAC role (`OWNER` vs `WARDEN`).
 */
@Composable
fun OwnerDashboardScreen(
    uiState: OwnerDashboardUiState,
    onPropertySwitcherClick: () -> Unit,
    onRetrySync: () -> Unit = {},
    onSettingsClick: () -> Unit,
    onReviewUpiClick: () -> Unit,
    onRecordPaymentClick: () -> Unit,
    onMeterReadingClick: () -> Unit,
    onAddTenantClick: () -> Unit,
    onPostNoticeClick: () -> Unit,
    onViewAllActivityClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Top App Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .statusBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onPropertySwitcherClick)
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = uiState.propertyName,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Outlined.KeyboardArrowDown,
                        contentDescription = "Switch PG or Role",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    SyncStatusPill(
                        isOnline = uiState.isOnline,
                        pendingCount = uiState.pendingSyncCount,
                    )
                    IconButton(onClick = onSettingsClick) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "Settings",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
            HorizontalDivider(thickness = 1.dp, color = StayLynfTheme.semanticColors.cardBorder)
        }

        // Scrollable Dashboard Body
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (uiState.isSyncing) {
                StayLynfLoadingBanner(label = "Syncing PG data with Cloudflare...")
            }
            uiState.syncError?.let { errorMsg ->
                StayLynfErrorBanner(
                    message = errorMsg,
                    onRetry = onRetrySync,
                )
            }

            // 1. Role-Aware Hero Card
            if (uiState.role == UserRole.OWNER) {
                OwnerCollectionHeroCard(uiState = uiState)
            } else {
                WardenTasksHeroCard(uiState = uiState)
            }

            // 2. Urgent Action Strip
            val showOwnerUpiStrip = uiState.role == UserRole.OWNER && uiState.pendingUpiApprovals > 0
            val showWardenMeterStrip = uiState.role == UserRole.WARDEN && uiState.meterReadingsDueCount > 0

            if (showOwnerUpiStrip) {
                UrgentActionStrip(
                    icon = Icons.Outlined.PendingActions,
                    message = "${uiState.pendingUpiApprovals} UPI Payments Waiting for Approval",
                    actionLabel = "Review →",
                    onClick = onReviewUpiClick,
                )
            } else if (showWardenMeterStrip) {
                UrgentActionStrip(
                    icon = Icons.Outlined.ElectricMeter,
                    message = "${uiState.meterReadingsDueCount} Room Sub-Meters Due Today",
                    actionLabel = "Log Now →",
                    onClick = onMeterReadingClick,
                )
            }

            // 3. Quick Actions 2x2 Grid
            Text(
                text = "Quick actions",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    QuickActionTile(
                        title = "Record Payment",
                        subtitle = "Cash / UPI",
                        icon = Icons.Outlined.Payments,
                        onClick = onRecordPaymentClick,
                        modifier = Modifier.weight(1f),
                    )
                    QuickActionTile(
                        title = "Meter Reading",
                        subtitle = "Split Electricity",
                        icon = Icons.Outlined.ElectricMeter,
                        onClick = onMeterReadingClick,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    QuickActionTile(
                        title = "Add Tenant",
                        subtitle = "Assign Bed",
                        icon = Icons.Outlined.PersonAdd,
                        onClick = onAddTenantClick,
                        modifier = Modifier.weight(1f),
                    )
                    QuickActionTile(
                        title = "Post Notice",
                        subtitle = "Broadcast",
                        icon = Icons.Outlined.Campaign,
                        onClick = onPostNoticeClick,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // 4. Recent Activity Section
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Recent activity",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "View all",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onViewAllActivityClick)
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                )
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, StayLynfTheme.semanticColors.cardBorder),
                shadowElevation = 1.dp,
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (uiState.recentActivity.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 20.dp),
                        ) {
                            Text(
                                text = "No activity yet",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Add your first room and onboard a tenant — rent payments, electricity splits, and complaints will show up here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        uiState.recentActivity.forEachIndexed { index, item ->
                            ActivityRow(item = item)
                            if (index < uiState.recentActivity.lastIndex) {
                                HorizontalDivider(
                                    thickness = 1.dp,
                                    color = StayLynfTheme.semanticColors.cardBorder,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun OwnerCollectionHeroCard(uiState: OwnerDashboardUiState) {
    StayLynfHeroCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = uiState.billingMonthLabel,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White.copy(alpha = 0.9f),
            )
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(StayLynfTheme.semanticColors.mintTeal)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "${uiState.collectedPercent}% Collected",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(verticalAlignment = Alignment.Bottom) {
            MoneyText(
                amount = uiState.collectedAmount,
                style = StayLynfNumericTextStyles.DisplayAmount,
                color = Color.White,
            )
            Spacer(modifier = Modifier.width(8.dp))
            MoneyText(
                amount = uiState.expectedAmount,
                prefix = "of ",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.8f),
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Crisp progress bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.22f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(uiState.collectionProgress)
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(Color.White),
            )
        }

        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(color = Color.White.copy(alpha = 0.18f))
        Spacer(modifier = Modifier.height(12.dp))

        Row(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Pending",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.78f),
                )
                Spacer(modifier = Modifier.height(2.dp))
                MoneyText(
                    amount = uiState.pendingAmount,
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Occupancy",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.78f),
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${uiState.occupiedBeds}/${uiState.totalBeds} Beds (${uiState.occupancyPercent}%)",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                )
            }
        }
    }
}

@Composable
private fun WardenTasksHeroCard(uiState: OwnerDashboardUiState) {
    StayLynfHeroCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Today's Tasks",
                style = MaterialTheme.typography.labelLarge,
                color = Color.White.copy(alpha = 0.9f),
            )
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(StayLynfTheme.semanticColors.mintTeal)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "Warden View",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "${uiState.openIssuesCount} Open Issues • ${uiState.meterReadingsDueCount} Meter Readings Due",
            style = MaterialTheme.typography.headlineMedium,
            color = Color.White,
        )

        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(color = Color.White.copy(alpha = 0.18f))
        Spacer(modifier = Modifier.height(12.dp))

        Row(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Occupancy",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.78f),
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${uiState.occupiedBeds}/${uiState.totalBeds} Beds (${uiState.occupancyPercent}%)",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Move-ins Today",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.78f),
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = uiState.moveInsTodayLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                )
            }
        }
    }
}

@Composable
private fun UrgentActionStrip(
    icon: ImageVector,
    message: String,
    actionLabel: String,
    onClick: () -> Unit,
) {
    val semantic = StayLynfTheme.semanticColors
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = semantic.partialBg,
        border = BorderStroke(1.dp, semantic.partial.copy(alpha = 0.25f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = semantic.partial,
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.labelLarge,
                color = semantic.partial,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge,
                color = semantic.partial,
            )
        }
    }
}

@Composable
private fun QuickActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    StayLynfCard(modifier = modifier, onClick = onClick) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(StayLynfTheme.semanticColors.mintTeal),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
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
}

@Composable
private fun ActivityRow(item: DashboardActivityItem) {
    val semantic = StayLynfTheme.semanticColors
    val (icon, iconTint, iconBg) = when (item.kind) {
        ActivityKind.PAYMENT -> Triple(Icons.Outlined.CheckCircle, semantic.paid, semantic.paidBg)
        ActivityKind.ELECTRICITY -> Triple(Icons.Outlined.Bolt, semantic.brandTeal, semantic.mintTeal)
        ActivityKind.COMPLAINT -> Triple(Icons.Outlined.WifiOff, semantic.overdue, semantic.overdueBg)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(iconBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = item.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun OwnerDashboardPreview() {
    StayLynfTheme {
        OwnerDashboardScreen(
            uiState = OwnerDashboardUiState(role = UserRole.OWNER),
            onPropertySwitcherClick = {},
            onSettingsClick = {},
            onReviewUpiClick = {},
            onRecordPaymentClick = {},
            onMeterReadingClick = {},
            onAddTenantClick = {},
            onPostNoticeClick = {},
            onViewAllActivityClick = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun WardenDashboardPreview() {
    StayLynfTheme {
        OwnerDashboardScreen(
            uiState = OwnerDashboardUiState(
                role = UserRole.WARDEN,
                isOnline = false,
                pendingSyncCount = 2,
            ),
            onPropertySwitcherClick = {},
            onSettingsClick = {},
            onReviewUpiClick = {},
            onRecordPaymentClick = {},
            onMeterReadingClick = {},
            onAddTenantClick = {},
            onPostNoticeClick = {},
            onViewAllActivityClick = {},
        )
    }
}
