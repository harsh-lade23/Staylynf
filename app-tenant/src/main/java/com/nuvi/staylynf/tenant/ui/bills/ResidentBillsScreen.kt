package com.nuvi.staylynf.tenant.ui.bills

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvi.staylynf.core.designsystem.component.CapturedPhotoThumbnail
import com.nuvi.staylynf.core.designsystem.component.MoneyText
import com.nuvi.staylynf.core.designsystem.component.StatusPill
import com.nuvi.staylynf.core.designsystem.component.StatusTone
import com.nuvi.staylynf.core.designsystem.component.StayLynfCard
import com.nuvi.staylynf.core.designsystem.component.StayLynfErrorBanner
import com.nuvi.staylynf.core.designsystem.component.StayLynfLoadingBanner
import com.nuvi.staylynf.core.designsystem.component.StayLynfOutlinedButton
import com.nuvi.staylynf.core.designsystem.component.StayLynfPrimaryButton
import com.nuvi.staylynf.core.designsystem.component.StayLynfTextField
import com.nuvi.staylynf.core.designsystem.component.rememberStayLynfPhotoCapture
import com.nuvi.staylynf.core.designsystem.theme.StayLynfNumericTextStyles
import com.nuvi.staylynf.core.designsystem.theme.StayLynfTheme
import com.nuvi.staylynf.core.model.InvoiceStatus
import com.nuvi.staylynf.core.pdf.PdfLineItem
import com.nuvi.staylynf.core.pdf.RentReceiptPdfData
import com.nuvi.staylynf.core.pdf.StayLynfPdfGenerator
import com.nuvi.staylynf.tenant.ui.home.ResidentHomeViewModel
import com.nuvi.staylynf.tenant.ui.home.ResidentInvoiceUi
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Figma Frames `1:1888` (Resident Bills & Receipts) & `1:1977` (Pay Rent via UPI Sheet).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResidentBillsScreen(
    viewModel: ResidentHomeViewModel,
    pdfGenerator: StayLynfPdfGenerator,
    initialPayInvoice: ResidentInvoiceUi? = null,
    onClearInitialPayInvoice: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val semantic = StayLynfTheme.semanticColors
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var paySheetInvoice by remember(initialPayInvoice) { mutableStateOf(initialPayInvoice) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .statusBarsPadding(),
            ) {
                Text(
                    text = "Bills & Receipts",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                )
                HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)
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
            if (uiState.isSyncing) {
                StayLynfLoadingBanner(label = "Refreshing your bills...")
            }
            uiState.syncError?.let { err ->
                StayLynfErrorBanner(message = err, onRetry = viewModel::refresh)
            }

            if (uiState.invoices.isEmpty()) {
                StayLynfCard(modifier = Modifier.fillMaxWidth()) {
                    Text("No bills generated yet", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Your monthly rent & sub-meter electricity breakdown will show up here as soon as your PG owner publishes them.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                val current = uiState.currentInvoice!!
                StayLynfCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(current.billingMonth, style = MaterialTheme.typography.titleLarge)
                        val (label, tone) = when (current.status) {
                            InvoiceStatus.PAID -> "Paid" to StatusTone.PAID
                            InvoiceStatus.PENDING_VERIFICATION -> "UPI Pending" to StatusTone.PARTIAL
                            InvoiceStatus.OVERDUE -> "Overdue" to StatusTone.OVERDUE
                            InvoiceStatus.PARTIAL -> "Partial" to StatusTone.PARTIAL
                            InvoiceStatus.DUE -> "Due" to StatusTone.OVERDUE
                        }
                        StatusPill(label, tone)
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    current.items.forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                            MoneyText(
                                amount = item.amount,
                                style = StayLynfNumericTextStyles.NumericMd,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Total", style = MaterialTheme.typography.titleMedium)
                        MoneyText(
                            amount = current.totalAmount,
                            style = StayLynfNumericTextStyles.NumericLg,
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    if (current.remainingDue > 0 && current.status != InvoiceStatus.PAID) {
                        StayLynfPrimaryButton(
                            text = "Pay Now via UPI",
                            leadingIcon = Icons.Outlined.AccountBalanceWallet,
                            onClick = { paySheetInvoice = current },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        StayLynfOutlinedButton(
                            text = "Download / Share PDF Receipt",
                            leadingIcon = Icons.Outlined.PictureAsPdf,
                            onClick = {
                                val file = pdfGenerator.generateRentReceipt(
                                    RentReceiptPdfData(
                                        receiptId = "SL-${current.id.take(6).uppercase()}",
                                        propertyName = uiState.propertyName,
                                        propertyAddress = uiState.propertyCity,
                                        billingMonth = current.billingMonth,
                                        tenantName = uiState.residentName,
                                        roomAndBed = uiState.roomAndBedLabel,
                                        items = current.items.map { PdfLineItem(it.label, it.amount) },
                                        totalAmount = current.totalAmount,
                                        paidAmount = current.paidAmount,
                                        paymentModesSummary = "UPI / Cash",
                                        generatedDateLabel = SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date()),
                                    ),
                                )
                                shareTenantPdfFile(context, file, "Share Rent Receipt PDF")
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                if (uiState.pastInvoices.isNotEmpty()) {
                    Text("Past Receipts", style = MaterialTheme.typography.titleMedium)
                    uiState.pastInvoices.forEach { past ->
                        StayLynfCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(past.billingMonth, style = MaterialTheme.typography.titleMedium)
                                    MoneyText(
                                        amount = past.totalAmount,
                                        style = StayLynfNumericTextStyles.NumericMd,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        val file = pdfGenerator.generateRentReceipt(
                                            RentReceiptPdfData(
                                                receiptId = "SL-${past.id.take(6).uppercase()}",
                                                propertyName = uiState.propertyName,
                                                propertyAddress = uiState.propertyCity,
                                                billingMonth = past.billingMonth,
                                                tenantName = uiState.residentName,
                                                roomAndBed = uiState.roomAndBedLabel,
                                                items = past.items.map { PdfLineItem(it.label, it.amount) },
                                                totalAmount = past.totalAmount,
                                                paidAmount = past.paidAmount,
                                                paymentModesSummary = "Verified",
                                                generatedDateLabel = past.dueDate,
                                            ),
                                        )
                                        shareTenantPdfFile(context, file, "Share Rent Receipt PDF")
                                    },
                                ) {
                                    Icon(
                                        Icons.Outlined.PictureAsPdf,
                                        contentDescription = "Download PDF",
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Figma Frame `1:1977` — Pay Rent via UPI Bottom Sheet
    val invoiceForPay = paySheetInvoice
    if (invoiceForPay != null) {
        PayRentUpiBottomSheet(
            invoice = invoiceForPay,
            propertyName = uiState.propertyName,
            ownerUpiId = uiState.ownerUpiId,
            onDismiss = {
                paySheetInvoice = null
                onClearInitialPayInvoice()
            },
            onSubmitProof = { utr, proofUri ->
                viewModel.submitUpiProof(invoiceForPay, utr, proofUri)
                paySheetInvoice = null
                onClearInitialPayInvoice()
                scope.launch {
                    snackbarHostState.showSnackbar("UPI proof submitted for Owner approval")
                }
            },
            onUpiLaunchError = { msg ->
                scope.launch { snackbarHostState.showSnackbar(msg) }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PayRentUpiBottomSheet(
    invoice: ResidentInvoiceUi,
    propertyName: String,
    ownerUpiId: String?,
    onDismiss: () -> Unit,
    onSubmitProof: (utr: String, proofUri: String?) -> Unit,
    onUpiLaunchError: (String) -> Unit,
) {
    val context = LocalContext.current
    val semantic = StayLynfTheme.semanticColors
    var selectedApp by remember { mutableStateOf("GPay") }
    var utrText by remember { mutableStateOf("") }
    var utrError by remember { mutableStateOf<String?>(null) }
    var proofPhotoUri by remember { mutableStateOf<Uri?>(null) }

    val proofCapture = rememberStayLynfPhotoCapture(
        title = "UPI Payment Screenshot",
        onPhotoSelected = { uri -> proofPhotoUri = uri },
        onError = onUpiLaunchError,
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Pay ₹${invoice.remainingDue.toInt()} to $propertyName",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = if (!ownerUpiId.isNullOrBlank()) {
                            "UPI ID: $ownerUpiId (0% convenience fee)"
                        } else {
                            "Ask your PG owner for their UPI ID (0% fee)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close")
                }
            }

            // Step 1: Open UPI App
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(1.dp, semantic.cardBorder),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("1. Open your UPI app", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("GPay", "PhonePe", "Paytm").forEach { app ->
                            val selected = app == selectedApp
                            Surface(
                                onClick = { selectedApp = app },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) semantic.mintTeal else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else semantic.cardBorder,
                                ),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    text = app,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                                )
                            }
                        }
                    }

                    StayLynfPrimaryButton(
                        text = "Open UPI App to Pay ₹${invoice.remainingDue.toInt()}",
                        leadingIcon = Icons.Outlined.AccountBalanceWallet,
                        onClick = {
                            if (ownerUpiId.isNullOrBlank()) {
                                onUpiLaunchError("Owner UPI ID not configured yet. Pay manually and enter UTR below.")
                            } else {
                                val upiUri = Uri.Builder()
                                    .scheme("upi")
                                    .authority("pay")
                                    .appendQueryParameter("pa", ownerUpiId)
                                    .appendQueryParameter("pn", propertyName)
                                    .appendQueryParameter("am", String.format(Locale.US, "%.2f", invoice.remainingDue))
                                    .appendQueryParameter("cu", "INR")
                                    .appendQueryParameter("tn", "StayLynf Rent ${invoice.billingMonth}")
                                    .build()
                                val intent = Intent(Intent.ACTION_VIEW, upiUri)
                                runCatching {
                                    context.startActivity(Intent.createChooser(intent, "Pay with $selectedApp"))
                                }.onFailure {
                                    onUpiLaunchError("No UPI app found on this device.")
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // Step 2: Confirm Payment for Owner (UTR + Screenshot)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(1.dp, semantic.cardBorder),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("2. Confirm Payment for Owner", style = MaterialTheme.typography.titleSmall)
                    StayLynfTextField(
                        value = utrText,
                        onValueChange = {
                            utrText = it.filter { ch -> ch.isLetterOrDigit() }.take(24)
                            utrError = null
                        },
                        label = "UPI Reference / UTR Number",
                        placeholder = "e.g., 434298112001",
                        errorText = utrError,
                    )

                    Surface(
                        onClick = { proofCapture.openChooser() },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, semantic.cardBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            val uri = proofPhotoUri
                            if (uri != null) {
                                CapturedPhotoThumbnail(uri = uri, size = 44.dp)
                                Text(
                                    "Payment screenshot attached ✓ (tap to change)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = semantic.paid,
                                )
                            } else {
                                Icon(
                                    Icons.Outlined.CameraAlt,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    "Attach UPI Screenshot (Optional)",
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }
                    }

                    StayLynfPrimaryButton(
                        text = "Submit Proof for Owner Approval",
                        onClick = {
                            if (utrText.trim().length < 6) {
                                utrError = "Enter at least 6 characters of your UPI UTR / Ref ID"
                            } else {
                                onSubmitProof(utrText.trim(), proofPhotoUri?.toString())
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
