package com.nuvi.staylynf.tenant

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.nuvi.staylynf.core.designsystem.theme.StayLynfTheme
import com.nuvi.staylynf.tenant.navigation.TenantNavHost

/**
 * Entry point for StayLynf Resident (PG Tenants).
 */
class TenantMainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val tenantApp = application as TenantApplication

        setContent {
            StayLynfTheme {
                TenantNavHost(
                    authManager = tenantApp.authManager,
                    database = tenantApp.database,
                    syncRepository = tenantApp.syncRepository,
                    pdfGenerator = tenantApp.pdfGenerator,
                )
            }
        }
    }
}
