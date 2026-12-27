package com.nuvi.staylynf.owner.ui.rooms

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nuvi.staylynf.core.database.StayLynfDatabase
import com.nuvi.staylynf.core.database.entity.BedEntity
import com.nuvi.staylynf.core.database.entity.RoomEntity
import com.nuvi.staylynf.core.database.entity.TenancyEntity
import com.nuvi.staylynf.core.model.BedStatus
import com.nuvi.staylynf.core.model.SyncState
import com.nuvi.staylynf.core.model.TenancyStatus
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.random.Random

enum class BedFilter {
    ALL,
    VACANT,
    ON_NOTICE,
}

@Immutable
data class BedUiItem(
    val id: String,
    val label: String,
    val status: BedStatus,
    val monthlyRent: Double,
    val tenantName: String? = null,
    val tenantPhone: String? = null,
    val moveInDate: String? = null,
    val vacatingDate: String? = null,
    val dueAmount: Double = 0.0,
)

@Immutable
data class RoomUiItem(
    val id: String,
    val roomNumber: String,
    val floorName: String,
    val subtitle: String, // e.g., "AC • 2-Sharing"
    val baseRent: Double,
    val hasSubMeter: Boolean = true,
    val lastMeterReading: String = "1,420 kWh (Dec 1)",
    val beds: ImmutableList<BedUiItem>,
) {
    val vacantCount: Int get() = beds.count { it.status == BedStatus.VACANT }
    val noticeCount: Int get() = beds.count { it.status == BedStatus.ON_NOTICE }
    val occupiedCount: Int get() = beds.count { it.status != BedStatus.VACANT }
}

@Immutable
data class RoomsUiState(
    val floors: ImmutableList<String>,
    val selectedFloor: String = "All",
    val selectedBedFilter: BedFilter = BedFilter.ALL,
    val allRooms: ImmutableList<RoomUiItem>,
) {
    val filteredRooms: ImmutableList<RoomUiItem>
        get() = allRooms
            .filter { selectedFloor == "All" || it.floorName == selectedFloor }
            .filter { room ->
                when (selectedBedFilter) {
                    BedFilter.ALL -> true
                    BedFilter.VACANT -> room.vacantCount > 0
                    BedFilter.ON_NOTICE -> room.noticeCount > 0
                }
            }
            .toImmutableList()

    val totalVacantCount: Int get() = allRooms.sumOf { it.vacantCount }
    val totalNoticeCount: Int get() = allRooms.sumOf { it.noticeCount }
}

class RoomsViewModel(
    private val database: StayLynfDatabase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(sampleInitialState())
    val uiState: StateFlow<RoomsUiState> = _uiState.asStateFlow()

    fun selectFloor(floorName: String) {
        _uiState.update { it.copy(selectedFloor = floorName) }
    }

    fun selectBedFilter(filter: BedFilter) {
        _uiState.update { it.copy(selectedBedFilter = filter) }
    }

    fun getRoomById(roomId: String): RoomUiItem? =
        _uiState.value.allRooms.firstOrNull { it.id == roomId }

    fun addRoom(
        roomNumber: String,
        floorName: String,
        isAc: Boolean,
        bedCount: Int,
        monthlyRent: Double,
    ) {
        val roomId = UUID.randomUUID().toString()
        val sharingLabel = if (bedCount == 1) "Single" else "$bedCount-Sharing"
        val subtitle = "${if (isAc) "AC" else "Non-AC"} • $sharingLabel"
        val newBeds = (0 until bedCount).map { idx ->
            BedUiItem(
                id = UUID.randomUUID().toString(),
                label = "Bed ${'A' + idx}",
                status = BedStatus.VACANT,
                monthlyRent = monthlyRent,
            )
        }.toImmutableList()

        val newRoom = RoomUiItem(
            id = roomId,
            roomNumber = roomNumber.trim(),
            floorName = floorName,
            subtitle = subtitle,
            baseRent = monthlyRent,
            beds = newBeds,
        )

        _uiState.update { state ->
            val updatedFloors = if (floorName in state.floors) {
                state.floors
            } else {
                (state.floors + floorName).toImmutableList()
            }
            state.copy(
                floors = updatedFloors,
                allRooms = (state.allRooms + newRoom).toImmutableList(),
            )
        }

        // Persist offline into Room SSOT
        viewModelScope.launch {
            database.propertyDao().upsertRooms(
                listOf(
                    RoomEntity(
                        id = roomId,
                        propertyId = "active-property",
                        floorId = floorName,
                        roomNumber = roomNumber.trim(),
                        roomTypeName = subtitle,
                        baseRent = monthlyRent,
                        syncState = SyncState.PENDING.name,
                    ),
                ),
            )
            database.propertyDao().upsertBeds(
                newBeds.map { bed ->
                    BedEntity(
                        id = bed.id,
                        roomId = roomId,
                        bedLabel = bed.label,
                        effectiveRent = bed.monthlyRent,
                        status = BedStatus.VACANT.name,
                    )
                },
            )
        }
    }

    fun onboardTenant(
        roomId: String,
        bedId: String,
        tenantName: String,
        tenantPhone: String,
        moveInDate: String,
        monthlyRent: Double,
        securityDeposit: Double,
        noticePeriodDays: Int,
    ): String {
        val inviteCode = Random.nextInt(100000, 999999).toString()
        val tenancyId = UUID.randomUUID().toString()

        _uiState.update { state ->
            val updatedRooms = state.allRooms.map { room ->
                if (room.id != roomId) room
                else room.copy(
                    beds = room.beds.map { bed ->
                        if (bed.id != bedId) bed
                        else bed.copy(
                            status = BedStatus.OCCUPIED,
                            monthlyRent = monthlyRent,
                            tenantName = tenantName.trim(),
                            tenantPhone = tenantPhone.trim(),
                            moveInDate = moveInDate,
                            dueAmount = 0.0,
                        )
                    }.toImmutableList(),
                )
            }.toImmutableList()
            state.copy(allRooms = updatedRooms)
        }

        viewModelScope.launch {
            val room = getRoomById(roomId)
            val bed = room?.beds?.firstOrNull { it.id == bedId }
            database.propertyDao().upsertTenancies(
                listOf(
                    TenancyEntity(
                        id = tenancyId,
                        propertyId = "active-property",
                        bedId = bedId,
                        roomNumber = room?.roomNumber.orEmpty(),
                        bedLabel = bed?.label.orEmpty(),
                        tenantName = tenantName.trim(),
                        tenantPhone = tenantPhone.trim(),
                        inviteCode = inviteCode,
                        moveInDate = moveInDate,
                        agreedRent = monthlyRent,
                        securityDeposit = securityDeposit,
                        noticePeriodDays = noticePeriodDays,
                        status = TenancyStatus.ACTIVE.name,
                        syncState = SyncState.PENDING.name,
                    ),
                ),
            )
        }

        return inviteCode
    }

    private fun sampleInitialState(): RoomsUiState {
        val rooms = listOf(
            RoomUiItem(
                id = "room-101",
                roomNumber = "Room 101",
                floorName = "Floor 1",
                subtitle = "AC • 3-Sharing",
                baseRent = 9500.0,
                lastMeterReading = "1,420 kWh (Dec 1)",
                beds = listOf(
                    BedUiItem(
                        id = "bed-101-a",
                        label = "Bed A",
                        status = BedStatus.OCCUPIED,
                        monthlyRent = 9500.0,
                        tenantName = "Aarav Mehta",
                        tenantPhone = "+919876543210",
                        moveInDate = "12 Aug 2026",
                    ),
                    BedUiItem(
                        id = "bed-101-b",
                        label = "Bed B",
                        status = BedStatus.ON_NOTICE,
                        monthlyRent = 9500.0,
                        tenantName = "Vikram Joshi",
                        tenantPhone = "+919811223344",
                        vacatingDate = "31 Dec",
                        dueAmount = 4500.0,
                    ),
                    BedUiItem(
                        id = "bed-101-c",
                        label = "Bed C",
                        status = BedStatus.VACANT,
                        monthlyRent = 9500.0,
                    ),
                ).toImmutableList(),
            ),
            RoomUiItem(
                id = "room-102",
                roomNumber = "Room 102",
                floorName = "Floor 1",
                subtitle = "Non-AC • 3-Sharing",
                baseRent = 6800.0,
                beds = listOf(
                    BedUiItem("bed-102-a", "Bed A", BedStatus.OCCUPIED, 6800.0, "Rohan Sharma"),
                    BedUiItem("bed-102-b", "Bed B", BedStatus.OCCUPIED, 6800.0, "Ankit Verma"),
                    BedUiItem("bed-102-c", "Bed C", BedStatus.ON_NOTICE, 6800.0, "Deepak Rao", vacatingDate = "31 Dec"),
                ).toImmutableList(),
            ),
            RoomUiItem(
                id = "room-103",
                roomNumber = "Room 103",
                floorName = "Floor 1",
                subtitle = "AC • Single",
                baseRent = 14000.0,
                beds = listOf(
                    BedUiItem("bed-103-a", "Bed A", BedStatus.OCCUPIED, 14000.0, "Siddharth Nair"),
                ).toImmutableList(),
            ),
            RoomUiItem(
                id = "room-104",
                roomNumber = "Room 104",
                floorName = "Floor 1",
                subtitle = "AC • 2-Sharing",
                baseRent = 8500.0,
                beds = listOf(
                    BedUiItem("bed-104-a", "Bed A", BedStatus.OCCUPIED, 8500.0, "Kabir Verma"),
                    BedUiItem("bed-104-b", "Bed B", BedStatus.OCCUPIED, 8500.0, "Pranav Kulkarni"),
                ).toImmutableList(),
            ),
            RoomUiItem(
                id = "room-201",
                roomNumber = "Room 201",
                floorName = "Floor 2",
                subtitle = "AC • 2-Sharing",
                baseRent = 9500.0,
                beds = listOf(
                    BedUiItem("bed-201-a", "Bed A", BedStatus.VACANT, 9500.0),
                    BedUiItem("bed-201-b", "Bed B", BedStatus.VACANT, 9500.0),
                ).toImmutableList(),
            ),
        ).toImmutableList()

        return RoomsUiState(
            floors = listOf("All", "Floor 1", "Floor 2", "Floor 3").toImmutableList(),
            selectedFloor = "Floor 1",
            allRooms = rooms,
        )
    }

    class Factory(private val database: StayLynfDatabase) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return RoomsViewModel(database) as T
        }
    }
}
