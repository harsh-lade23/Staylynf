package com.nuvi.staylynf.owner.ui.rooms

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvi.staylynf.core.designsystem.component.MoneyText
import com.nuvi.staylynf.core.designsystem.component.StatusDot
import com.nuvi.staylynf.core.designsystem.component.StatusPill
import com.nuvi.staylynf.core.designsystem.component.StatusTone
import com.nuvi.staylynf.core.designsystem.component.StayLynfCard
import com.nuvi.staylynf.core.designsystem.component.StayLynfPrimaryButton
import com.nuvi.staylynf.core.designsystem.component.StayLynfTextField
import com.nuvi.staylynf.core.designsystem.theme.StayLynfNumericTextStyles
import com.nuvi.staylynf.core.designsystem.theme.StayLynfTheme
import com.nuvi.staylynf.core.model.BedStatus

@Composable
fun RoomsRoute(
    viewModel: RoomsViewModel,
    onRoomClick: (roomId: String) -> Unit,
    onAddTenantClick: (roomId: String, bedId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showAddRoomDialog by remember { mutableStateOf(false) }

    RoomsScreen(
        uiState = uiState,
        onSelectFloor = viewModel::selectFloor,
        onSelectBedFilter = viewModel::selectBedFilter,
        onRoomClick = onRoomClick,
        onAddRoomClick = { showAddRoomDialog = true },
        onAddTenantFabClick = {
            // Jump directly to first vacant bed if available
            val firstVacantRoom = uiState.allRooms.firstOrNull { it.vacantCount > 0 }
            val firstVacantBed = firstVacantRoom?.beds?.firstOrNull { it.status == BedStatus.VACANT }
            if (firstVacantRoom != null && firstVacantBed != null) {
                onAddTenantClick(firstVacantRoom.id, firstVacantBed.id)
            } else {
                showAddRoomDialog = true
            }
        },
        modifier = modifier,
    )

    if (showAddRoomDialog) {
        AddRoomDialog(
            defaultFloor = if (uiState.selectedFloor == "All") "Floor 1" else uiState.selectedFloor,
            onDismiss = { showAddRoomDialog = false },
            onSave = { number, floor, isAc, beds, rent ->
                viewModel.addRoom(number, floor, isAc, beds, rent)
                showAddRoomDialog = false
            },
        )
    }
}

/**
 * Figma Frame `1:430` — Rooms & Beds Visual Floor Map.
 */
@Composable
fun RoomsScreen(
    uiState: RoomsUiState,
    onSelectFloor: (String) -> Unit,
    onSelectBedFilter: (BedFilter) -> Unit,
    onRoomClick: (roomId: String) -> Unit,
    onAddRoomClick: () -> Unit,
    onAddTenantFabClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddTenantFabClick,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                shape = CircleShape,
                icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                text = { Text("Add Tenant", style = MaterialTheme.typography.labelLarge) },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding()),
        ) {
            // Top Bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .statusBarsPadding(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Rooms & Beds",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Surface(
                        onClick = onAddRoomClick,
                        shape = CircleShape,
                        color = StayLynfTheme.semanticColors.mintTeal,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Add Room",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = StayLynfTheme.semanticColors.cardBorder)
            }

            // Floor Selector Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                uiState.floors.forEach { floor ->
                    val selected = floor == uiState.selectedFloor
                    val label = if (floor == "All") "All (${uiState.allRooms.size})" else floor
                    Surface(
                        onClick = { onSelectFloor(floor) },
                        shape = CircleShape,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        border = if (selected) null else BorderStroke(1.dp, StayLynfTheme.semanticColors.cardBorder),
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        )
                    }
                }
            }

            // Bed Status Filter Pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BedFilterChip(
                    label = "All Beds",
                    selected = uiState.selectedBedFilter == BedFilter.ALL,
                    dotColor = null,
                    onClick = { onSelectBedFilter(BedFilter.ALL) },
                )
                BedFilterChip(
                    label = "Vacant (${uiState.totalVacantCount})",
                    selected = uiState.selectedBedFilter == BedFilter.VACANT,
                    dotColor = StayLynfTheme.semanticColors.paid,
                    onClick = { onSelectBedFilter(BedFilter.VACANT) },
                )
                BedFilterChip(
                    label = "On Notice (${uiState.totalNoticeCount})",
                    selected = uiState.selectedBedFilter == BedFilter.ON_NOTICE,
                    dotColor = StayLynfTheme.semanticColors.partial,
                    onClick = { onSelectBedFilter(BedFilter.ON_NOTICE) },
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 2-Column Visual Room Grid (or Empty State for a new PG)
            if (uiState.filteredRooms.isEmpty()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, StayLynfTheme.semanticColors.cardBorder),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = if (uiState.allRooms.isEmpty()) "No rooms added yet" else "No rooms match this filter",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = if (uiState.allRooms.isEmpty()) {
                                "Tap '+ Add Room' above to create your first room and beds."
                            } else {
                                "Try switching floor or bed status filters above."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(
                        items = uiState.filteredRooms,
                        key = { it.id },
                    ) { room ->
                        RoomGridCard(
                            room = room,
                            onClick = { onRoomClick(room.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BedFilterChip(
    label: String,
    selected: Boolean,
    dotColor: Color?,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) StayLynfTheme.semanticColors.mintTeal else MaterialTheme.colorScheme.surface,
        border = if (selected) null else BorderStroke(1.dp, StayLynfTheme.semanticColors.cardBorder),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (dotColor != null) {
                StatusDot(color = dotColor)
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun RoomGridCard(
    room: RoomUiItem,
    onClick: () -> Unit,
) {
    val semantic = StayLynfTheme.semanticColors
    StayLynfCard(onClick = onClick) {
        Text(
            text = room.roomNumber,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = room.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Visual Bed Status Icons
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            room.beds.take(4).forEach { bed ->
                val (bg, border, tint) = when (bed.status) {
                    BedStatus.VACANT -> Triple(semantic.paidBg, semantic.paid.copy(alpha = 0.4f), semantic.paid)
                    BedStatus.ON_NOTICE -> Triple(semantic.partialBg, semantic.partial.copy(alpha = 0.4f), semantic.partial)
                    BedStatus.OCCUPIED -> Triple(MaterialTheme.colorScheme.surfaceVariant, Color.Transparent, MaterialTheme.colorScheme.onSurface)
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(bg)
                        .border(1.dp, border, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Bed,
                        contentDescription = bed.status.name,
                        tint = tint,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Bottom Rent + Occupancy Pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                MoneyText(
                    amount = room.baseRent,
                    style = StayLynfNumericTextStyles.NumericSm,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "/bed",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            when {
                room.vacantCount > 0 -> StatusPill(
                    label = "${room.vacantCount} Vacant",
                    tone = StatusTone.PAID,
                    icon = null,
                )
                room.noticeCount > 0 -> StatusPill(
                    label = "${room.noticeCount} Notice",
                    tone = StatusTone.PARTIAL,
                    icon = null,
                )
                else -> StatusPill(
                    label = "Full",
                    tone = StatusTone.NEUTRAL,
                    icon = null,
                )
            }
        }
    }
}

@Composable
private fun AddRoomDialog(
    defaultFloor: String,
    onDismiss: () -> Unit,
    onSave: (roomNumber: String, floorName: String, isAc: Boolean, bedCount: Int, monthlyRent: Double) -> Unit,
) {
    var roomNumber by remember { mutableStateOf("") }
    var roomNumberError by remember { mutableStateOf<String?>(null) }
    var floorName by remember { mutableStateOf(defaultFloor) }
    var bedCountText by remember { mutableStateOf("2") }
    var rentText by remember { mutableStateOf("9500") }
    var isAc by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add New Room", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                StayLynfTextField(
                    value = roomNumber,
                    onValueChange = {
                        roomNumber = it
                        roomNumberError = null
                    },
                    label = "Room Number",
                    placeholder = "e.g., Room 202",
                    errorText = roomNumberError,
                )
                StayLynfTextField(
                    value = floorName,
                    onValueChange = { floorName = it },
                    label = "Floor / Wing",
                    placeholder = "e.g., Floor 2",
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StayLynfTextField(
                        value = bedCountText,
                        onValueChange = { bedCountText = it.filter(Char::isDigit).take(2) },
                        label = "Beds",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    StayLynfTextField(
                        value = rentText,
                        onValueChange = { rentText = it.filter(Char::isDigit) },
                        label = "Rent / bed (₹)",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1.4f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("AC Room", style = MaterialTheme.typography.titleMedium)
                    Switch(checked = isAc, onCheckedChange = { isAc = it })
                }
            }
        },
        confirmButton = {
            StayLynfPrimaryButton(
                text = "Save Room",
                onClick = {
                    val number = roomNumber.trim()
                    if (number.isEmpty()) {
                        roomNumberError = "Please enter a room number (e.g., Room 101)"
                        return@StayLynfPrimaryButton
                    }
                    val beds = (bedCountText.toIntOrNull() ?: 2).coerceIn(1, 10)
                    val rent = rentText.toDoubleOrNull() ?: 9500.0
                    onSave(number, floorName.trim().ifEmpty { "Floor 1" }, isAc, beds, rent)
                },
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
