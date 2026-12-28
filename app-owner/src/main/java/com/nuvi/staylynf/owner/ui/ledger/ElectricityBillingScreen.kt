package com.nuvi.staylynf.owner.ui.ledger

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.KeyboardArrowUp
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
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvi.staylynf.core.database.StayLynfDatabase
import com.nuvi.staylynf.core.database.entity.InvoiceItemEntity
import com.nuvi.staylynf.core.database.entity.MeterReadingEntity
import com.nuvi.staylynf.core.database.entity.SyncOutboxEntity
import com.nuvi.staylynf.core.designsystem.component.CapturedPhotoThumbnail
import com.nuvi.staylynf.core.designsystem.component.MoneyText
import com.nuvi.staylynf.core.designsystem.component.StatusPill
import com.nuvi.staylynf.core.designsystem.component.StatusTone
import com.nuvi.staylynf.core.designsystem.component.StayLynfCard
import com.nuvi.staylynf.core.designsystem.component.StayLynfPrimaryButton
import com.nuvi.staylynf.core.designsystem.component.rememberStayLynfPhotoCapture
import com.nuvi.staylynf.core.designsystem.theme.StayLynfNumericTextStyles
import com.nuvi.staylynf.core.designsystem.theme.StayLynfTheme
import com.nuvi.staylynf.core.model.BillingCalculator
import com.nuvi.staylynf.core.model.InvoiceItemType
import com.nuvi.staylynf.core.model.SyncState
import com.nuvi.staylynf.owner.data.OwnerSyncRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale
import java.util.UUID

/**
 * Figma Frame `1:1133` — Sub-Meter Electricity Billing wired 100% to Room SSOT + real Camera/Gallery capture.
 */
@Composable
fun ElectricityBillingScreen(
    database: StayLynfDatabase,
    syncRepository: OwnerSyncRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = StayLynfTheme.semanticColors
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val properties by database.propertyDao()
        .observeProperties()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val activeProperty = properties.firstOrNull()
    val propertyId = activeProperty?.id
    val ratePerUnit = activeProperty?.electricityRatePerUnit ?: 9.5
    val monthKey = remember { syncRepository.currentBillingMonthKey() }
    val monthLabel = remember { syncRepository.currentBillingMonthLabel() }

    val floors by remember(propertyId) {
        if (propertyId != null) database.propertyDao().observeFloors(propertyId) else flowOf(emptyList())
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val rooms by remember(propertyId) {
        if (propertyId != null) database.propertyDao().observeRooms(propertyId) else flowOf(emptyList())
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val beds by remember(propertyId) {
        if (propertyId != null) database.propertyDao().observeBedsForProperty(propertyId) else flowOf(emptyList())
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val tenancies by remember(propertyId) {
        if (propertyId != null) database.propertyDao().observeTenancies(propertyId) else flowOf(emptyList())
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val savedReadings by remember(propertyId, monthKey) {
        if (propertyId != null) database.billingDao().observeMeterReadings(propertyId, monthKey) else flowOf(emptyList())
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val floorNames = remember(floors) { listOf("All") + floors.map { it.name }.distinct() }
    var selectedFloor by remember { mutableStateOf("All") }
    var expandedRoomId by remember { mutableStateOf<String?>(null) }

    val previousInputs = remember { mutableStateMapOf<String, String>() }
    val currentInputs = remember { mutableStateMapOf<String, String>() }
    val meterPhotoUris = remember { mutableStateMapOf<String, Uri>() }
    var activePhotoRoomId by remember { mutableStateOf<String?>(null) }

    val meterPhotoCapture = rememberStayLynfPhotoCapture(
        title = "Sub-Meter Reading Photo",
        onPhotoSelected = { uri ->
            activePhotoRoomId?.let { roomId ->
                meterPhotoUris[roomId] = uri
            }
        },
        onError = { msg ->
            scope.launch { snackbarHostState.showSnackbar(msg) }
        },
    )

    val floorNameById = remember(floors) { floors.associate { it.id to it.name } }
    val filteredRooms = remember(rooms, selectedFloor, floorNameById) {
        if (selectedFloor == "All") rooms
        else rooms.filter { (floorNameById[it.floorId] ?: it.floorId) == selectedFloor }
    }
    val readingsByRoom = remember(savedReadings) { savedReadings.associateBy { it.roomId } }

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
                            "Rate: ₹${String.format(Locale.US, "%.2f", ratePerUnit)} / unit • $monthLabel",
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
            if (floorNames.size > 1) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    floorNames.forEach { floor ->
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
            }

            if (filteredRooms.isEmpty()) {
                StayLynfCard(modifier = Modifier.fillMaxWidth()) {
                    Text("No rooms to meter yet", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Add rooms and onboard tenants first — then log sub-meter kWh readings here to auto-split electricity bills.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                val effectiveExpandedId = expandedRoomId ?: filteredRooms.first().id

                filteredRooms.forEach { room ->
                    val savedReading = readingsByRoom[room.id]
                    val isExpanded = room.id == effectiveExpandedId
                    val roomBedIds = beds.filter { it.roomId == room.id }.map { it.id }.toSet()
                    val totalDaysInMonth = remember { Calendar.getInstance().getActualMaximum(Calendar.DAY_OF_MONTH) }
                    // BUG-08: Compute real days stayed in current billing month from moveInDate
                    val activeOccupants = tenancies
                        .filter { it.bedId in roomBedIds && (it.status == "ACTIVE" || it.status == "ON_NOTICE") }
                        .map { t ->
                            val days = if (t.moveInDate.startsWith(monthKey) && t.moveInDate.length == 10) {
                                val moveInDay = t.moveInDate.takeLast(2).toIntOrNull() ?: 1
                                (totalDaysInMonth - moveInDay + 1).coerceIn(1, totalDaysInMonth)
                            } else {
                                totalDaysInMonth
                            }
                            t.tenantName to BillingCalculator.OccupantStaySlice(t.id, days)
                        }

                    if (!isExpanded) {
                        StayLynfCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { expandedRoomId = room.id },
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(room.roomNumber, style = MaterialTheme.typography.titleMedium)
                                    if (savedReading != null) {
                                        val cost = ((savedReading.currentReading - savedReading.previousReading) * savedReading.ratePerUnit).toInt()
                                        StatusPill(label = "Done ✓ (₹$cost)", tone = StatusTone.PAID, icon = null)
                                    } else {
                                        StatusPill(label = "Pending Entry", tone = StatusTone.PARTIAL, icon = null)
                                    }
                                }
                                Icon(
                                    Icons.Outlined.KeyboardArrowDown,
                                    contentDescription = "Expand",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else {
                        val prevText = previousInputs[room.id]
                            ?: savedReading?.previousReading?.toInt()?.toString()
                            ?: "0"
                        val currText = currentInputs[room.id]
                            ?: savedReading?.currentReading?.toInt()?.toString()
                            ?: ""
                        val prevVal = prevText.toDoubleOrNull() ?: 0.0
                        val currVal = currText.toDoubleOrNull()
                        val photoUri = meterPhotoUris[room.id]

                        val splitResult = if (currVal != null && currVal >= prevVal && activeOccupants.isNotEmpty()) {
                            BillingCalculator.calculateElectricitySplit(
                                previousReading = prevVal,
                                currentReading = currVal,
                                ratePerUnit = ratePerUnit,
                                occupants = activeOccupants.map { it.second },
                            )
                        } else {
                            null
                        }

                        StayLynfCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(room.roomNumber, style = MaterialTheme.typography.titleLarge)
                                    Text(
                                        "${room.roomTypeName ?: "Room"} • ${activeOccupants.size} Active Tenant(s)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Surface(
                                        onClick = {
                                            activePhotoRoomId = room.id
                                            meterPhotoCapture.openChooser()
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        color = semantic.mintTeal,
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Text(
                                                text = if (photoUri != null) "Retake Photo" else "Snap Meter",
                                                style = MaterialTheme.typography.labelMedium,
                                            )
                                        }
                                    }
                                    IconButton(onClick = { expandedRoomId = null }) {
                                        Icon(Icons.Outlined.KeyboardArrowUp, contentDescription = "Collapse")
                                    }
                                }
                            }

                            if (photoUri != null) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    CapturedPhotoThumbnail(uri = photoUri, size = 48.dp)
                                    Text(
                                        text = "Sub-meter photo attached ✓",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = semantic.paid,
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Previous (kWh)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    BasicTextField(
                                        value = prevText,
                                        onValueChange = { previousInputs[room.id] = it.filter { ch -> ch.isDigit() || ch == '.' } },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        textStyle = StayLynfNumericTextStyles.NumericMd.copy(color = MaterialTheme.colorScheme.onSurface),
                                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant)
                                            .padding(horizontal = 14.dp, vertical = 14.dp),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Current Reading", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                    BasicTextField(
                                        value = currText,
                                        onValueChange = { currentInputs[room.id] = it.filter { ch -> ch.isDigit() || ch == '.' } },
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

                            when {
                                currVal == null -> {
                                    Text(
                                        text = "Enter current kWh reading to preview cost split.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                currVal < prevVal -> {
                                    Text(
                                        text = "Current reading must be ≥ ${prevVal.toInt()} kWh",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                                activeOccupants.isEmpty() -> {
                                    val units = (currVal - prevVal)
                                    val totalCost = (units * ratePerUnit).toInt()
                                    Text(
                                        text = "${units.toInt()} units × ₹$ratePerUnit = ₹$totalCost (no active tenants in this room to split).",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                splitResult != null -> {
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
                                            text = "${splitResult.totalUnits.toInt()} units × ₹$ratePerUnit = ₹${splitResult.totalCost} total",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(12.dp))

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
                                            activeOccupants.forEach { (name, slice) ->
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
                                            text = if (savedReading != null) "Update Reading ✓" else "Save Reading ✓",
                                            onClick = {
                                                if (propertyId != null) {
                                                    scope.launch {
                                                        val readingId = savedReading?.id ?: UUID.randomUUID().toString()
                                                        val now = System.currentTimeMillis()
                                                        database.billingDao().upsertMeterReadings(
                                                            listOf(
                                                                MeterReadingEntity(
                                                                    id = readingId,
                                                                    propertyId = propertyId,
                                                                    roomId = room.id,
                                                                    billingMonth = monthKey,
                                                                    previousReading = prevVal,
                                                                    currentReading = currVal,
                                                                    ratePerUnit = ratePerUnit,
                                                                    photoR2Key = photoUri?.toString(),
                                                                    recordedAtEpochMs = now,
                                                                    syncState = SyncState.PENDING.name,
                                                                ),
                                                            ),
                                                        )
                                                        // BUG-08: Also attach prorated ELECTRICITY line item to local Room invoices immediately
                                                        val monthInvoices = database.billingDao()
                                                            .observeInvoicesForMonth(propertyId, monthKey)
                                                            .first()
                                                        splitResult.shares.forEach { share ->
                                                            val inv = monthInvoices.firstOrNull { it.tenancyId == share.tenancyId }
                                                            if (inv != null && share.amount > 0) {
                                                                val elecAmount = share.amount.toDouble()
                                                                database.billingDao().upsertInvoiceItems(
                                                                    listOf(
                                                                        InvoiceItemEntity(
                                                                            id = "elec-${readingId}-${inv.id}",
                                                                            invoiceId = inv.id,
                                                                            itemType = InvoiceItemType.ELECTRICITY.name,
                                                                            label = "${room.roomNumber} Electricity (${splitResult.totalUnits.toInt()} units)",
                                                                            amount = elecAmount,
                                                                        ),
                                                                    ),
                                                                )
                                                                database.billingDao().upsertInvoices(
                                                                    listOf(
                                                                        inv.copy(
                                                                            totalAmount = inv.totalAmount + elecAmount,
                                                                            syncState = SyncState.PENDING.name,
                                                                        ),
                                                                    ),
                                                                )
                                                            }
                                                        }

                                                        val occupantDaysJson = activeOccupants.joinToString(",") { (_, slice) ->
                                                            """{"tenancyId":"${slice.tenancyId}","daysStayed":${slice.daysStayed}}"""
                                                        }
                                                        database.syncOutboxDao().enqueue(
                                                            SyncOutboxEntity(
                                                                clientMutationId = UUID.randomUUID().toString(),
                                                                entityType = "METER_READING",
                                                                entityId = readingId,
                                                                endpointPath = "/api/v1/properties/$propertyId/rooms/${room.id}/meter-readings",
                                                                httpMethod = "POST",
                                                                payloadJson = """{"billingMonth":"$monthKey","previousReading":$prevVal,"currentReading":$currVal,"ratePerUnit":$ratePerUnit,"occupantDays":[$occupantDaysJson]}""",
                                                                createdAtEpochMs = now,
                                                            ),
                                                        )
                                                        snackbarHostState.showSnackbar("${room.roomNumber} reading saved offline & queued for sync")
                                                    }
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
