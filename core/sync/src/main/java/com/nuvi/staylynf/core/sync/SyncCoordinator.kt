package com.nuvi.staylynf.core.sync

/**
 * WorkManager-driven offline-first sync engine.
 * Drains Room sync_outbox in FIFO order with exponential backoff and idempotency keys.
 */
interface SyncCoordinator {
    fun requestImmediateSync()
}
