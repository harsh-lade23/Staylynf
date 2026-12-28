package com.nuvi.staylynf.tenant

import android.app.Application
import com.nuvi.staylynf.core.auth.StayLynfAuthManager
import com.nuvi.staylynf.core.database.StayLynfDatabase
import com.nuvi.staylynf.core.network.NetworkFactory
import com.nuvi.staylynf.core.network.StayLynfApiService
import com.nuvi.staylynf.core.pdf.StayLynfPdfGenerator
import com.nuvi.staylynf.core.sync.OutboxSyncEngine
import com.nuvi.staylynf.core.sync.SyncCoordinator
import com.nuvi.staylynf.core.sync.SyncDependenciesProvider
import com.nuvi.staylynf.core.sync.WorkManagerSyncCoordinator
import com.nuvi.staylynf.tenant.data.TenantSyncRepository

/**
 * Application entry point & clean dependency container for StayLynf Resident (:app-tenant).
 * Wires Firebase Auth, Room SSOT, live Cloudflare Worker API, WorkManager sync, and offline PDF generator.
 */
class TenantApplication : Application() {

    lateinit var authManager: StayLynfAuthManager
        private set

    lateinit var database: StayLynfDatabase
        private set

    lateinit var apiService: StayLynfApiService
        private set

    lateinit var syncCoordinator: SyncCoordinator
        private set

    lateinit var syncRepository: TenantSyncRepository
        private set

    lateinit var pdfGenerator: StayLynfPdfGenerator
        private set

    override fun onCreate() {
        super.onCreate()

        authManager = StayLynfAuthManager(this)
        database = StayLynfDatabase.build(this)

        val okHttp = NetworkFactory.createOkHttpClient(
            tokenProvider = authManager,
            isDebug = BuildConfig.DEBUG,
        )

        apiService = NetworkFactory.createApiService(
            baseUrl = LIVE_API_URL,
            okHttpClient = okHttp,
        )

        SyncDependenciesProvider.outboxSyncEngine = OutboxSyncEngine(
            outboxDao = database.syncOutboxDao(),
            apiService = apiService,
        )
        syncCoordinator = WorkManagerSyncCoordinator(this)
        syncRepository = TenantSyncRepository(
            authManager = authManager,
            database = database,
            apiService = apiService,
            syncCoordinator = syncCoordinator,
        )
        pdfGenerator = StayLynfPdfGenerator(this)
    }

    companion object {
        // Live Cloudflare Workers + D1 API (APAC region, ₹0 free tier)
        const val LIVE_API_URL = "https://staylynf-api.staylynf-api.workers.dev/"
    }
}
