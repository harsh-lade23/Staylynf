package com.nuvi.staylynf.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Local offline-first outbox queue drained FIFO by WorkManager when network is available.
 * Every offline write (e.g. logging a Cash payment in a basement corridor) writes BOTH
 * the optimistic Room row and a SyncOutboxEntity inside a single SQLite @Transaction.
 */
@Entity(
    tableName = "sync_outbox",
    indices = [
        Index(value = ["client_mutation_id"], unique = true),
        Index(value = ["status", "created_at_epoch_ms"]),
    ],
)
data class SyncOutboxEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    @ColumnInfo(name = "client_mutation_id") val clientMutationId: String,
    @ColumnInfo(name = "entity_type") val entityType: String, // e.g., "PAYMENT", "METER_READING", "COMPLAINT"
    @ColumnInfo(name = "entity_id") val entityId: String,
    @ColumnInfo(name = "endpoint_path") val endpointPath: String, // e.g., "/api/v1/properties/{id}/invoices/{id}/payments"
    @ColumnInfo(name = "http_method") val httpMethod: String = "POST",
    @ColumnInfo(name = "payload_json") val payloadJson: String,
    val status: String = OutboxStatus.PENDING.name,
    @ColumnInfo(name = "retry_count") val retryCount: Int = 0,
    @ColumnInfo(name = "created_at_epoch_ms") val createdAtEpochMs: Long,
    @ColumnInfo(name = "last_error") val lastError: String? = null,
)

enum class OutboxStatus {
    PENDING,
    IN_FLIGHT,
    FAILED,
}
