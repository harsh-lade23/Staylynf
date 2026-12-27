package com.nuvi.staylynf.core.database

/**
 * Room Single Source of Truth (SSOT) database & local sync_outbox queue.
 * Entities, DAOs, and Migrations will be implemented in Phase 2 using the decoupled schema in docs/ARCHITECTURE.md.
 */
object StayLynfDatabaseSpec {
    const val DATABASE_NAME = "staylynf_offline.db"
    const val SCHEMA_VERSION = 1
}
