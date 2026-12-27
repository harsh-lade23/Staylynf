package com.nuvi.staylynf.owner

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import com.nuvi.staylynf.core.designsystem.component.MetricSummaryCard
import com.nuvi.staylynf.core.designsystem.component.StayLynfPrimaryButton
import com.nuvi.staylynf.core.designsystem.component.SyncStatusPill
import com.nuvi.staylynf.core.designsystem.theme.StayLynfTheme

/**
 * Entry point for StayLynf Manager (PG Owners & Caretakers/Wardens).
 * Hosts StayLynfTheme; full Owner/Warden Navigation Graph will be wired in Phase 3.
 */
class OwnerMainActivity : ComponentActivity() {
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
                        SyncStatusPill(isOnline = true, pendingCount = 0)
                        Text(
                            text = "StayLynf Manager",
                            style = MaterialTheme.typography.headlineLarge,
                        )
                        MetricSummaryCard(
                            title = "Rent collected",
                            subtitle = "Design system ready · Phase 0C.3",
                            amountInRupees = 153000.0,
                            icon = Icons.Outlined.AccountBalanceWallet,
                        )
                        StayLynfPrimaryButton(
                            text = "Collect rent",
                            onClick = {},
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}
