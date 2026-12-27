package com.nuvi.staylynf.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.nuvi.staylynf.core.database.entity.OutboxStatus
import com.nuvi.staylynf.core.database.entity.SyncOutboxEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SyncOutboxDao {

    @Query("SELECT COUNT(*) FROM sync_outbox WHERE status IN ('PENDING', 'IN_FLIGHT', 'FAILED')")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT * FROM sync_outbox WHERE status IN ('PENDING', 'FAILED') ORDER BY created_at_epoch_ms ASC LIMIT :limit")
    suspend fun getNextPendingBatch(limit: Int = 20): List<SyncOutboxEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun enqueue(item: SyncOutboxEntity): Long

    @Query("UPDATE sync_outbox SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String = OutboxStatus.IN_FLIGHT.name)

    @Query("UPDATE sync_outbox SET status = 'FAILED', retry_count = retry_count + 1, last_error = :error WHERE id = :id")
    suspend fun markFailed(id: Long, error: String)

    @Query("DELETE FROM sync_outbox WHERE client_mutation_id = :clientMutationId")
    suspend fun deleteByClientMutationId(clientMutationId: String)
}
