package com.nuvi.staylynf.owner.ui.ledger

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.KeyboardArrowDown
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.nuvi.staylynf.core.designsystem.component.MoneyText
import com.nuvi.staylynf.core.designsystem.component.StatusPill
import com.nuvi.staylynf.core.designsystem.component.StatusTone
import com.nuvi.staylynf.core.designsystem.component.StayLynfCard
import com.nuvi.staylynf.core.designsystem.component.StayLynfPrimaryButton
import com.nuvi.staylynf.core.designsystem.theme.StayLynfNumericTextStyles
import com.nuvi.staylynf.core.designsystem.theme.StayLynfTheme
import com.nuvi.staylynf.core.model.BillingCalculator
import kotlinx.coroutines.launch

/**
 * Figma Frame `1:1133` — Sub-Meter Electricity Billing with live offline day-prorated split preview.
 */
@Composable
fun ElectricityBillingScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = StayLynfTheme.semanticColors
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val floors = listOf("Floor 1", "Floor 2", "Floor 3")
    var selectedFloor by remember { mutableStateOf("Floor 1") }
    val previousReading = 1420.0
    val ratePerUnit = 9.5
    var currentReadingText by remember { mutableStateOf("1610") }
    var room101Applied by remember { mutableStateOf(false) }

    val occupants = remember {
        listOf(
            "Aarav Mehta" to BillingCalculator.OccupantStaySlice("aarav", 31),
            "Vikram Joshi" to BillingCalculator.OccupantStaySlice("vikram", 15),
        )
    }

    val currentReading = currentReadingText.toDoubleOrNull() ?: previousReading
    val splitResult = remember(currentReading) {
        if (currentReading >= previousReading) {
            BillingCalculator.calculateElectricitySplit(
                previousReading = previousReading,
                currentReading = currentReading,
                ratePerUnit = ratePerUnit,
                occupants = occupants.map { it.second },
            )
        } else {
            null
        }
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
                        Text("Electricity Readings", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Rate: ₹9.50 / unit • Dec 2026",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Floor Filter Pills
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                floors.forEach { floor ->
                    val selected = floor == selectedFloor
                    Surface(
                        onClick = { selectedFloor = floor },
                        shape = CircleShape,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        border = if (selected) null else BorderStroke(1.dp, semantic.cardBorder),
                    ) {
                        Text(
                            text = floor,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        )
                    }
                }
            }

            // Expanded Room 101 Card
            StayLynfCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("Room 101", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "AC • 2 Tenants",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Surface(
                        onClick = {
                            scope.launch { snackbarHostState.showSnackbar("Meter photo camera attaches via R2 upload") }
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = semantic.mintTeal,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text("Snap Meter Photo", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Previous vs Current Reading Inputs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Previous (kWh)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                        ) {
                            Text("1,420", style = StayLynfNumericTextStyles.NumericMd, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Current Reading", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        BasicTextField(
                            value = currentReadingText,
                            onValueChange = { currentReadingText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            textStyle = StayLynfNumericTextStyles.NumericMd.copy(color = MaterialTheme.colorScheme.onSurface),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (splitResult == null) {
                    Text(
                        text = "Current reading must be ≥ 1,420 kWh",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else {
                    // Live Calculation Banner
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(semantic.mintTeal)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Outlined.Bolt, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Text(
                            text = "${splitResult.totalUnits.toInt()} units × ₹9.50 = ₹${splitResult.totalCost} total",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Auto-prorated split preview card
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        border = BorderStroke(1.dp, semantic.cardBorder),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("Auto-prorated split preview", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("By days stayed", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            occupants.forEach { (name, slice) ->
                                val share = splitResult.shares.firstOrNull { it.tenancyId == slice.tenancyId }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("$name (${slice.daysStayed} days)", style = MaterialTheme.typography.bodyMedium)
                                    MoneyText(
                                        amount = (share?.amount ?: 0).toDouble(),
                                        style = StayLynfNumericTextStyles.NumericMd,
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        StayLynfPrimaryButton(
                            text = if (room101Applied) "Applied to Dec Bills ✓" else "Apply to Dec Bills ✓",
                            onClick = {
                                room101Applied = true
                                scope.launch {
                                    snackbarHostState.showSnackbar("Room 101 split (₹${splitResult.totalCost}) saved offline & queued for sync")
                                }
                            },
                        )
                    }
                }
            }

            // Collapsed Room Cards
            CollapsedMeterRow(roomName = "Room 102", statusLabel = "Pending Entry", tone = StatusTone.PARTIAL)
            CollapsedMeterRow(roomName = "Room 103", statusLabel = "Done ✓ (₹1,140)", tone = StatusTone.PAID)
        }
    }
}

@Composable
private fun CollapsedMeterRow(
    roomName: String,
    statusLabel: String,
    tone: StatusTone,
) {
    StayLynfCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(roomName, style = MaterialTheme.typography.titleMedium)
                StatusPill(label = statusLabel, tone = tone, icon = null)
            }
            Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
