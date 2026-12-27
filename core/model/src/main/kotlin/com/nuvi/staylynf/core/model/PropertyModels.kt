package com.nuvi.staylynf.core.model

data class UserProfile(
    val id: String,
    val firebaseUid: String,
    val name: String,
    val phone: String?,
    val email: String?,
    val defaultRole: UserRole,
)

data class WardenPermissions(
    val canViewRooms: Boolean = true,
    val canLogMeters: Boolean = true,
    val canResolveIssues: Boolean = true,
    val canRecordCashPayment: Boolean = true,
    val canViewRevenue: Boolean = false,
)

data class Property(
    val id: String,
    val ownerId: String,
    val name: String,
    val address: String,
    val city: String,
    val upiId: String? = null,
    val electricityRatePerUnit: Double = 9.5,
    val billingDay: Int = 5,
    val billingCycleType: BillingCycleType = BillingCycleType.CALENDAR_MONTH,
    val wifiName: String? = null,
    val wifiPassword: String? = null,
    val houseRules: String? = null,
    val currentUserRole: UserRole = UserRole.OWNER,
    val syncState: SyncState = SyncState.SYNCED,
)

/**
 * Dynamic floor/wing entity — never hardcoded to 1, 2, 3.
 */
data class Floor(
    val id: String,
    val propertyId: String,
    val name: String,
    val wingLabel: String? = null,
    val sortOrder: Int = 0,
    val isArchived: Boolean = false,
)

/**
 * Configurable room category driven by facilities, bed capacity, and base rent.
 */
data class RoomType(
    val id: String,
    val propertyId: String,
    val name: String,
    val defaultBedCapacity: Int,
    val defaultMonthlyRent: Double,
    val amenities: List<String> = emptyList(),
    val isDefault: Boolean = false,
)

data class Room(
    val id: String,
    val propertyId: String,
    val floorId: String,
    val roomTypeId: String? = null,
    val roomTypeName: String? = null,
    val roomNumber: String,
    val electricityMode: ElectricityBillingMode = ElectricityBillingMode.SUB_METER,
    val hasSubMeter: Boolean = true,
    val customRentOverride: Double? = null,
    val baseRent: Double = 0.0,
    val amenities: List<String> = emptyList(),
    val beds: List<Bed> = emptyList(),
    val syncState: SyncState = SyncState.SYNCED,
)

data class Bed(
    val id: String,
    val roomId: String,
    val bedLabel: String,
    val customRentOverride: Double? = null,
    val effectiveRent: Double = 0.0,
    val status: BedStatus = BedStatus.VACANT,
    val activeTenancyId: String? = null,
    val activeTenantName: String? = null,
)

/**
 * Canonical rent resolution priority (docs/ARCHITECTURE.md Section 2):
 * tenancy.agreedRent -> bed.customRentOverride -> room.customRentOverride -> roomType.defaultMonthlyRent
 */
fun resolveEffectiveRent(
    tenancyAgreedRent: Double? = null,
    bedRentOverride: Double? = null,
    roomRentOverride: Double? = null,
    roomTypeBaseRent: Double? = null,
): Double = tenancyAgreedRent
    ?: bedRentOverride
    ?: roomRentOverride
    ?: roomTypeBaseRent
    ?: 0.0
