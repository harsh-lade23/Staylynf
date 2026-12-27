package com.nuvi.staylynf.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.nuvi.staylynf.core.model.ComplaintStatus
import com.nuvi.staylynf.core.model.InvoiceStatus
import com.nuvi.staylynf.core.model.PaymentVerificationStatus
import com.nuvi.staylynf.core.model.SyncState

@Entity(
    tableName = "invoices",
    indices = [
        Index(value = ["property_id", "billing_month", "status"]),
        Index(value = ["tenancy_id", "billing_month"], unique = true),
    ],
)
data class InvoiceEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "property_id") val propertyId: String,
    @ColumnInfo(name = "tenancy_id") val tenancyId: String,
    @ColumnInfo(name = "tenant_name") val tenantName: String = "",
    @ColumnInfo(name = "room_number") val roomNumber: String = "",
    @ColumnInfo(name = "billing_month") val billingMonth: String,
    @ColumnInfo(name = "total_amount") val totalAmount: Double,
    @ColumnInfo(name = "paid_amount") val paidAmount: Double = 0.0,
    val status: String = InvoiceStatus.DUE.name,
    @ColumnInfo(name = "due_date") val dueDate: String,
    @ColumnInfo(name = "sync_state") val syncState: String = SyncState.SYNCED.name,
)

@Entity(
    tableName = "invoice_items",
    indices = [Index(value = ["invoice_id"])],
)
data class InvoiceItemEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "invoice_id") val invoiceId: String,
    @ColumnInfo(name = "item_type") val itemType: String,
    val label: String,
    val amount: Double,
    @ColumnInfo(name = "metadata_json") val metadataJson: String? = null,
)

@Entity(
    tableName = "payments",
    indices = [
        Index(value = ["invoice_id"]),
        Index(value = ["client_mutation_id"], unique = true),
    ],
)
data class PaymentEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "property_id") val propertyId: String,
    @ColumnInfo(name = "invoice_id") val invoiceId: String,
    @ColumnInfo(name = "client_mutation_id") val clientMutationId: String,
    val amount: Double,
    val mode: String,
    @ColumnInfo(name = "upi_ref") val upiRef: String? = null,
    @ColumnInfo(name = "proof_r2_key") val proofR2Key: String? = null,
    @ColumnInfo(name = "verification_status") val verificationStatus: String = PaymentVerificationStatus.APPROVED.name,
    val note: String? = null,
    @ColumnInfo(name = "paid_at_epoch_ms") val paidAtEpochMs: Long,
    @ColumnInfo(name = "sync_state") val syncState: String = SyncState.SYNCED.name,
)

@Entity(
    tableName = "meter_readings",
    indices = [Index(value = ["room_id", "billing_month"], unique = true)],
)
data class MeterReadingEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "property_id") val propertyId: String,
    @ColumnInfo(name = "room_id") val roomId: String,
    @ColumnInfo(name = "billing_month") val billingMonth: String,
    @ColumnInfo(name = "previous_reading") val previousReading: Double,
    @ColumnInfo(name = "current_reading") val currentReading: Double,
    @ColumnInfo(name = "rate_per_unit") val ratePerUnit: Double,
    @ColumnInfo(name = "photo_r2_key") val photoR2Key: String? = null,
    @ColumnInfo(name = "recorded_at_epoch_ms") val recordedAtEpochMs: Long,
    @ColumnInfo(name = "sync_state") val syncState: String = SyncState.SYNCED.name,
)

@Entity(
    tableName = "complaints",
    indices = [Index(value = ["property_id", "status"])],
)
data class ComplaintEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "property_id") val propertyId: String,
    @ColumnInfo(name = "tenancy_id") val tenancyId: String,
    @ColumnInfo(name = "tenant_name") val tenantName: String = "",
    @ColumnInfo(name = "room_number") val roomNumber: String = "",
    val category: String,
    val title: String,
    val description: String,
    @ColumnInfo(name = "photo_r2_key") val photoR2Key: String? = null,
    val status: String = ComplaintStatus.OPEN.name,
    @ColumnInfo(name = "assigned_to_user_id") val assignedToUserId: String? = null,
    @ColumnInfo(name = "created_at_epoch_ms") val createdAtEpochMs: Long,
    @ColumnInfo(name = "updated_at_epoch_ms") val updatedAtEpochMs: Long,
    @ColumnInfo(name = "sync_state") val syncState: String = SyncState.SYNCED.name,
)

@Entity(
    tableName = "notices",
    indices = [Index(value = ["property_id", "created_at_epoch_ms"])],
)
data class NoticeEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "property_id") val propertyId: String,
    @ColumnInfo(name = "floor_id") val floorId: String? = null,
    val title: String,
    val body: String,
    @ColumnInfo(name = "created_at_epoch_ms") val createdAtEpochMs: Long,
    @ColumnInfo(name = "sync_state") val syncState: String = SyncState.SYNCED.name,
)
