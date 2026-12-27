package com.nuvi.staylynf.tenant

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import com.nuvi.staylynf.core.designsystem.component.StatusPill
import com.nuvi.staylynf.core.designsystem.component.StatusTone
import com.nuvi.staylynf.core.designsystem.component.StayLynfCard
import com.nuvi.staylynf.core.designsystem.component.StayLynfPrimaryButton
import com.nuvi.staylynf.core.designsystem.theme.StayLynfTheme

/**
 * Entry point for StayLynf Resident (PG Tenants).
 * Hosts StayLynfTheme; full Resident Navigation Graph will be wired in Phase 4.
 */
class TenantMainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            StayLynfTheme {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = MaterialTheme.colorScheme.background,
                ) { innerPadding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .padding(StayLynfTheme.spacing.pageMargin),
                        verticalArrangement = Arrangement.spacedBy(StayLynfTheme.spacing.lg),
                    ) {
                        StatusPill(label = "Paid", tone = StatusTone.PAID)
                        Text(
                            text = "StayLynf Resident",
                            style = MaterialTheme.typography.headlineLarge,
                        )
                        StayLynfCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "Design system ready",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = "Privacy-first PG resident experience",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        StayLynfPrimaryButton(
                            text = "Pay via UPI",
                            onClick = {},
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}
