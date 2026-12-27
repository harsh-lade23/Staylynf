package com.nuvi.staylynf.core.sync

import com.nuvi.staylynf.core.database.dao.SyncOutboxDao
import com.nuvi.staylynf.core.database.entity.OutboxStatus
import com.nuvi.staylynf.core.network.StayLynfApiService
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

enum class OutboxDrainOutcome {
    SUCCESS,
    RETRY_LATER,
}

/**
 * FIFO offline outbox drain engine decoupled from Android WorkManager for clean testability.
 *
 * Error classification:
 * - 2xx (including 200 idempotent duplicate): remove from sync_outbox cleanly.
 * - 4xx (permanent validation/RBAC error): mark FAILED with server error and skip retry loop.
 * - 5xx / IOException (transient server/network outage): mark FAILED and return RETRY_LATER
 *   so WorkManager backs off exponentially.
 */
class OutboxSyncEngine(
    private val outboxDao: SyncOutboxDao,
    private val apiService: StayLynfApiService,
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun drainPendingBatch(batchSize: Int = 20): OutboxDrainOutcome {
        val pending = outboxDao.getNextPendingBatch(limit = batchSize)
        if (pending.isEmpty()) return OutboxDrainOutcome.SUCCESS

        var needsRetry = false

        for (item in pending) {
            outboxDao.updateStatus(item.id, OutboxStatus.IN_FLIGHT.name)

            try {
                val requestBody = item.payloadJson.toRequestBody(jsonMediaType)
                val cleanPath = item.endpointPath.removePrefix("/")
                val response = when (item.httpMethod.uppercase()) {
                    "PATCH" -> apiService.replayPatchMutation(
                        relativeEndpoint = cleanPath,
                        clientMutationId = item.clientMutationId,
                        rawJsonBody = requestBody,
                    )
                    else -> apiService.replayPostMutation(
                        relativeEndpoint = cleanPath,
                        clientMutationId = item.clientMutationId,
                        rawJsonBody = requestBody,
                    )
                }

                when {
                    response.isSuccessful -> {
                        outboxDao.deleteByClientMutationId(item.clientMutationId)
                    }
                    response.code() in 400..499 -> {
                        // Permanent client error: don't burn battery retrying forever
                        outboxDao.markFailed(
                            id = item.id,
                            error = "HTTP ${response.code()}: ${response.message()}",
                        )
                    }
                    else -> {
                        outboxDao.markFailed(
                            id = item.id,
                            error = "Server error HTTP ${response.code()}",
                        )
                        needsRetry = true
                    }
                }
            } catch (e: IOException) {
                outboxDao.markFailed(
                    id = item.id,
                    error = e.message ?: "Network unavailable",
                )
                needsRetry = true
                // Stop draining further items until connectivity returns
                break
            }
        }

        return if (needsRetry) OutboxDrainOutcome.RETRY_LATER else OutboxDrainOutcome.SUCCESS
    }
}
