package com.nuvi.staylynf.owner.ui.operations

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Router
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.nuvi.staylynf.core.designsystem.component.StatusDot
import com.nuvi.staylynf.core.designsystem.component.StatusPill
import com.nuvi.staylynf.core.designsystem.component.StatusTone
import com.nuvi.staylynf.core.designsystem.component.StayLynfCard
import com.nuvi.staylynf.core.designsystem.component.StayLynfOutlinedButton
import com.nuvi.staylynf.core.designsystem.component.StayLynfPrimaryButton
import com.nuvi.staylynf.core.designsystem.component.StayLynfTextField
import com.nuvi.staylynf.core.designsystem.theme.StayLynfTheme
import com.nuvi.staylynf.core.model.ComplaintStatus

@Immutable
data class ComplaintUiItem(
    val id: String,
    val category: String,
    val title: String,
    val subtitle: String,
    val timeAgo: String,
    val status: ComplaintStatus,
    val hasPhoto: Boolean = false,
)

@Immutable
data class NoticeUiItem(
    val id: String,
    val title: String,
    val body: String,
    val audience: String,
    val timeAgo: String,
)

/**
 * Figma Frame `1:1311` — Issues & Notices Screen (Complaints Board + Property Broadcasts).
 */
@Composable
fun IssuesAndNoticesScreen(
    modifier: Modifier = Modifier,
) {
    val semantic = StayLynfTheme.semanticColors
    var selectedSegment by remember { mutableStateOf(0) } // 0 = Complaints, 1 = Notices
    var selectedStatusFilter by remember { mutableStateOf<ComplaintStatus?>(null) }
    var showNewNoticeDialog by remember { mutableStateOf(false) }

    var complaints by remember {
        mutableStateOf(
            listOf(
                ComplaintUiItem(
                    id = "c-1",
                    category = "Wi-Fi / Internet",
                    title = "Router on Floor 2 keeps disconnecting",
                    subtitle = "Room 203 • Rohan Sharma",
                    timeAgo = "2h ago",
                    status = ComplaintStatus.OPEN,
                    hasPhoto = true,
                ),
                ComplaintUiItem(
                    id = "c-2",
                    category = "Plumbing",
                    title = "Bathroom tap leaking continuously",
                    subtitle = "Room 104 • Assigned to Suresh (Warden)",
                    timeAgo = "5h ago",
                    status = ComplaintStatus.IN_PROGRESS,
                ),
                ComplaintUiItem(
                    id = "c-3",
                    category = "Electrical",
                    title = "Corridor tube light flickering",
                    subtitle = "Floor 1 • Aarav Mehta",
                    timeAgo = "Yesterday",
                    status = ComplaintStatus.OPEN,
                ),
                ComplaintUiItem(
                    id = "c-4",
                    category = "Housekeeping",
                    title = "Common dining area deep cleaning",
                    subtitle = "Ground Floor • Assigned to Suresh (Warden)",
                    timeAgo = "1d ago",
                    status = ComplaintStatus.IN_PROGRESS,
                ),
            ),
        )
    }

    var notices by remember {
        mutableStateOf(
            listOf(
                NoticeUiItem(
                    id = "n-1",
                    title = "Water tank cleaning tomorrow",
                    body = "Overhead water tank cleaning is scheduled from 10 AM to 12 PM. Please store water in advance.",
                    audience = "All Floors",
                    timeAgo = "3h ago",
                ),
                NoticeUiItem(
                    id = "n-2",
                    title = "Wi-Fi Password Updated",
                    body = "Floor 2 fiber router password has been updated. Check the My PG tab in StayLynf Resident.",
                    audience = "Floor 2",
                    timeAgo = "2d ago",
                ),
            ),
        )
    }

    val openCount = complaints.count { it.status == ComplaintStatus.OPEN }
    val inProgressCount = complaints.count { it.status == ComplaintStatus.IN_PROGRESS }
    val filteredComplaints = complaints.filter {
        selectedStatusFilter == null || it.status == selectedStatusFilter
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            if (selectedSegment == 1) {
                ExtendedFloatingActionButton(
                    onClick = { showNewNoticeDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White,
                    shape = CircleShape,
                    icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                    text = { Text("Post Notice", style = MaterialTheme.typography.labelLarge) },
                )
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding()),
        ) {
            // Top Segmented Toggle Bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .statusBarsPadding(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(4.dp),
                ) {
                    SegmentTab(
                        label = "Complaints (${complaints.count { it.status != ComplaintStatus.RESOLVED }})",
                        selected = selectedSegment == 0,
                        onClick = { selectedSegment = 0 },
                        modifier = Modifier.weight(1f),
                    )
                    SegmentTab(
                        label = "Notices",
                        selected = selectedSegment == 1,
                        onClick = { selectedSegment = 1 },
                        modifier = Modifier.weight(1f),
                    )
                }
                HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)
            }

            if (selectedSegment == 0) {
                // Complaints Filter Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StatusFilterPill(
                        label = "All",
                        selected = selectedStatusFilter == null,
                        dotColor = null,
                        onClick = { selectedStatusFilter = null },
                    )
                    StatusFilterPill(
                        label = "Open ($openCount)",
                        selected = selectedStatusFilter == ComplaintStatus.OPEN,
                        dotColor = semantic.overdue,
                        onClick = { selectedStatusFilter = ComplaintStatus.OPEN },
                    )
                    StatusFilterPill(
                        label = "In Progress ($inProgressCount)",
                        selected = selectedStatusFilter == ComplaintStatus.IN_PROGRESS,
                        dotColor = semantic.partial,
                        onClick = { selectedStatusFilter = ComplaintStatus.IN_PROGRESS },
                    )
                    StatusFilterPill(
                        label = "Resolved",
                        selected = selectedStatusFilter == ComplaintStatus.RESOLVED,
                        dotColor = null,
                        onClick = { selectedStatusFilter = ComplaintStatus.RESOLVED },
                    )
                }

                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(items = filteredComplaints, key = { it.id }) { item ->
                        ComplaintCard(
                            item = item,
                            onAssignWarden = {
                                complaints = complaints.map {
                                    if (it.id == item.id) {
                                        it.copy(
                                            status = ComplaintStatus.IN_PROGRESS,
                                            subtitle = "${it.subtitle.substringBefore("•").trim()} • Assigned to Suresh (Warden)",
                                        )
                                    } else it
                                }
                            },
                            onMarkInProgress = {
                                complaints = complaints.map {
                                    if (it.id == item.id) it.copy(status = ComplaintStatus.IN_PROGRESS) else it
                                }
                            },
                            onMarkResolved = {
                                complaints = complaints.map {
                                    if (it.id == item.id) it.copy(status = ComplaintStatus.RESOLVED) else it
                                }
                            },
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(items = notices, key = { it.id }) { notice ->
                        StayLynfCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                StatusPill(
                                    label = notice.audience,
                                    tone = StatusTone.NEUTRAL,
                                    icon = Icons.Outlined.Campaign,
                                )
                                Text(
                                    text = notice.timeAgo,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(notice.title, style = MaterialTheme.typography.titleMedium)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = notice.body,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNewNoticeDialog) {
        var title by remember { mutableStateOf("") }
        var body by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewNoticeDialog = false },
            title = { Text("Broadcast Notice", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    StayLynfTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = "Title",
                        placeholder = "e.g., Water tank cleaning tomorrow",
                    )
                    StayLynfTextField(
                        value = body,
                        onValueChange = { body = it },
                        label = "Message",
                        placeholder = "Details for tenants...",
                        singleLine = false,
                    )
                }
            },
            confirmButton = {
                StayLynfPrimaryButton(
                    text = "Post Notice",
                    onClick = {
                        if (title.isNotBlank()) {
                            notices = listOf(
                                NoticeUiItem(
                                    id = "n-${notices.size + 1}",
                                    title = title.trim(),
                                    body = body.trim().ifBlank { title.trim() },
                                    audience = "All Floors",
                                    timeAgo = "Just now",
                                ),
                            ) + notices
                            showNewNoticeDialog = false
                        }
                    },
                )
            },
            dismissButton = {
                TextButton(onClick = { showNewNoticeDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun SegmentTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .heightIn(min = 42.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) MaterialTheme.colorScheme.surface else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StatusFilterPill(
    label: String,
    selected: Boolean,
    dotColor: Color?,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        border = if (selected) null else BorderStroke(1.dp, StayLynfTheme.semanticColors.cardBorder),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (dotColor != null && !selected) {
                StatusDot(color = dotColor)
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun ComplaintCard(
    item: ComplaintUiItem,
    onAssignWarden: () -> Unit,
    onMarkInProgress: () -> Unit,
    onMarkResolved: () -> Unit,
) {
    val semantic = StayLynfTheme.semanticColors

    StayLynfCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusPill(label = item.category, tone = StatusTone.NEUTRAL, icon = null)
                val (label, tone) = when (item.status) {
                    ComplaintStatus.OPEN -> "Open" to StatusTone.OVERDUE
                    ComplaintStatus.ASSIGNED, ComplaintStatus.IN_PROGRESS -> "In Progress" to StatusTone.PARTIAL
                    ComplaintStatus.RESOLVED -> "Resolved" to StatusTone.PAID
                }
                StatusPill(label = label, tone = tone, icon = null)
            }
            Text(
                text = item.timeAgo,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(item.title, style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (item.hasPhoto) {
                Column(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Router,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                    Text("Photo", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        if (item.status == ComplaintStatus.OPEN) {
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            ) {
                StayLynfOutlinedButton(text = "Assign to Warden", onClick = onAssignWarden)
                StayLynfPrimaryButton(text = "Mark In Progress", onClick = onMarkInProgress)
            }
        } else if (item.status == ComplaintStatus.IN_PROGRESS || item.status == ComplaintStatus.ASSIGNED) {
            Spacer(modifier = Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Button(
                    onClick = onMarkResolved,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = semantic.paid, contentColor = Color.White),
                    modifier = Modifier.heightIn(min = 44.dp),
                ) {
                    Text("Mark Resolved", style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.size(6.dp))
                    Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}
