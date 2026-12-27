package com.nuvi.staylynf.owner.ui.ledger

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.nuvi.staylynf.core.designsystem.component.MoneyText
import com.nuvi.staylynf.core.designsystem.component.StatusPill
import com.nuvi.staylynf.core.designsystem.component.StatusTone
import com.nuvi.staylynf.core.designsystem.component.StayLynfCard
import com.nuvi.staylynf.core.designsystem.component.StayLynfPrimaryButton
import com.nuvi.staylynf.core.designsystem.component.StayLynfTextField
import com.nuvi.staylynf.core.designsystem.theme.StayLynfNumericTextStyles
import com.nuvi.staylynf.core.designsystem.theme.StayLynfTheme
import com.nuvi.staylynf.core.model.InvoiceStatus
import com.nuvi.staylynf.core.model.PaymentMode
import com.nuvi.staylynf.core.model.PaymentVerificationStatus
import com.nuvi.staylynf.core.model.SyncState
import com.nuvi.staylynf.core.pdf.PdfLineItem
import com.nuvi.staylynf.core.pdf.RentReceiptPdfData
import com.nuvi.staylynf.core.pdf.StayLynfPdfGenerator

/**
 * Figma Frames `1:965` (Invoice Detail & UPI Proof Approval) & `1:1058` (Record Cash / UPI Payment Sheet).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoiceDetailScreen(
    invoice: InvoiceUiItem,
    propertyName: String = "StayLynf PG",
    propertyAddress: String = "",
    pdfGenerator: StayLynfPdfGenerator,
    onBack: () -> Unit,
    onRecordPayment: (amount: Double, mode: PaymentMode, note: String) -> Unit,
    onVerifyUpiPayment: (paymentId: String, approve: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val semantic = StayLynfTheme.semanticColors
    var showRecordSheet by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .statusBarsPadding(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                    Text(
                        text = "${invoice.tenantName} • ${invoice.roomLabel}",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = {
                            val today = java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.US).format(java.util.Date())
                            val file = pdfGenerator.generateRentReceipt(
                                RentReceiptPdfData(
                                    receiptId = invoice.id,
                                    propertyName = propertyName,
                                    propertyAddress = propertyAddress,
                                    billingMonth = invoice.billingMonthLabel,
                                    tenantName = invoice.tenantName,
                                    roomAndBed = invoice.roomLabel,
                                    items = invoice.items.map { PdfLineItem(it.label, it.amount) },
                                    totalAmount = invoice.totalAmount,
                                    paidAmount = invoice.approvedPaidAmount,
                                    paymentModesSummary = invoice.payments
                                        .filter { it.verificationStatus == PaymentVerificationStatus.APPROVED }
                                        .joinToString(" + ") { "${it.mode.name} ₹${it.amount.toInt()}" }
                                        .ifBlank { "Pending" },
                                    generatedDateLabel = today,
                                ),
                            )
                            sharePdfFile(context, file, "Share Rent Receipt PDF")
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PictureAsPdf,
                            contentDescription = "Share PDF Receipt",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)
            }
        },
        bottomBar = {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp,
            ) {
                Column(modifier = Modifier.navigationBarsPadding()) {
                    HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)
                    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        StayLynfPrimaryButton(
                            text = "+ Record Cash / UPI Payment",
                            onClick = { showRecordSheet = true },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Itemized Invoice Breakdown Card
            StayLynfCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(invoice.billingMonthLabel, style = MaterialTheme.typography.titleLarge)
                    val tone = when (invoice.status) {
                        InvoiceStatus.PAID -> StatusTone.PAID
                        InvoiceStatus.OVERDUE -> StatusTone.OVERDUE
                        InvoiceStatus.PARTIAL, InvoiceStatus.PENDING_VERIFICATION -> StatusTone.PARTIAL
                        InvoiceStatus.DUE -> StatusTone.NEUTRAL
                    }
                    StatusPill(label = invoice.status.name.lowercase().replaceFirstChar(Char::uppercase), tone = tone, icon = null)
                }

                Spacer(modifier = Modifier.height(14.dp))

                invoice.items.forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f).padding(end = 12.dp),
                        )
                        MoneyText(
                            amount = item.amount,
                            style = StayLynfNumericTextStyles.NumericMd,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)
                Spacer(modifier = Modifier.height(12.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("Total", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        MoneyText(invoice.totalAmount, style = StayLynfNumericTextStyles.NumericMd)
                    }
                    Column {
                        Text("Paid", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        MoneyText(invoice.approvedPaidAmount, style = StayLynfNumericTextStyles.NumericMd, color = semantic.paid)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Remaining Due", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        MoneyText(
                            invoice.remainingDue,
                            style = StayLynfNumericTextStyles.NumericMd,
                            color = if (invoice.remainingDue > 0) semantic.overdue else semantic.paid,
                        )
                    }
                }
            }

            // Payment History Section
            Text("Payment history", style = MaterialTheme.typography.titleMedium)

            if (invoice.payments.isEmpty()) {
                StayLynfCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "No payments logged yet. Tap below to record Cash or UPI.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                invoice.payments.forEach { payment ->
                    PaymentHistoryCard(
                        payment = payment,
                        onApprove = { onVerifyUpiPayment(payment.id, true) },
                        onReject = { onVerifyUpiPayment(payment.id, false) },
                    )
                }
            }
        }
    }

    // Figma Frame `1:1058` — Record Cash / UPI Payment Bottom Sheet
    if (showRecordSheet) {
        RecordPaymentSheet(
            tenantName = invoice.tenantName,
            defaultAmount = invoice.remainingDue.takeIf { it > 0 } ?: invoice.totalAmount,
            onDismiss = { showRecordSheet = false },
            onSave = { amount, mode, note ->
                onRecordPayment(amount, mode, note)
                showRecordSheet = false
            },
        )
    }
}

@Composable
private fun PaymentHistoryCard(
    payment: PaymentEntryUi,
    onApprove: () -> Unit,
    onReject: () -> Unit,
) {
    val semantic = StayLynfTheme.semanticColors
    val modeLabel = when (payment.mode) {
        PaymentMode.CASH -> "Cash"
        PaymentMode.UPI -> if (payment.upiRef != null) "UPI (Ref: ${payment.upiRef})" else "UPI"
        PaymentMode.BANK_TRANSFER -> "Bank"
    }

    StayLynfCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "₹${payment.amount.toInt()} • $modeLabel",
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = payment.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (payment.syncState == SyncState.PENDING) {
                StatusPill(
                    label = "Pending Sync",
                    tone = StatusTone.SYNCING,
                    icon = Icons.Outlined.CloudOff,
                )
            }
        }

        if (payment.verificationStatus == PaymentVerificationStatus.PENDING_APPROVAL) {
            Spacer(modifier = Modifier.height(10.dp))
            StatusPill(label = "Pending Verification", tone = StatusTone.PARTIAL, icon = null)
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onReject,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, semantic.overdue),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.overdue),
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Reject", style = MaterialTheme.typography.labelLarge)
                }
                Button(
                    onClick = onApprove,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = semantic.paid, contentColor = Color.White),
                ) {
                    Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Approve", style = MaterialTheme.typography.labelLarge)
                }
            }
        } else if (payment.verificationStatus == PaymentVerificationStatus.REJECTED) {
            Spacer(modifier = Modifier.height(8.dp))
            StatusPill(label = "Rejected", tone = StatusTone.OVERDUE, icon = null)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecordPaymentSheet(
    tenantName: String,
    defaultAmount: Double,
    onDismiss: () -> Unit,
    onSave: (amount: Double, mode: PaymentMode, note: String) -> Unit,
) {
    var amountText by remember { mutableStateOf(defaultAmount.toInt().toString()) }
    var selectedMode by remember { mutableStateOf(PaymentMode.CASH) }
    var note by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("Record Payment", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "$tenantName • Due ₹${defaultAmount.toInt()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close")
                }
            }

            StayLynfTextField(
                value = amountText,
                onValueChange = { amountText = it.filter(Char::isDigit) },
                label = "Amount (₹)",
                prefixText = "₹",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )

            // Payment Mode Segmented Control: [ Cash | UPI | Bank ]
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Payment Mode", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(4.dp),
                ) {
                    listOf(
                        PaymentMode.CASH to "Cash",
                        PaymentMode.UPI to "UPI",
                        PaymentMode.BANK_TRANSFER to "Bank",
                    ).forEach { (mode, label) ->
                        val selected = mode == selectedMode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) MaterialTheme.colorScheme.surface else Color.Transparent)
                                .clickable { selectedMode = mode },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            StayLynfTextField(
                value = note,
                onValueChange = { note = it },
                label = "Note",
                placeholder = "e.g., Balance paid in cash to warden",
            )

            StayLynfPrimaryButton(
                text = "Save Payment",
                onClick = {
                    val parsed = amountText.toDoubleOrNull() ?: 0.0
                    if (parsed > 0) {
                        onSave(parsed, selectedMode, note.trim())
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
