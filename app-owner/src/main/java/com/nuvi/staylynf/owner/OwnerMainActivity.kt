package com.nuvi.staylynf.owner

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.nuvi.staylynf.core.designsystem.theme.StayLynfTheme
import com.nuvi.staylynf.owner.navigation.OwnerNavHost

/**
 * Entry point for StayLynf Manager (PG Owners & Caretakers/Wardens).
 */
class OwnerMainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val ownerApp = application as OwnerApplication

        setContent {
            StayLynfTheme {
                OwnerNavHost(
                    authManager = ownerApp.authManager,
                    apiService = ownerApp.apiService,
                    database = ownerApp.database,
                    syncCoordinator = ownerApp.syncCoordinator,
                    syncRepository = ownerApp.syncRepository,
                    pdfGenerator = ownerApp.pdfGenerator,
                )
            }
        }
    }
}
