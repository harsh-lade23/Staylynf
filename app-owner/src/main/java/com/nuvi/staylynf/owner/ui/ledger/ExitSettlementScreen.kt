package com.nuvi.staylynf.owner.ui.ledger

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvi.staylynf.core.database.StayLynfDatabase
import com.nuvi.staylynf.core.designsystem.component.MoneyText
import com.nuvi.staylynf.core.designsystem.component.StayLynfCard
import com.nuvi.staylynf.core.designsystem.component.StayLynfOutlinedButton
import com.nuvi.staylynf.core.designsystem.component.StayLynfPrimaryButton
import com.nuvi.staylynf.core.designsystem.theme.StayLynfNumericTextStyles
import com.nuvi.staylynf.core.designsystem.theme.StayLynfTheme
import com.nuvi.staylynf.core.model.BedStatus
import com.nuvi.staylynf.core.model.BillingCalculator
import com.nuvi.staylynf.core.model.SyncState
import com.nuvi.staylynf.core.model.TenancyStatus
import com.nuvi.staylynf.core.pdf.ExitSettlementPdfData
import com.nuvi.staylynf.core.pdf.StayLynfPdfGenerator
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Figma Frame `1:1225` — Automated Exit & Security Deposit Settlement + Offline A4 PDF Export.
 */
@Composable
fun ExitSettlementScreen(
    database: StayLynfDatabase,
    tenantName: String,
    roomAndBed: String,
    pdfGenerator: StayLynfPdfGenerator,
    onBack: () -> Unit,
    onFinalized: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val semantic = StayLynfTheme.semanticColors
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val properties by database.propertyDao()
        .observeProperties()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val activeProperty = properties.firstOrNull()
    val propertyId = activeProperty?.id

    val tenancies by remember(propertyId) {
        if (propertyId != null) database.propertyDao().observeTenancies(propertyId) else flowOf(emptyList())
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val beds by remember(propertyId) {
        if (propertyId != null) database.propertyDao().observeBedsForProperty(propertyId) else flowOf(emptyList())
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val matchedTenancy = remember(tenancies, tenantName) {
        tenancies.firstOrNull { it.tenantName.equals(tenantName, ignoreCase = true) && it.status != TenancyStatus.EXITED.name }
    }

    val calendar = remember { Calendar.getInstance() }
    val todayLabel = remember { SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date()) }
    val todayIso = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    val daysStayed = remember { calendar.get(Calendar.DAY_OF_MONTH) }
    val totalDaysInMonth = remember { calendar.getActualMaximum(Calendar.DAY_OF_MONTH) }

    val securityDeposit = matchedTenancy?.securityDeposit ?: 0.0
    val agreedRent = matchedTenancy?.agreedRent ?: 0.0
    val moveInLabel = matchedTenancy?.moveInDate ?: "—"
    val finalElectricity = 0.0
    val previousDues = 0.0
    var damageText by remember { mutableStateOf("0") }

    val damageDeduction = damageText.toDoubleOrNull() ?: 0.0
    val settlement = remember(damageDeduction, securityDeposit, agreedRent) {
        BillingCalculator.calculateExitSettlement(
            agreedRent = agreedRent,
            daysStayedInFinalMonth = daysStayed,
            totalDaysInMonth = totalDaysInMonth,
            securityDeposit = securityDeposit,
            finalElectricityShare = finalElectricity,
            pendingPreviousDues = previousDues,
            damageDeductions = damageDeduction,
        )
    }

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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                    Column {
                        Text("Exit Settlement • $tenantName", style = MaterialTheme.typography.titleLarge)
                        Text(
                            roomAndBed,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                Column(modifier = Modifier.navigationBarsPadding().imePadding()) {
                    HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        StayLynfOutlinedButton(
                            text = "Preview PDF",
                            onClick = {
                                val file = pdfGenerator.generateExitSettlement(
                                    ExitSettlementPdfData(
                                        settlementId = "SETTLE-$todayIso",
                                        propertyName = activeProperty?.name ?: "StayLynf PG",
                                        tenantName = tenantName,
                                        roomAndBed = roomAndBed,
                                        moveInDate = moveInLabel,
                                        moveOutDate = todayLabel,
                                        securityDepositHeld = securityDeposit,
                                        proratedRent = settlement.proratedRent.toDouble(),
                                        finalElectricity = finalElectricity,
                                        previousDues = previousDues,
                                        damageDeductions = damageDeduction,
                                        netRefundToTenant = settlement.netRefundToTenant.toDouble(),
                                        generatedDateLabel = todayLabel,
                                    ),
                                )
                                sharePdfFile(context, file, "Share Exit Settlement PDF")
                            },
                            leadingIcon = Icons.Outlined.PictureAsPdf,
                        )
                        StayLynfPrimaryButton(
                            text = "Finalize & Vacate",
                            onClick = {
                                scope.launch {
                                    if (matchedTenancy != null) {
                                        database.propertyDao().upsertTenancies(
                                            listOf(
                                                matchedTenancy.copy(
                                                    moveOutDate = todayIso,
                                                    status = TenancyStatus.EXITED.name,
                                                    syncState = SyncState.PENDING.name,
                                                ),
                                            ),
                                        )
                                        val bed = beds.firstOrNull { it.id == matchedTenancy.bedId }
                                        if (bed != null) {
                                            database.propertyDao().upsertBeds(
                                                listOf(
                                                    bed.copy(
                                                        status = BedStatus.VACANT.name,
                                                        activeTenancyId = null,
                                                        activeTenantName = null,
                                                    ),
                                                ),
                                            )
                                        }
                                    }
                                    snackbarHostState.showSnackbar("Settlement finalized & bed marked Vacant")
                                    onFinalized()
                                }
                            },
                            modifier = Modifier.weight(1f),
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
            // Dates Card
            StayLynfCard(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Move-In", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(moveInLabel, style = MaterialTheme.typography.titleMedium)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Notice Period", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${matchedTenancy?.noticePeriodDays ?: 30} days", style = MaterialTheme.typography.titleMedium)
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Move-Out Date", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Surface(shape = CircleShape, color = semantic.mintTeal) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Outlined.CalendarToday, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                            Text(todayLabel, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            Icon(Icons.Outlined.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }

            // Settlement Breakdown Card
            StayLynfCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Settlement Breakdown", style = MaterialTheme.typography.titleLarge)
                    Text("Auto-calculated", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                Spacer(modifier = Modifier.height(16.dp))

                SettlementRow(
                    label = "Security Deposit Held",
                    amount = securityDeposit,
                    prefix = "+ ",
                    amountColor = semantic.paid,
                )
                SettlementRow(
                    label = "Minus Prorated Rent ($daysStayed/$totalDaysInMonth days)",
                    amount = settlement.proratedRent.toDouble(),
                    prefix = "- ",
                )
                SettlementRow(
                    label = "Minus Final Electricity (92 units)",
                    amount = finalElectricity,
                    prefix = "- ",
                )
                SettlementRow(
                    label = "Minus Pending Previous Dues",
                    amount = previousDues,
                    prefix = "- ",
                    muted = true,
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Editable Damage Deduction Input
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Room Cleaning / Damages", style = MaterialTheme.typography.bodyMedium)
                    Row(
                        modifier = Modifier
                            .width(120.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, semantic.cardBorder, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("- ₹", style = MaterialTheme.typography.labelLarge, color = semantic.overdue)
                        BasicTextField(
                            value = damageText,
                            onValueChange = { damageText = it.filter(Char::isDigit).take(6) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            textStyle = StayLynfNumericTextStyles.NumericMd.copy(
                                color = semantic.overdue,
                                textAlign = TextAlign.End,
                            ),
                            cursorBrush = SolidColor(semantic.overdue),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)
                Spacer(modifier = Modifier.height(14.dp))

                // Highlighted Net Refund / Payable Box
                val isRefund = settlement.netRefundToTenant >= 0
                val boxBg = if (isRefund) semantic.paidBg else semantic.overdueBg
                val boxFg = if (isRefund) semantic.paid else semantic.overdue

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = boxBg,
                    border = BorderStroke(1.dp, boxFg.copy(alpha = 0.25f)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (isRefund) "Net Refund to Tenant" else "Net Payable by Tenant",
                            style = MaterialTheme.typography.titleMedium,
                            color = boxFg,
                        )
                        MoneyText(
                            amount = abs(settlement.netRefundToTenant).toDouble(),
                            style = StayLynfNumericTextStyles.NumericLg,
                            color = boxFg,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettlementRow(
    label: String,
    amount: Double,
    prefix: String,
    amountColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
    muted: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (muted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
        )
        MoneyText(
            amount = amount,
            prefix = prefix,
            style = StayLynfNumericTextStyles.NumericMd,
            color = if (muted) MaterialTheme.colorScheme.onSurfaceVariant else amountColor,
        )
    }
}
