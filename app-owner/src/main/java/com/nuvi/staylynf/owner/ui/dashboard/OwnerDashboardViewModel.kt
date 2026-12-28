package com.nuvi.staylynf.owner.ui.dashboard

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nuvi.staylynf.core.database.StayLynfDatabase
import com.nuvi.staylynf.core.model.BedStatus
import com.nuvi.staylynf.core.model.ComplaintStatus
import com.nuvi.staylynf.core.model.InvoiceStatus
import com.nuvi.staylynf.core.model.UserRole
import com.nuvi.staylynf.owner.data.OwnerSyncRepository
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ActivityKind {
    PAYMENT,
    ELECTRICITY,
    COMPLAINT,
}

@Immutable
data class DashboardActivityItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val kind: ActivityKind,
)

@Immutable
data class OwnerDashboardUiState(
    val propertyName: String = "My PG",
    val role: UserRole = UserRole.OWNER,
    val isOnline: Boolean = true,
    val isSyncing: Boolean = false,
    val syncError: String? = null,
    val pendingSyncCount: Int = 0,
    val billingMonthLabel: String = "",
    val collectedAmount: Double = 0.0,
    val expectedAmount: Double = 0.0,
    val pendingAmount: Double = 0.0,
    val pendingTenantsCount: Int = 0,
    val occupiedBeds: Int = 0,
    val totalBeds: Int = 0,
    val pendingUpiApprovals: Int = 0,
    val openIssuesCount: Int = 0,
    val meterReadingsDueCount: Int = 0,
    val moveInsTodayLabel: String = "0 Check-ins today",
    val recentActivity: ImmutableList<DashboardActivityItem> = persistentListOf(),
) {
    val collectionProgress: Float
        get() = if (expectedAmount > 0) (collectedAmount / expectedAmount).toFloat().coerceIn(0f, 1f) else 0f

    val collectedPercent: Int
        get() = (collectionProgress * 100).toInt()

    val occupancyPercent: Int
        get() = if (totalBeds > 0) ((occupiedBeds * 100) / totalBeds) else 0
}

@OptIn(ExperimentalCoroutinesApi::class)
class OwnerDashboardViewModel(
    private val database: StayLynfDatabase,
    private val syncRepository: OwnerSyncRepository,
) : ViewModel() {

    private val activeRole = MutableStateFlow(UserRole.OWNER)
    private val isSyncing = MutableStateFlow(false)
    private val syncError = MutableStateFlow<String?>(null)
    private val monthKey = syncRepository.currentBillingMonthKey()
    private val monthLabel = "${syncRepository.currentBillingMonthLabel()} Collection"

    init {
        refreshFromCloud()
    }

    private val syncMetaFlow = combine(
        database.syncOutboxDao().observePendingCount(),
        activeRole,
        isSyncing,
        syncError,
    ) { pending, role, syncing, error ->
        SyncMeta(pending, role, syncing, error)
    }

    val uiState: StateFlow<OwnerDashboardUiState> = database.propertyDao()
        .observeProperties()
        .flatMapLatest { properties ->
            val activeProperty = properties.firstOrNull()
            if (activeProperty == null) {
                combine(syncMetaFlow, flowOf(Unit)) { meta, _ ->
                    OwnerDashboardUiState(
                        propertyName = "Set Up Your PG",
                        role = meta.role,
                        isOnline = meta.pending == 0 && meta.error == null,
                        isSyncing = meta.syncing,
                        syncError = meta.error,
                        pendingSyncCount = meta.pending,
                        billingMonthLabel = monthLabel,
                    )
                }
            } else {
                val propertyId = activeProperty.id
                combine(
                    database.propertyDao().observeBedsForProperty(propertyId),
                    database.billingDao().observeInvoicesForMonth(propertyId, monthKey),
                    database.billingDao().observeComplaints(propertyId),
                    syncMetaFlow,
                ) { beds, invoices, complaints, meta ->
                    val totalBeds = beds.size
                    val occupiedBeds = beds.count { it.status != BedStatus.VACANT.name }

                    val expectedAmount = invoices.sumOf { it.totalAmount }
                    val collectedAmount = invoices.sumOf { it.paidAmount }
                    val pendingAmount = (expectedAmount - collectedAmount).coerceAtLeast(0.0)
                    val pendingTenants = invoices.count {
                        it.status != InvoiceStatus.PAID.name && (it.totalAmount - it.paidAmount) > 0.0
                    }
                    val upiReviewCount = invoices.count {
                        it.status == InvoiceStatus.PENDING_VERIFICATION.name
                    }
                    val openIssues = complaints.count {
                        it.status != ComplaintStatus.RESOLVED.name
                    }

                    val activity = buildList {
                        invoices
                            .filter { it.paidAmount > 0.0 }
                            .take(3)
                            .forEach { inv ->
                                add(
                                    DashboardActivityItem(
                                        id = "inv-${inv.id}",
                                        title = "${inv.tenantName.ifBlank { "Tenant" }} • Paid ${com.nuvi.staylynf.core.common.IndianCurrencyFormatter.format(inv.paidAmount)}",
                                        subtitle = "${inv.roomNumber.ifBlank { "Room" }} • ${inv.status.replace('_', ' ')}",
                                        kind = ActivityKind.PAYMENT,
                                    ),
                                )
                            }
                        complaints.take(3).forEach { c ->
                            add(
                                DashboardActivityItem(
                                    id = "cmp-${c.id}",
                                    title = "${c.category} • ${c.title}",
                                    subtitle = "${c.roomNumber.ifBlank { "Property" }} • ${c.status.replace('_', ' ')}",
                                    kind = ActivityKind.COMPLAINT,
                                ),
                            )
                        }
                    }.take(5).toImmutableList()

                    // BUG-18: Derive role strictly from real PropertyEntity.currentUserRole
                    val resolvedRole = runCatching { UserRole.valueOf(activeProperty.currentUserRole) }
                        .getOrDefault(UserRole.OWNER)

                    OwnerDashboardUiState(
                        propertyName = activeProperty.name,
                        role = resolvedRole,
                        isOnline = meta.error == null,
                        isSyncing = meta.syncing,
                        syncError = meta.error,
                        pendingSyncCount = meta.pending,
                        billingMonthLabel = monthLabel,
                        collectedAmount = collectedAmount,
                        expectedAmount = expectedAmount,
                        pendingAmount = pendingAmount,
                        pendingTenantsCount = pendingTenants,
                        occupiedBeds = occupiedBeds,
                        totalBeds = totalBeds,
                        pendingUpiApprovals = upiReviewCount,
                        openIssuesCount = openIssues,
                        meterReadingsDueCount = 0,
                        moveInsTodayLabel = "$occupiedBeds / $totalBeds beds occupied",
                        recentActivity = activity,
                    )
                }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = OwnerDashboardUiState(billingMonthLabel = monthLabel, isSyncing = true),
        )

    private data class SyncMeta(
        val pending: Int,
        val role: UserRole,
        val syncing: Boolean,
        val error: String?,
    )

    fun toggleRolePreview() {
        activeRole.value = if (activeRole.value == UserRole.OWNER) UserRole.WARDEN else UserRole.OWNER
    }

    fun refreshFromCloud() {
        viewModelScope.launch {
            isSyncing.value = true
            syncError.value = null
            val result = syncRepository.pullAllForActiveProperty()
            result.onFailure { err ->
                syncError.value = "Could not sync with server: ${err.localizedMessage ?: "Offline"}"
            }
            isSyncing.value = false
        }
    }

    class Factory(
        private val database: StayLynfDatabase,
        private val syncRepository: OwnerSyncRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return OwnerDashboardViewModel(database, syncRepository) as T
        }
    }
}
