package com.nuvi.staylynf.owner.ui.dashboard

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nuvi.staylynf.core.database.StayLynfDatabase
import com.nuvi.staylynf.core.model.UserRole
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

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
    val propertyName: String = "GreenView Residency",
    val role: UserRole = UserRole.OWNER,
    val isOnline: Boolean = true,
    val pendingSyncCount: Int = 0,
    val billingMonthLabel: String = "December 2026 Collection",
    val collectedAmount: Double = 142500.0,
    val expectedAmount: Double = 182000.0,
    val pendingAmount: Double = 39500.0,
    val pendingTenantsCount: Int = 5,
    val occupiedBeds: Int = 28,
    val totalBeds: Int = 32,
    val pendingUpiApprovals: Int = 3,
    val openIssuesCount: Int = 3,
    val meterReadingsDueCount: Int = 2,
    val moveInsTodayLabel: String = "1 Check-in (Room 201)",
    val recentActivity: ImmutableList<DashboardActivityItem> = persistentListOf(
        DashboardActivityItem(
            id = "act-1",
            title = "Rohan Sharma • Paid ₹8,500 (UPI)",
            subtitle = "Room 104 • Today, 10:15 AM",
            kind = ActivityKind.PAYMENT,
        ),
        DashboardActivityItem(
            id = "act-2",
            title = "Room 204 • Electricity split ₹1,420",
            subtitle = "149 units @ ₹9.50/unit • Yesterday",
            kind = ActivityKind.ELECTRICITY,
        ),
        DashboardActivityItem(
            id = "act-3",
            title = "Complaint #18 • Wi-Fi issue in Room 102",
            subtitle = "Reported by Ankit • 2 hrs ago",
            kind = ActivityKind.COMPLAINT,
        ),
    ),
) {
    val collectionProgress: Float
        get() = if (expectedAmount > 0) (collectedAmount / expectedAmount).toFloat().coerceIn(0f, 1f) else 0f

    val collectedPercent: Int
        get() = (collectionProgress * 100).toInt()

    val occupancyPercent: Int
        get() = if (totalBeds > 0) ((occupiedBeds * 100) / totalBeds) else 0
}

class OwnerDashboardViewModel(
    database: StayLynfDatabase,
) : ViewModel() {

    private val activeRole = MutableStateFlow(UserRole.OWNER)

    val uiState: StateFlow<OwnerDashboardUiState> = combine(
        database.propertyDao().observeProperties(),
        database.syncOutboxDao().observePendingCount(),
        activeRole,
    ) { properties, pendingSyncCount, role ->
        val activeProperty = properties.firstOrNull()
        OwnerDashboardUiState(
            propertyName = activeProperty?.name ?: "GreenView Residency",
            role = role,
            isOnline = pendingSyncCount == 0,
            pendingSyncCount = pendingSyncCount,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = OwnerDashboardUiState(),
    )

    fun toggleRolePreview() {
        activeRole.value = if (activeRole.value == UserRole.OWNER) UserRole.WARDEN else UserRole.OWNER
    }

    class Factory(private val database: StayLynfDatabase) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return OwnerDashboardViewModel(database) as T
        }
    }
}
