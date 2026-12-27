package com.nuvi.staylynf.core.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

/**
 * WorkManager background worker that drains the local Room `sync_outbox` queue
 * whenever network connectivity is restored.
 *
 * Dependencies are provided via [SyncDependenciesProvider] (wired cleanly with Hilt in Step 2.4).
 */
class OutboxSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val engine = SyncDependenciesProvider.outboxSyncEngine ?: return Result.success()
        return when (engine.drainPendingBatch()) {
            OutboxDrainOutcome.SUCCESS -> Result.success()
            OutboxDrainOutcome.RETRY_LATER -> Result.retry()
        }
    }
}

object SyncDependenciesProvider {
    @Volatile
    var outboxSyncEngine: OutboxSyncEngine? = null
}
