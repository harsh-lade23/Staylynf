package com.nuvi.staylynf.owner

import android.app.Application
import com.nuvi.staylynf.core.auth.AuthTokenProvider
import com.nuvi.staylynf.core.database.StayLynfDatabase
import com.nuvi.staylynf.core.network.NetworkFactory
import com.nuvi.staylynf.core.network.StayLynfApiService
import com.nuvi.staylynf.core.pdf.StayLynfPdfGenerator
import com.nuvi.staylynf.core.sync.OutboxSyncEngine
import com.nuvi.staylynf.core.sync.SyncCoordinator
import com.nuvi.staylynf.core.sync.SyncDependenciesProvider
import com.nuvi.staylynf.core.sync.WorkManagerSyncCoordinator

/**
 * Application entry point & clean dependency container for StayLynf Manager (:app-owner).
 * Wires Room SSOT, Retrofit API client, WorkManager offline outbox sync, and offline PDF generator.
 */
class OwnerApplication : Application() {

    lateinit var database: StayLynfDatabase
        private set

    lateinit var apiService: StayLynfApiService
        private set

    lateinit var syncCoordinator: SyncCoordinator
        private set

    lateinit var pdfGenerator: StayLynfPdfGenerator
        private set

    override fun onCreate() {
        super.onCreate()

        database = StayLynfDatabase.build(this)

        // Placeholder token provider until Firebase Auth is wired in Phase 3
        val tokenProvider = object : AuthTokenProvider {
            override suspend fun getIdToken(forceRefresh: Boolean): String? = null
        }

        val okHttp = NetworkFactory.createOkHttpClient(
            tokenProvider = tokenProvider,
            isDebug = BuildConfig.DEBUG,
            devUserIdProvider = { if (BuildConfig.DEBUG) "dev-owner-1" else null },
            devRoleProvider = { if (BuildConfig.DEBUG) "OWNER" else null },
        )

        apiService = NetworkFactory.createApiService(
            baseUrl = DEFAULT_LOCAL_API_URL,
            okHttpClient = okHttp,
        )

        SyncDependenciesProvider.outboxSyncEngine = OutboxSyncEngine(
            outboxDao = database.syncOutboxDao(),
            apiService = apiService,
        )
        syncCoordinator = WorkManagerSyncCoordinator(this)
        pdfGenerator = StayLynfPdfGenerator(this)
    }

    companion object {
        // Android emulator localhost alias for local `wrangler dev` (replaced with Cloudflare URL on deploy)
        private const val DEFAULT_LOCAL_API_URL = "http://10.0.2.2:8787/"
    }
}
