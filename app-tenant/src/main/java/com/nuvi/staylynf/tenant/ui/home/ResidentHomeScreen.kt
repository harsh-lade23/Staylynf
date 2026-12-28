package com.nuvi.staylynf.tenant.ui.home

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvi.staylynf.core.designsystem.component.MoneyText
import com.nuvi.staylynf.core.designsystem.component.StatusPill
import com.nuvi.staylynf.core.designsystem.component.StatusTone
import com.nuvi.staylynf.core.designsystem.component.StayLynfCard
import com.nuvi.staylynf.core.designsystem.component.StayLynfErrorBanner
import com.nuvi.staylynf.core.designsystem.component.StayLynfLoadingBanner
import com.nuvi.staylynf.core.designsystem.component.StayLynfPrimaryButton
import com.nuvi.staylynf.core.designsystem.theme.StayLynfNumericTextStyles
import com.nuvi.staylynf.core.designsystem.theme.StayLynfTheme
import com.nuvi.staylynf.core.model.ComplaintStatus
import com.nuvi.staylynf.core.model.InvoiceStatus

@Composable
fun ResidentHomeRoute(
    viewModel: ResidentHomeViewModel,
    onOpenBills: () -> Unit,
    onOpenPayUpi: (ResidentInvoiceUi) -> Unit,
    onOpenIssues: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    ResidentHomeScreen(
        uiState = uiState,
        onRefresh = viewModel::refresh,
        onOpenBills = onOpenBills,
        onOpenPayUpi = onOpenPayUpi,
        onOpenIssues = onOpenIssues,
        modifier = modifier,
    )
}

/**
 * Figma Frame `1:1797` — Resident Home Dashboard (100% Room SSOT + live Cloudflare sync).
 */
@Composable
fun ResidentHomeScreen(
    uiState: ResidentDashboardUiState,
    onRefresh: () -> Unit,
    onOpenBills: () -> Unit,
    onOpenPayUpi: (ResidentInvoiceUi) -> Unit,
    onOpenIssues: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = StayLynfTheme.semanticColors

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Top App Bar (Figma 1:1798)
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
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Hi, ${uiState.residentName}",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Surface(
                        shape = CircleShape,
                        color = semantic.mintTeal,
                    ) {
                        Text(
                            text = listOfNotNull(
                                uiState.propertyName.takeIf { it.isNotBlank() },
                                uiState.roomAndBedLabel.takeIf { it.isNotBlank() },
                            ).joinToString(" • "),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
                IconButton(onClick = onRefresh) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Refresh bills",
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (uiState.isSyncing) {
                StayLynfLoadingBanner(label = "Syncing your bills & notices...")
            }
            uiState.syncError?.let { err ->
                StayLynfErrorBanner(message = err, onRetry = onRefresh)
            }

            // Hero Bill Card with 4dp top teal accent (Figma 1:1810)
            val currentInvoice = uiState.currentInvoice
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, semantic.cardBorder),
                shadowElevation = 1.dp,
            ) {
                Column {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .background(MaterialTheme.colorScheme.primary),
                    )
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (currentInvoice == null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Monthly Rent & Bills", style = MaterialTheme.typography.titleMedium)
                                StatusPill("All Clear", StatusTone.PAID)
                            }
                            Text(
                                text = "No pending bills yet. When your PG owner generates your monthly rent or electricity split, it will appear here.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${currentInvoice.billingMonth} Bill",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                val (statusLabel, tone) = when (currentInvoice.status) {
                                    InvoiceStatus.PAID -> "Paid" to StatusTone.PAID
                                    InvoiceStatus.PENDING_VERIFICATION -> "UPI Pending Approval" to StatusTone.PARTIAL
                                    InvoiceStatus.OVERDUE -> "Overdue" to StatusTone.OVERDUE
                                    InvoiceStatus.PARTIAL -> "Partial" to StatusTone.PARTIAL
                                    InvoiceStatus.DUE -> "Due ${currentInvoice.dueDate}" to StatusTone.PARTIAL
                                }
                                StatusPill(statusLabel, tone)
                            }

                            MoneyText(
                                amount = if (currentInvoice.remainingDue > 0) {
                                    currentInvoice.remainingDue
                                } else {
                                    currentInvoice.totalAmount
                                },
                                style = StayLynfNumericTextStyles.NumericLg,
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = currentInvoice.items.joinToString(" + ") {
                                        "${it.label} ₹${it.amount.toInt()}"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "View Math →",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(onClick = onOpenBills)
                                        .padding(horizontal = 6.dp, vertical = 4.dp),
                                )
                            }

                            if (currentInvoice.remainingDue > 0 && currentInvoice.status != InvoiceStatus.PAID) {
                                StayLynfPrimaryButton(
                                    text = "Pay via UPI (GPay / PhonePe / Paytm)",
                                    leadingIcon = Icons.Outlined.AccountBalanceWallet,
                                    onClick = { onOpenPayUpi(currentInvoice) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                TextButton(
                                    onClick = { onOpenPayUpi(currentInvoice) },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = "Already paid? Upload UPI Proof",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Latest PG Notice Banner (Figma 1:1832)
            uiState.latestNotice?.let { notice ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = semantic.partialBg,
                    border = BorderStroke(1.dp, semantic.partial.copy(alpha = 0.25f)),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Campaign,
                            contentDescription = null,
                            tint = semantic.partial,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = notice.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = notice.body,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Active Maintenance Ticket Card (Figma 1:1841)
            StayLynfCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenIssues),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Build,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text("Maintenance & Issues", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "Open →",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                val ticket = uiState.activeComplaint
                if (ticket == null) {
                    Text(
                        text = "No open complaints. Tap here to report a Wi-Fi, plumbing, or room issue.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ticket.title, style = MaterialTheme.typography.titleSmall)
                            Text(
                                ticket.category,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        val tone = when (ticket.status) {
                            ComplaintStatus.OPEN -> StatusTone.OVERDUE
                            ComplaintStatus.ASSIGNED, ComplaintStatus.IN_PROGRESS -> StatusTone.PARTIAL
                            ComplaintStatus.RESOLVED -> StatusTone.PAID
                        }
                        StatusPill(ticket.status.name.replace('_', ' '), tone)
                    }
                }
            }
        }
    }
}
