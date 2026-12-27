package com.nuvi.staylynf.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.nuvi.staylynf.core.model.BedStatus
import com.nuvi.staylynf.core.model.BillingCycleType
import com.nuvi.staylynf.core.model.ElectricityBillingMode
import com.nuvi.staylynf.core.model.SyncState
import com.nuvi.staylynf.core.model.TenancyStatus
import com.nuvi.staylynf.core.model.UserRole

@Entity(tableName = "properties")
data class PropertyEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "owner_id") val ownerId: String,
    val name: String,
    val address: String,
    val city: String,
    @ColumnInfo(name = "upi_id") val upiId: String? = null,
    @ColumnInfo(name = "electricity_rate_per_unit") val electricityRatePerUnit: Double = 9.5,
    @ColumnInfo(name = "billing_day") val billingDay: Int = 5,
    @ColumnInfo(name = "billing_cycle_type") val billingCycleType: String = BillingCycleType.CALENDAR_MONTH.name,
    @ColumnInfo(name = "wifi_name") val wifiName: String? = null,
    @ColumnInfo(name = "wifi_password") val wifiPassword: String? = null,
    @ColumnInfo(name = "house_rules") val houseRules: String? = null,
    @ColumnInfo(name = "current_user_role") val currentUserRole: String = UserRole.OWNER.name,
    @ColumnInfo(name = "sync_state") val syncState: String = SyncState.SYNCED.name,
)

@Entity(
    tableName = "floors",
    indices = [Index(value = ["property_id", "sort_order"])],
)
data class FloorEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "property_id") val propertyId: String,
    val name: String,
    @ColumnInfo(name = "wing_label") val wingLabel: String? = null,
    @ColumnInfo(name = "sort_order") val sortOrder: Int = 0,
    @ColumnInfo(name = "is_archived") val isArchived: Boolean = false,
)

@Entity(
    tableName = "room_types",
    indices = [Index(value = ["property_id"])],
)
data class RoomTypeEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "property_id") val propertyId: String,
    val name: String,
    @ColumnInfo(name = "default_bed_capacity") val defaultBedCapacity: Int = 2,
    @ColumnInfo(name = "default_monthly_rent") val defaultMonthlyRent: Double,
    @ColumnInfo(name = "amenities_json") val amenitiesJson: String = "[]",
    @ColumnInfo(name = "is_default") val isDefault: Boolean = false,
)

@Entity(
    tableName = "rooms",
    indices = [
        Index(value = ["property_id", "room_number"], unique = true),
        Index(value = ["floor_id"]),
    ],
)
data class RoomEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "property_id") val propertyId: String,
    @ColumnInfo(name = "floor_id") val floorId: String,
    @ColumnInfo(name = "room_type_id") val roomTypeId: String? = null,
    @ColumnInfo(name = "room_type_name") val roomTypeName: String? = null,
    @ColumnInfo(name = "room_number") val roomNumber: String,
    @ColumnInfo(name = "electricity_mode") val electricityMode: String = ElectricityBillingMode.SUB_METER.name,
    @ColumnInfo(name = "has_sub_meter") val hasSubMeter: Boolean = true,
    @ColumnInfo(name = "custom_rent_override") val customRentOverride: Double? = null,
    @ColumnInfo(name = "base_rent") val baseRent: Double = 0.0,
    @ColumnInfo(name = "sync_state") val syncState: String = SyncState.SYNCED.name,
)

@Entity(
    tableName = "beds",
    indices = [Index(value = ["room_id"])],
)
data class BedEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "room_id") val roomId: String,
    @ColumnInfo(name = "bed_label") val bedLabel: String,
    @ColumnInfo(name = "custom_rent_override") val customRentOverride: Double? = null,
    @ColumnInfo(name = "effective_rent") val effectiveRent: Double = 0.0,
    val status: String = BedStatus.VACANT.name,
    @ColumnInfo(name = "active_tenancy_id") val activeTenancyId: String? = null,
    @ColumnInfo(name = "active_tenant_name") val activeTenantName: String? = null,
)

@Entity(
    tableName = "tenancies",
    indices = [
        Index(value = ["property_id", "status"]),
        Index(value = ["bed_id"]),
    ],
)
data class TenancyEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "property_id") val propertyId: String,
    @ColumnInfo(name = "bed_id") val bedId: String,
    @ColumnInfo(name = "room_number") val roomNumber: String = "",
    @ColumnInfo(name = "bed_label") val bedLabel: String = "",
    @ColumnInfo(name = "tenant_user_id") val tenantUserId: String? = null,
    @ColumnInfo(name = "tenant_name") val tenantName: String,
    @ColumnInfo(name = "tenant_phone") val tenantPhone: String,
    @ColumnInfo(name = "invite_code") val inviteCode: String,
    @ColumnInfo(name = "move_in_date") val moveInDate: String,
    @ColumnInfo(name = "notice_date") val noticeDate: String? = null,
    @ColumnInfo(name = "move_out_date") val moveOutDate: String? = null,
    @ColumnInfo(name = "agreed_rent") val agreedRent: Double,
    @ColumnInfo(name = "security_deposit") val securityDeposit: Double = 0.0,
    @ColumnInfo(name = "notice_period_days") val noticePeriodDays: Int = 30,
    @ColumnInfo(name = "kyc_r2_key") val kycR2Key: String? = null,
    val status: String = TenancyStatus.ACTIVE.name,
    @ColumnInfo(name = "sync_state") val syncState: String = SyncState.SYNCED.name,
)
