package com.nuvi.staylynf.tenant.ui.profile

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvi.staylynf.core.auth.StayLynfAuthManager
import com.nuvi.staylynf.core.database.StayLynfDatabase
import com.nuvi.staylynf.core.designsystem.component.MoneyText
import com.nuvi.staylynf.core.designsystem.component.StayLynfCard
import com.nuvi.staylynf.core.designsystem.component.StayLynfOutlinedButton
import com.nuvi.staylynf.core.designsystem.theme.StayLynfNumericTextStyles
import com.nuvi.staylynf.core.designsystem.theme.StayLynfTheme
import com.nuvi.staylynf.core.model.BillingCalculator
import com.nuvi.staylynf.tenant.data.TenantSyncRepository
import kotlinx.coroutines.launch
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Figma Frame `1:1618` — Resident My PG, Wi-Fi Copy, House Rules & Live Move-Out Deposit Refund Estimator.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResidentMyPgScreen(
    authManager: StayLynfAuthManager,
    database: StayLynfDatabase,
    syncRepository: TenantSyncRepository,
    onLoggedOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val semantic = StayLynfTheme.semanticColors
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val properties by database.propertyDao()
        .observeProperties()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val activeProperty = properties.firstOrNull()
    val activeStay by database.propertyDao()
        .observeActiveResidentStay()
        .collectAsStateWithLifecycle(initialValue = null)
    val currentUser by authManager.currentUser.collectAsStateWithLifecycle()

    var showEstimatorSheet by remember { mutableStateOf(false) }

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
                    text = "My PG & Profile",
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
            // PG Stay Overview Card
            StayLynfCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        Icons.Outlined.Apartment,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Column {
                        Text(
                            text = activeProperty?.name ?: "My PG",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = listOfNotNull(
                                activeStay?.roomNumber?.takeIf { it.isNotBlank() },
                                activeStay?.bedLabel?.takeIf { it.isNotBlank() },
                                activeProperty?.city?.takeIf { it.isNotBlank() },
                            ).joinToString(" • "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)
                Spacer(modifier = Modifier.height(12.dp))

                Row(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Monthly Rent", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        MoneyText(
                            amount = activeStay?.agreedRent ?: 0.0,
                            style = StayLynfNumericTextStyles.NumericMd,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Security Deposit Held", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        MoneyText(
                            amount = activeStay?.securityDeposit ?: 0.0,
                            style = StayLynfNumericTextStyles.NumericMd,
                            color = semantic.paid,
                        )
                    }
                }

                // Wi-Fi Copy Row (shown when owner configured Wi-Fi)
                val wifiName = activeProperty?.wifiName?.takeIf { it.isNotBlank() }
                val wifiPass = activeProperty?.wifiPassword?.takeIf { it.isNotBlank() }
                if (wifiName != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        onClick = {
                            val toCopy = wifiPass ?: wifiName
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("PG Wi-Fi", toCopy))
                            scope.launch { snackbarHostState.showSnackbar("Wi-Fi password copied ✓") }
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = semantic.mintTeal,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Outlined.Wifi, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "Wi-Fi: $wifiName",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                            Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            // House Rules Card
            activeProperty?.houseRules?.takeIf { it.isNotBlank() }?.let { rules ->
                StayLynfCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Outlined.Gavel, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Text("House Rules", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = rules,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Planning to Move Out? — Live Deposit Refund Estimator Card
            StayLynfCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Outlined.Calculate, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Text("Planning to Move Out?", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Preview your prorated final-month rent and estimated security deposit refund before giving notice.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(12.dp))
                StayLynfOutlinedButton(
                    text = "Estimate Deposit Refund →",
                    onClick = { showEstimatorSheet = true },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // Privacy & Account Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, semantic.cardBorder),
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(Icons.Outlined.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Privacy & Account", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = currentUser?.email ?: currentUser?.phoneNumber ?: "Zero intrusive permissions requested",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                scope.launch {
                                    syncRepository.clearLocalSessionAndSignOut()
                                    onLoggedOut()
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Outlined.Logout,
                            contentDescription = null,
                            tint = semantic.overdue,
                            modifier = Modifier.size(20.dp),
                        )
                        Text("Log Out", style = MaterialTheme.typography.titleMedium, color = semantic.overdue)
                    }
                }
            }
        }
    }

    if (showEstimatorSheet) {
        val totalDays = remember { Calendar.getInstance().getActualMaximum(Calendar.DAY_OF_MONTH) }
        var moveOutDay by remember { mutableFloatStateOf((totalDays / 2f).coerceAtLeast(1f)) }
        val deposit = activeStay?.securityDeposit ?: 0.0
        val rent = activeStay?.agreedRent ?: 0.0
        val settlement = remember(moveOutDay, deposit, rent) {
            BillingCalculator.calculateExitSettlement(
                agreedRent = rent,
                daysStayedInFinalMonth = moveOutDay.roundToInt(),
                totalDaysInMonth = totalDays,
                securityDeposit = deposit,
                finalElectricityShare = 0.0,
                pendingPreviousDues = 0.0,
                damageDeductions = 0.0,
            )
        }

        ModalBottomSheet(
            onDismissRequest = { showEstimatorSheet = false },
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Move-Out Refund Estimator", style = MaterialTheme.typography.titleLarge)
                    IconButton(onClick = { showEstimatorSheet = false }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close")
                    }
                }

                Text(
                    text = "If you move out on Day ${moveOutDay.roundToInt()} of $totalDays:",
                    style = MaterialTheme.typography.labelLarge,
                )
                Slider(
                    value = moveOutDay,
                    onValueChange = { moveOutDay = it },
                    valueRange = 1f..totalDays.toFloat(),
                    steps = (totalDays - 2).coerceAtLeast(0),
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Security Deposit Held", style = MaterialTheme.typography.bodyMedium)
                    MoneyText(amount = deposit, prefix = "+ ", style = StayLynfNumericTextStyles.NumericMd, color = semantic.paid)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Prorated Rent (${moveOutDay.roundToInt()}/$totalDays days)", style = MaterialTheme.typography.bodyMedium)
                    MoneyText(amount = settlement.proratedRent.toDouble(), prefix = "- ", style = StayLynfNumericTextStyles.NumericMd)
                }

                val isRefund = settlement.netRefundToTenant >= 0
                val fg = if (isRefund) semantic.paid else semantic.overdue
                val bg = if (isRefund) semantic.paidBg else semantic.overdueBg

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = bg,
                    border = BorderStroke(1.dp, fg.copy(alpha = 0.25f)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (isRefund) "Estimated Refund" else "Estimated Payable",
                            style = MaterialTheme.typography.titleMedium,
                            color = fg,
                        )
                        MoneyText(
                            amount = abs(settlement.netRefundToTenant).toDouble(),
                            style = StayLynfNumericTextStyles.NumericLg,
                            color = fg,
                        )
                    }
                }

                Text(
                    text = "Note: Final settlement also adjusts actual sub-meter electricity and any pending dues.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}
