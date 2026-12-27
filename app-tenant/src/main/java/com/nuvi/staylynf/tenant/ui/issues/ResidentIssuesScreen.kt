package com.nuvi.staylynf.tenant.ui.issues

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.RadioButtonChecked
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvi.staylynf.core.database.StayLynfDatabase
import com.nuvi.staylynf.core.designsystem.component.CapturedPhotoThumbnail
import com.nuvi.staylynf.core.designsystem.component.StatusPill
import com.nuvi.staylynf.core.designsystem.component.StatusTone
import com.nuvi.staylynf.core.designsystem.component.StayLynfCard
import com.nuvi.staylynf.core.designsystem.component.StayLynfPrimaryButton
import com.nuvi.staylynf.core.designsystem.component.StayLynfTextField
import com.nuvi.staylynf.core.designsystem.component.rememberStayLynfPhotoCapture
import com.nuvi.staylynf.core.designsystem.theme.StayLynfTheme
import com.nuvi.staylynf.core.model.ComplaintStatus
import com.nuvi.staylynf.tenant.data.TenantSyncRepository
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Figma Frame `1:1530` — Resident Maintenance & Issues (Raise Issue + 3-Step Ticket Timeline).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResidentIssuesScreen(
    database: StayLynfDatabase,
    syncRepository: TenantSyncRepository,
    modifier: Modifier = Modifier,
) {
    val semantic = StayLynfTheme.semanticColors
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showRaiseSheet by remember { mutableStateOf(false) }

    val activeStay by database.propertyDao()
        .observeActiveResidentStay()
        .collectAsStateWithLifecycle(initialValue = null)
    val propertyId = activeStay?.propertyId

    val complaints by remember(propertyId) {
        if (propertyId != null) database.billingDao().observeComplaints(propertyId) else flowOf(emptyList())
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val dateFormatter = remember { SimpleDateFormat("dd MMM, h:mm a", Locale.US) }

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
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Maintenance & Issues", style = MaterialTheme.typography.titleLarge)
                    Surface(
                        onClick = { showRaiseSheet = true },
                        shape = CircleShape,
                        color = semantic.mintTeal,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                Icons.Outlined.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                "Raise Issue",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (complaints.isEmpty()) {
                item {
                    StayLynfCard(modifier = Modifier.fillMaxWidth()) {
                        Text("No maintenance tickets yet", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Having trouble with Wi-Fi, plumbing, electricity, or housekeeping? Tap '+ Raise Issue' above and track resolution live.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                items(items = complaints, key = { it.id }) { ticket ->
                    val status = runCatching { ComplaintStatus.valueOf(ticket.status) }
                        .getOrDefault(ComplaintStatus.OPEN)
                    val tone = when (status) {
                        ComplaintStatus.OPEN -> StatusTone.OVERDUE
                        ComplaintStatus.ASSIGNED, ComplaintStatus.IN_PROGRESS -> StatusTone.PARTIAL
                        ComplaintStatus.RESOLVED -> StatusTone.PAID
                    }

                    StayLynfCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            StatusPill(label = ticket.category, tone = StatusTone.NEUTRAL)
                            StatusPill(label = status.name.replace('_', ' '), tone = tone)
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(ticket.title, style = MaterialTheme.typography.titleMedium)
                        if (ticket.description.isNotBlank() && ticket.description != ticket.title) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = ticket.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)
                        Spacer(modifier = Modifier.height(10.dp))

                        // 3-Step Visual Progress Timeline
                        val stepIndex = when (status) {
                            ComplaintStatus.OPEN -> 0
                            ComplaintStatus.ASSIGNED, ComplaintStatus.IN_PROGRESS -> 1
                            ComplaintStatus.RESOLVED -> 2
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            TimelineStepRow(
                                label = "Reported • ${dateFormatter.format(Date(ticket.createdAtEpochMs))}",
                                completed = true,
                                active = stepIndex == 0,
                            )
                            TimelineStepRow(
                                label = "In Progress",
                                completed = stepIndex >= 2,
                                active = stepIndex == 1,
                            )
                            TimelineStepRow(
                                label = "Resolved",
                                completed = stepIndex >= 2,
                                active = false,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showRaiseSheet) {
        val stay = activeStay
        RaiseIssueBottomSheet(
            onDismiss = { showRaiseSheet = false },
            onSubmit = { category, title, description, photoUri ->
                if (stay != null) {
                    scope.launch {
                        syncRepository.raiseComplaint(
                            propertyId = stay.propertyId,
                            tenancyId = stay.id,
                            tenantName = stay.tenantName,
                            roomNumber = stay.roomNumber,
                            category = category,
                            title = title,
                            description = description,
                            photoUri = photoUri,
                        )
                        showRaiseSheet = false
                        snackbarHostState.showSnackbar("Maintenance ticket raised & queued for sync")
                    }
                } else {
                    showRaiseSheet = false
                    scope.launch { snackbarHostState.showSnackbar("Join a PG first to raise an issue") }
                }
            },
            onPhotoError = { msg ->
                scope.launch { snackbarHostState.showSnackbar(msg) }
            },
        )
    }
}

@Composable
private fun TimelineStepRow(
    label: String,
    completed: Boolean,
    active: Boolean,
) {
    val semantic = StayLynfTheme.semanticColors
    val tint = when {
        completed -> semantic.paid
        active -> semantic.partial
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    }
    val icon = when {
        completed -> Icons.Outlined.CheckCircle
        active -> Icons.Outlined.RadioButtonChecked
        else -> Icons.Outlined.RadioButtonUnchecked
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = if (completed || active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RaiseIssueBottomSheet(
    onDismiss: () -> Unit,
    onSubmit: (category: String, title: String, description: String, photoUri: String?) -> Unit,
    onPhotoError: (String) -> Unit,
) {
    val semantic = StayLynfTheme.semanticColors
    val categories = listOf("Wi-Fi / Internet", "Plumbing", "Electrical", "Housekeeping", "Other")
    var selectedCategory by remember { mutableStateOf(categories.first()) }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var titleError by remember { mutableStateOf<String?>(null) }
    var photoUri by remember { mutableStateOf<Uri?>(null) }

    val photoCapture = rememberStayLynfPhotoCapture(
        title = "Attach Issue Photo",
        onPhotoSelected = { uri -> photoUri = uri },
        onError = onPhotoError,
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Raise Maintenance Issue", style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close")
                }
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                categories.forEach { cat ->
                    val selected = cat == selectedCategory
                    Surface(
                        onClick = { selectedCategory = cat },
                        shape = CircleShape,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        border = if (selected) null else BorderStroke(1.dp, semantic.cardBorder),
                    ) {
                        Text(
                            text = cat,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
            }

            StayLynfTextField(
                value = title,
                onValueChange = {
                    title = it
                    titleError = null
                },
                label = "Issue Title",
                placeholder = "e.g., Bathroom tap leaking",
                errorText = titleError,
            )

            StayLynfTextField(
                value = description,
                onValueChange = { description = it },
                label = "Details (Optional)",
                placeholder = "Share location or best time to inspect...",
                singleLine = false,
            )

            Surface(
                onClick = { photoCapture.openChooser() },
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val uri = photoUri
                    if (uri != null) {
                        CapturedPhotoThumbnail(uri = uri, size = 48.dp)
                        Text(
                            "Photo attached ✓ (tap to retake)",
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.paid,
                        )
                    } else {
                        Icon(
                            Icons.Outlined.CameraAlt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text("Attach Photo Proof (Camera / Gallery)", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            StayLynfPrimaryButton(
                text = "Submit Ticket",
                onClick = {
                    if (title.trim().length < 3) {
                        titleError = "Enter a short title for the issue"
                    } else {
                        onSubmit(selectedCategory, title.trim(), description.trim(), photoUri?.toString())
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
