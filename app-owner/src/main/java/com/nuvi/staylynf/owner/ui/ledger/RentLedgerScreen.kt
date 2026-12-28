package com.nuvi.staylynf.owner.ui.ledger

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvi.staylynf.core.designsystem.component.MoneyText
import com.nuvi.staylynf.core.designsystem.component.StatusPill
import com.nuvi.staylynf.core.designsystem.component.StatusTone
import com.nuvi.staylynf.core.designsystem.component.StayLynfCard
import com.nuvi.staylynf.core.designsystem.component.StayLynfOutlinedButton
import com.nuvi.staylynf.core.designsystem.component.StayLynfPrimaryButton
import com.nuvi.staylynf.core.designsystem.component.StayLynfSecondaryButton
import com.nuvi.staylynf.core.designsystem.theme.StayLynfNumericTextStyles
import com.nuvi.staylynf.core.designsystem.theme.StayLynfTheme
import com.nuvi.staylynf.core.model.InvoiceStatus
import com.nuvi.staylynf.core.model.SyncState
import com.nuvi.staylynf.core.pdf.PdfLineItem
import com.nuvi.staylynf.core.pdf.RentReceiptPdfData
import com.nuvi.staylynf.core.pdf.StayLynfPdfGenerator

@Composable
fun RentLedgerRoute(
    viewModel: RentLedgerViewModel,
    pdfGenerator: StayLynfPdfGenerator,
    onOpenMeterSplit: () -> Unit,
    onOpenInvoiceDetail: (invoiceId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    RentLedgerScreen(
        uiState = uiState,
        onPrevMonthClick = viewModel::selectPreviousMonth,
        onNextMonthClick = viewModel::selectNextMonth,
        onSearchChange = viewModel::onSearchChange,
        onFilterSelect = viewModel::onFilterSelect,
        onMeterSplitClick = onOpenMeterSplit,
        onInvoiceClick = onOpenInvoiceDetail,
        onRemindClick = { inv ->
            val msg = "Hi ${inv.tenantName}, your ${uiState.billingMonthLabel} PG rent balance of ₹${inv.remainingDue.toInt()} (${inv.roomLabel}) is due. Please pay via UPI and upload proof on StayLynf Resident."
            context.startActivity(
                Intent.createChooser(
                    Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, msg)
                    },
                    "Send Rent Reminder",
                ),
            )
        },
        onSharePdfClick = { inv ->
            val today = java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.US).format(java.util.Date())
            val file = pdfGenerator.generateRentReceipt(
                RentReceiptPdfData(
                    receiptId = inv.id,
                    propertyName = uiState.propertyName,
                    propertyAddress = uiState.propertyAddress,
                    billingMonth = uiState.billingMonthLabel,
                    tenantName = inv.tenantName,
                    roomAndBed = inv.roomLabel,
                    items = inv.items.map { PdfLineItem(it.label, it.amount) },
                    totalAmount = inv.totalAmount,
                    paidAmount = inv.approvedPaidAmount,
                    paymentModesSummary = inv.payments.joinToString(" + ") { "${it.mode.name} ₹${it.amount.toInt()}" }.ifBlank { "Unpaid" },
                    generatedDateLabel = today,
                ),
            )
            sharePdfFile(context, file, "Share Rent Receipt PDF")
        },
        modifier = modifier,
    )
}

/**
 * Figma Frame `1:817` — Monthly Rent & Payment Ledger.
 */
@Composable
fun RentLedgerScreen(
    uiState: RentLedgerUiState,
    onPrevMonthClick: () -> Unit = {},
    onNextMonthClick: () -> Unit = {},
    onSearchChange: (String) -> Unit,
    onFilterSelect: (LedgerFilter) -> Unit,
    onMeterSplitClick: () -> Unit,
    onInvoiceClick: (invoiceId: String) -> Unit,
    onRemindClick: (InvoiceUiItem) -> Unit,
    onSharePdfClick: (InvoiceUiItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = StayLynfTheme.semanticColors

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Top Bar: Month selector pill + Meter Split CTA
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
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                            contentDescription = "Previous Month",
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(onClick = onPrevMonthClick)
                                .padding(4.dp)
                                .size(18.dp),
                        )
                        Text(uiState.billingMonthLabel, style = MaterialTheme.typography.labelLarge)
                        Icon(
                            Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = "Next Month",
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(onClick = onNextMonthClick)
                                .padding(4.dp)
                                .size(18.dp),
                        )
                    }
                }

                Surface(
                    onClick = onMeterSplitClick,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Bolt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Meter Split",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
            HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)
        }

        // 3 Mini Summary Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SummaryChip(
                label = "Collected",
                value = com.nuvi.staylynf.core.common.IndianCurrencyFormatter.format(uiState.collectedTotal),
                bg = semantic.paidBg,
                fg = semantic.paid,
                modifier = Modifier.weight(1f),
            )
            SummaryChip(
                label = "Pending",
                value = com.nuvi.staylynf.core.common.IndianCurrencyFormatter.format(uiState.pendingTotal),
                bg = semantic.overdueBg,
                fg = semantic.overdue,
                modifier = Modifier.weight(1f),
            )
            SummaryChip(
                label = "UPI Review",
                value = "${uiState.upiReviewCount} pending",
                bg = semantic.partialBg,
                fg = semantic.partial,
                modifier = Modifier.weight(1f),
            )
        }

        // Search bar
        OutlinedTextField(
            value = uiState.searchQuery,
            onValueChange = onSearchChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            placeholder = {
                Text(
                    "Search tenant or room...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            leadingIcon = {
                Icon(Icons.Outlined.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedBorderColor = semantic.cardBorder,
            ),
        )

        // Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val chips = listOf(
                LedgerFilter.ALL to "All (${uiState.invoices.size})",
                LedgerFilter.OVERDUE to "Overdue",
                LedgerFilter.PARTIAL to "Partial",
                LedgerFilter.UPI_REVIEW to "UPI Review",
                LedgerFilter.PAID to "Paid",
            )
            chips.forEach { (filter, label) ->
                val selected = filter == uiState.selectedFilter
                Surface(
                    onClick = { onFilterSelect(filter) },
                    shape = CircleShape,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                    border = if (selected) null else BorderStroke(1.dp, semantic.cardBorder),
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
        }

        // Invoice List
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            if (uiState.filteredInvoices.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, semantic.cardBorder),
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = if (uiState.invoices.isEmpty()) {
                                    "No rent invoices for ${uiState.billingMonthLabel}"
                                } else {
                                    "No matching invoices"
                                },
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = if (uiState.invoices.isEmpty()) {
                                    "Onboard a tenant from the Rooms tab and their monthly rent bill will appear here automatically."
                                } else {
                                    "Try clearing your search or switching status filters."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                items(
                    items = uiState.filteredInvoices,
                    key = { it.id },
                ) { inv ->
                    LedgerInvoiceCard(
                        invoice = inv,
                        onClick = { onInvoiceClick(inv.id) },
                        onRemind = { onRemindClick(inv) },
                        onSharePdf = { onSharePdfClick(inv) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryChip(
    label: String,
    value: String,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 10.dp),
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = fg)
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = value, style = StayLynfNumericTextStyles.NumericSm, color = fg, maxLines = 1)
    }
}

@Composable
private fun LedgerInvoiceCard(
    invoice: InvoiceUiItem,
    onClick: () -> Unit,
    onRemind: () -> Unit,
    onSharePdf: () -> Unit,
) {
    val semantic = StayLynfTheme.semanticColors

    StayLynfCard(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${invoice.tenantName} • ${invoice.roomLabel}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = invoice.summarySubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (invoice.status != InvoiceStatus.PAID) {
                val amountColor = if (invoice.status == InvoiceStatus.OVERDUE) semantic.overdue else MaterialTheme.colorScheme.onSurface
                MoneyText(
                    amount = if (invoice.status == InvoiceStatus.PARTIAL) invoice.remainingDue else invoice.totalAmount,
                    style = StayLynfNumericTextStyles.NumericMd,
                    color = amountColor,
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                when (invoice.status) {
                    InvoiceStatus.PENDING_VERIFICATION -> StatusPill("Approve UPI Proof", StatusTone.PARTIAL)
                    InvoiceStatus.PARTIAL -> StatusPill("Partial", StatusTone.PARTIAL, icon = null)
                    InvoiceStatus.OVERDUE -> StatusPill(invoice.overdueLabel ?: "Overdue", StatusTone.OVERDUE, icon = null)
                    InvoiceStatus.PAID -> StatusPill("Paid", StatusTone.PAID)
                    InvoiceStatus.DUE -> StatusPill("Due", StatusTone.NEUTRAL, icon = null)
                }
                if (invoice.syncState == SyncState.PENDING) {
                    StatusPill(
                        label = "Saved Offline",
                        tone = StatusTone.SYNCING,
                        icon = Icons.Outlined.CloudOff,
                    )
                }
            }

            when (invoice.status) {
                InvoiceStatus.PENDING_VERIFICATION -> StayLynfPrimaryButton(
                    text = "Review",
                    onClick = onClick,
                )
                InvoiceStatus.PARTIAL -> StayLynfSecondaryButton(
                    text = "+ Pay",
                    onClick = onClick,
                )
                InvoiceStatus.OVERDUE, InvoiceStatus.DUE -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StayLynfOutlinedButton(
                        text = "Remind",
                        onClick = onRemind,
                        leadingIcon = Icons.AutoMirrored.Outlined.Chat,
                    )
                    StayLynfPrimaryButton(
                        text = "+ Pay",
                        onClick = onClick,
                    )
                }
                InvoiceStatus.PAID -> Surface(
                    onClick = onSharePdf,
                    shape = RoundedCornerShape(12.dp),
                    color = semantic.mintTeal,
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.PictureAsPdf,
                            contentDescription = "Share PDF Receipt",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}
