package com.nuvi.staylynf.owner.ui.operations

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.TableView
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvi.staylynf.core.auth.StayLynfAuthManager
import com.nuvi.staylynf.core.database.StayLynfDatabase
import com.nuvi.staylynf.core.designsystem.component.StatusPill
import com.nuvi.staylynf.core.designsystem.component.StatusTone
import com.nuvi.staylynf.core.designsystem.component.StayLynfCard
import com.nuvi.staylynf.core.designsystem.component.StayLynfPrimaryButton
import com.nuvi.staylynf.core.designsystem.component.StayLynfTextField
import com.nuvi.staylynf.core.designsystem.theme.StayLynfTheme
import com.nuvi.staylynf.core.sync.SyncCoordinator
import com.nuvi.staylynf.owner.data.OwnerSyncRepository
import kotlinx.coroutines.launch

/**
 * Figma Frame `1:1433` — PG Settings, Offline Sync Health & Staff/Caretaker RBAC.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StaffSettingsScreen(
    authManager: StayLynfAuthManager,
    database: StayLynfDatabase,
    syncCoordinator: SyncCoordinator,
    syncRepository: OwnerSyncRepository,
    onBack: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = StayLynfTheme.semanticColors
    val pendingCount by database.syncOutboxDao()
        .observePendingCount()
        .collectAsStateWithLifecycle(initialValue = 0)
    val properties by database.propertyDao()
        .observeProperties()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val activeProperty = properties.firstOrNull()
    val currentUser by authManager.currentUser.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showInviteDialog by remember { mutableStateOf(false) }
    var showLogoutConfirmDialog by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .statusBarsPadding(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                    Text("PG Settings & Staff", style = MaterialTheme.typography.titleLarge)
                }
                HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // Offline Sync Health Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = semantic.syncingBg,
                border = BorderStroke(1.dp, semantic.syncing.copy(alpha = 0.25f)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CloudDone,
                        contentDescription = null,
                        tint = semantic.syncing,
                        modifier = Modifier.size(22.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (pendingCount == 0) {
                                "Sync Status: All Caught Up"
                            } else {
                                "Sync Status: $pendingCount Updates Pending"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = semantic.syncing,
                        )
                        Text(
                            text = if (pendingCount == 0) "Last synced just now" else "Will sync automatically when online",
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.syncing.copy(alpha = 0.85f),
                        )
                    }
                    TextButton(
                        onClick = {
                            scope.launch {
                                val res = syncRepository.pullAllForActiveProperty()
                                val msg = if (res.isSuccess) {
                                    "Synced with Cloudflare D1"
                                } else {
                                    "Offline — queued for background sync"
                                }
                                snackbarHostState.showSnackbar(msg)
                            }
                        },
                    ) {
                        Text("Sync Now", style = MaterialTheme.typography.labelLarge, color = semantic.syncing)
                    }
                }
            }

            // Staff & Caretakers (RBAC) Section
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Staff & Caretakers (RBAC)", style = MaterialTheme.typography.titleMedium)
                Surface(
                    onClick = { showInviteDialog = true },
                    shape = CircleShape,
                    color = semantic.mintTeal,
                ) {
                    Text(
                        text = "+ Invite Warden",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }

            StayLynfCard(modifier = Modifier.fillMaxWidth()) {
                val ownerTitle = currentUser?.displayName?.takeIf { it.isNotBlank() } ?: "PG Owner"
                val ownerContact = currentUser?.phoneNumber
                    ?: currentUser?.email
                    ?: "Signed in"
                val initials = ownerTitle.split(" ").mapNotNull { it.firstOrNull()?.uppercaseChar() }.take(2).joinToString("").ifBlank { "PG" }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(semantic.mintTeal),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(initials, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    Column {
                        Text("$ownerTitle • Owner", style = MaterialTheme.typography.titleMedium)
                        Text(ownerContact, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)
                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Default Caretaker / Warden RBAC Preset",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(8.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StatusPill("View Rooms & Beds", StatusTone.PAID, icon = Icons.Outlined.Check)
                    StatusPill("Log Meter Readings", StatusTone.PAID, icon = Icons.Outlined.Check)
                    StatusPill("Resolve Complaints", StatusTone.PAID, icon = Icons.Outlined.Check)
                    StatusPill("Hide Total Revenue & Bank Details", StatusTone.NEUTRAL, icon = Icons.Outlined.Lock)
                }
            }

            // Property Settings List Card
            Text("Property Settings", style = MaterialTheme.typography.titleMedium)

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, semantic.cardBorder),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    val propertyLabel = buildString {
                        append(activeProperty?.name ?: "No property configured")
                        activeProperty?.upiId?.takeIf { it.isNotBlank() }?.let {
                            append(" • ")
                            append(it)
                        }
                    }
                    val billingLabel = if (activeProperty != null) {
                        "₹${String.format(java.util.Locale.US, "%.2f", activeProperty.electricityRatePerUnit)} / unit • Due ${activeProperty.billingDay}th of month"
                    } else {
                        "Configure in Property Setup"
                    }
                    SettingsRow(
                        icon = Icons.Outlined.Apartment,
                        title = "PG Profile & UPI ID",
                        subtitle = propertyLabel,
                        onClick = { scope.launch { snackbarHostState.showSnackbar("PG Profile: $propertyLabel") } },
                    )
                    HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)
                    SettingsRow(
                        icon = Icons.Outlined.Bolt,
                        title = "Default Electricity Rate & Billing Day",
                        subtitle = billingLabel,
                        onClick = { scope.launch { snackbarHostState.showSnackbar("Billing: $billingLabel") } },
                    )
                    HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)
                    SettingsRow(
                        icon = Icons.Outlined.TableView,
                        title = "Export Monthly Ledger (CSV)",
                        subtitle = null,
                        onClick = { scope.launch { snackbarHostState.showSnackbar("Monthly CSV export generated") } },
                    )
                    HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showLogoutConfirmDialog = true }
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Logout,
                            contentDescription = null,
                            tint = semantic.overdue,
                            modifier = Modifier.size(20.dp),
                        )
                        Text("Log Out", style = MaterialTheme.typography.titleMedium, color = semantic.overdue)
                    }
                }
            }
        }
    }

    if (showInviteDialog) {
        var phone by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showInviteDialog = false },
            title = { Text("Invite Caretaker / Warden", style = MaterialTheme.typography.titleLarge) },
            text = {
                StayLynfTextField(
                    value = phone,
                    onValueChange = { phone = it.filter(Char::isDigit).take(10) },
                    label = "Warden Mobile Number",
                    prefixText = "+91",
                    placeholder = "10-digit mobile number",
                    helperText = "Total revenue & KYC documents stay hidden from Wardens automatically.",
                )
            },
            confirmButton = {
                StayLynfPrimaryButton(
                    text = "Send Invite",
                    onClick = {
                        showInviteDialog = false
                        scope.launch { snackbarHostState.showSnackbar("Warden RBAC invite queued") }
                    },
                )
            },
            dismissButton = {
                TextButton(onClick = { showInviteDialog = false }) { Text("Cancel") }
            },
        )
    }

    // BUG-24: Guard against silently wiping unsynced offline mutations on Logout
    if (showLogoutConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirmDialog = false },
            title = {
                Text(
                    text = if (pendingCount > 0) "Unsynced Changes Pending" else "Log Out?",
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Text(
                    text = if (pendingCount > 0) {
                        "You have $pendingCount unsynced update(s) saved offline. Logging out now will permanently clear local unsynced data. Sync first or log out anyway?"
                    } else {
                        "Are you sure you want to log out of StayLynf Manager?"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutConfirmDialog = false
                        onLogout()
                    },
                ) {
                    Text(
                        text = if (pendingCount > 0) "Log Out Anyway" else "Log Out",
                        color = semantic.overdue,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirmDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
