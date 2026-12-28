package com.nuvi.staylynf.owner.ui.rooms

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nuvi.staylynf.core.database.StayLynfDatabase
import com.nuvi.staylynf.core.model.BedStatus
import com.nuvi.staylynf.owner.data.OwnerSyncRepository
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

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
    val tenancyId: String? = null,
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
    val subtitle: String,
    val baseRent: Double,
    val hasSubMeter: Boolean = true,
    val lastMeterReading: String = "No reading logged yet",
    val beds: ImmutableList<BedUiItem>,
) {
    val vacantCount: Int get() = beds.count { it.status == BedStatus.VACANT }
    val noticeCount: Int get() = beds.count { it.status == BedStatus.ON_NOTICE }
    val occupiedCount: Int get() = beds.count { it.status != BedStatus.VACANT }
}

@Immutable
data class RoomsUiState(
    val activePropertyId: String? = null,
    val floors: ImmutableList<String> = persistentListOf("All"),
    val selectedFloor: String = "All",
    val selectedBedFilter: BedFilter = BedFilter.ALL,
    val allRooms: ImmutableList<RoomUiItem> = persistentListOf(),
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

@OptIn(ExperimentalCoroutinesApi::class)
class RoomsViewModel(
    private val database: StayLynfDatabase,
    private val syncRepository: OwnerSyncRepository,
) : ViewModel() {

    private val selectedFloor = MutableStateFlow("All")
    private val selectedBedFilter = MutableStateFlow(BedFilter.ALL)

    val uiState: StateFlow<RoomsUiState> = database.propertyDao()
        .observeProperties()
        .flatMapLatest { properties ->
            val property = properties.firstOrNull()
            if (property == null) {
                flowOf(RoomsUiState())
            } else {
                val propertyId = property.id
                val monthKey = syncRepository.currentBillingMonthKey()
                val baseRoomsFlow = combine(
                    database.propertyDao().observeFloors(propertyId),
                    database.propertyDao().observeRooms(propertyId),
                    database.propertyDao().observeBedsForProperty(propertyId),
                    database.propertyDao().observeTenancies(propertyId),
                ) { floors, rooms, beds, tenancies ->
                    RoomDataBundle(floors, rooms, beds, tenancies)
                }
                combine(
                    baseRoomsFlow,
                    database.billingDao().observeInvoicesForMonth(propertyId, monthKey),
                    selectedFloor,
                    selectedBedFilter,
                ) { bundle, invoices, curFloor, curBedFilter ->
                    val floorNameById = bundle.floors.associate { it.id to it.name }
                    val bedsByRoom = bundle.beds.groupBy { it.roomId }
                    val tenancyByBed = bundle.tenancies
                        .filter { it.status == "ACTIVE" || it.status == "ON_NOTICE" }
                        .associateBy { it.bedId }
                    val invoiceByTenancy = invoices.associateBy { it.tenancyId }

                    val roomItems = bundle.rooms.map { room ->
                        val roomBeds = bedsByRoom[room.id].orEmpty().map { bed ->
                            val tenancy = tenancyByBed[bed.id]
                            val inv = tenancy?.let { invoiceByTenancy[it.id] }
                            // BUG-22: Compute real unpaid due from current month's invoice
                            val realDue = if (inv != null) {
                                (inv.totalAmount - inv.paidAmount).coerceAtLeast(0.0)
                            } else if (tenancy != null) {
                                tenancy.agreedRent
                            } else {
                                0.0
                            }
                            BedUiItem(
                                id = bed.id,
                                label = bed.bedLabel,
                                status = runCatching { BedStatus.valueOf(bed.status) }
                                    .getOrDefault(BedStatus.VACANT),
                                monthlyRent = bed.effectiveRent,
                                tenancyId = tenancy?.id,
                                tenantName = tenancy?.tenantName ?: bed.activeTenantName,
                                tenantPhone = tenancy?.tenantPhone,
                                moveInDate = tenancy?.moveInDate,
                                vacatingDate = tenancy?.moveOutDate,
                                dueAmount = realDue,
                            )
                        }.toImmutableList()

                        RoomUiItem(
                            id = room.id,
                            roomNumber = room.roomNumber,
                            floorName = floorNameById[room.floorId] ?: room.floorId,
                            subtitle = room.roomTypeName ?: "${roomBeds.size}-Sharing",
                            baseRent = room.baseRent,
                            hasSubMeter = room.hasSubMeter,
                            beds = roomBeds,
                        )
                    }.toImmutableList()

                    val floorLabels = (listOf("All") + bundle.floors.map { it.name })
                        .distinct()
                        .toImmutableList()
                    val effectiveFloor = if (curFloor in floorLabels) curFloor else "All"

                    RoomsUiState(
                        activePropertyId = propertyId,
                        floors = floorLabels,
                        selectedFloor = effectiveFloor,
                        selectedBedFilter = curBedFilter,
                        allRooms = roomItems,
                    )
                }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = RoomsUiState(),
        )

    private data class RoomDataBundle(
        val floors: List<com.nuvi.staylynf.core.database.entity.FloorEntity>,
        val rooms: List<com.nuvi.staylynf.core.database.entity.RoomEntity>,
        val beds: List<com.nuvi.staylynf.core.database.entity.BedEntity>,
        val tenancies: List<com.nuvi.staylynf.core.database.entity.TenancyEntity>,
    )

    fun markBedOnNotice(bedId: String) {
        val propertyId = uiState.value.activePropertyId ?: return
        viewModelScope.launch {
            syncRepository.markOnNotice(propertyId, bedId)
        }
    }

    fun selectFloor(floorName: String) {
        selectedFloor.value = floorName
    }

    fun selectBedFilter(filter: BedFilter) {
        selectedBedFilter.value = filter
    }

    fun getRoomById(roomId: String): RoomUiItem? =
        uiState.value.allRooms.firstOrNull { it.id == roomId }

    fun addRoom(
        roomNumber: String,
        floorName: String,
        isAc: Boolean,
        bedCount: Int,
        monthlyRent: Double,
    ) {
        val propertyId = uiState.value.activePropertyId ?: return
        viewModelScope.launch {
            syncRepository.addRoom(
                propertyId = propertyId,
                roomNumber = roomNumber,
                floorName = floorName,
                isAc = isAc,
                bedCount = bedCount,
                monthlyRent = monthlyRent,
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
        kycPhotoUri: String? = null,
    ): String {
        val propertyId = uiState.value.activePropertyId ?: return "000000"
        val room = getRoomById(roomId)
        val bed = room?.beds?.firstOrNull { it.id == bedId }
        val inviteCode = kotlin.random.Random.nextInt(100000, 999999).toString()

        viewModelScope.launch {
            syncRepository.onboardTenant(
                propertyId = propertyId,
                roomId = roomId,
                roomNumber = room?.roomNumber ?: "Room",
                bedId = bedId,
                bedLabel = bed?.label ?: "Bed",
                tenantName = tenantName,
                tenantPhone = tenantPhone,
                moveInDate = moveInDate,
                monthlyRent = monthlyRent,
                securityDeposit = securityDeposit,
                noticePeriodDays = noticePeriodDays,
                inviteCode = inviteCode,
                kycPhotoUri = kycPhotoUri,
            )
        }
        return inviteCode
    }

    class Factory(
        private val database: StayLynfDatabase,
        private val syncRepository: OwnerSyncRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return RoomsViewModel(database, syncRepository) as T
        }
    }
}
