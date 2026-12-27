package com.nuvi.staylynf.owner.ui.ledger

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nuvi.staylynf.core.database.StayLynfDatabase
import com.nuvi.staylynf.core.database.entity.PaymentEntity
import com.nuvi.staylynf.core.database.entity.SyncOutboxEntity
import com.nuvi.staylynf.core.model.BillingCalculator
import com.nuvi.staylynf.core.model.InvoiceStatus
import com.nuvi.staylynf.core.model.PaymentMode
import com.nuvi.staylynf.core.model.PaymentVerificationStatus
import com.nuvi.staylynf.core.model.SyncState
import com.nuvi.staylynf.core.sync.SyncCoordinator
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

enum class LedgerFilter {
    ALL,
    OVERDUE,
    PARTIAL,
    UPI_REVIEW,
    PAID,
}

@Immutable
data class InvoiceLineUi(
    val label: String,
    val amount: Double,
)

@Immutable
data class PaymentEntryUi(
    val id: String,
    val amount: Double,
    val mode: PaymentMode,
    val subtitle: String,
    val upiRef: String? = null,
    val verificationStatus: PaymentVerificationStatus = PaymentVerificationStatus.APPROVED,
    val syncState: SyncState = SyncState.SYNCED,
)

@Immutable
data class InvoiceUiItem(
    val id: String,
    val tenantName: String,
    val roomLabel: String,
    val billingMonthLabel: String,
    val summarySubtitle: String,
    val overdueLabel: String? = null,
    val items: ImmutableList<InvoiceLineUi>,
    val payments: ImmutableList<PaymentEntryUi>,
    val status: InvoiceStatus,
    val syncState: SyncState = SyncState.SYNCED,
) {
    val totalAmount: Double get() = items.sumOf { it.amount }
    val approvedPaidAmount: Double
        get() = payments
            .filter { it.verificationStatus == PaymentVerificationStatus.APPROVED }
            .sumOf { it.amount }
    val remainingDue: Double get() = (totalAmount - approvedPaidAmount).coerceAtLeast(0.0)
}

@Immutable
data class RentLedgerUiState(
    val billingMonthLabel: String = "December 2026",
    val searchQuery: String = "",
    val selectedFilter: LedgerFilter = LedgerFilter.ALL,
    val invoices: ImmutableList<InvoiceUiItem>,
) {
    val filteredInvoices: ImmutableList<InvoiceUiItem>
        get() = invoices
            .filter { inv ->
                searchQuery.isBlank() ||
                    inv.tenantName.contains(searchQuery, ignoreCase = true) ||
                    inv.roomLabel.contains(searchQuery, ignoreCase = true)
            }
            .filter { inv ->
                when (selectedFilter) {
                    LedgerFilter.ALL -> true
                    LedgerFilter.OVERDUE -> inv.status == InvoiceStatus.OVERDUE
                    LedgerFilter.PARTIAL -> inv.status == InvoiceStatus.PARTIAL
                    LedgerFilter.UPI_REVIEW -> inv.status == InvoiceStatus.PENDING_VERIFICATION
                    LedgerFilter.PAID -> inv.status == InvoiceStatus.PAID
                }
            }
            .toImmutableList()

    val collectedTotal: Double get() = invoices.sumOf { it.approvedPaidAmount }
    val pendingTotal: Double get() = invoices.sumOf { it.remainingDue }
    val upiReviewCount: Int get() = invoices.count { it.status == InvoiceStatus.PENDING_VERIFICATION }
}

class RentLedgerViewModel(
    private val database: StayLynfDatabase,
    private val syncCoordinator: SyncCoordinator,
) : ViewModel() {

    private val _uiState = MutableStateFlow(sampleInitialLedger())
    val uiState: StateFlow<RentLedgerUiState> = _uiState.asStateFlow()

    fun onSearchChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun onFilterSelect(filter: LedgerFilter) {
        _uiState.update { it.copy(selectedFilter = filter) }
    }

    fun getInvoiceById(invoiceId: String): InvoiceUiItem? =
        _uiState.value.invoices.firstOrNull { it.id == invoiceId }

    /**
     * Records an offline-first Cash / UPI / Bank payment:
     * 1. Updates UI state immediately (<16ms) with `SyncState.PENDING` badge.
     * 2. Atomically writes PaymentEntity + SyncOutboxEntity in Room @Transaction.
     * 3. Triggers WorkManagerSyncCoordinator to sync when online.
     */
    fun recordPayment(
        invoiceId: String,
        amount: Double,
        mode: PaymentMode,
        note: String,
    ) {
        val paymentId = UUID.randomUUID().toString()
        val clientMutationId = UUID.randomUUID().toString()
        val nowMs = System.currentTimeMillis()

        var computedNewStatus = InvoiceStatus.PARTIAL

        _uiState.update { state ->
            val updated = state.invoices.map { inv ->
                if (inv.id != invoiceId) inv
                else {
                    val newEntry = PaymentEntryUi(
                        id = paymentId,
                        amount = amount,
                        mode = mode,
                        subtitle = note.ifBlank { "Recorded offline • Just now" },
                        verificationStatus = PaymentVerificationStatus.APPROVED,
                        syncState = SyncState.PENDING,
                    )
                    val newPayments = (listOf(newEntry) + inv.payments).toImmutableList()
                    val newApprovedTotal = newPayments
                        .filter { it.verificationStatus == PaymentVerificationStatus.APPROVED }
                        .sumOf { it.amount }
                    val hasPending = newPayments.any {
                        it.verificationStatus == PaymentVerificationStatus.PENDING_APPROVAL
                    }
                    computedNewStatus = BillingCalculator.computeInvoiceStatus(
                        totalAmount = inv.totalAmount,
                        approvedPaidAmount = newApprovedTotal,
                        hasPendingUpiProof = hasPending,
                        isPastDueDate = inv.overdueLabel != null,
                    )
                    inv.copy(
                        payments = newPayments,
                        status = computedNewStatus,
                        syncState = SyncState.PENDING,
                    )
                }
            }.toImmutableList()
            state.copy(invoices = updated)
        }

        // Persist atomically into Room + sync_outbox and enqueue WorkManager
        viewModelScope.launch {
            val payloadJson = """{"clientMutationId":"$clientMutationId","amount":$amount,"mode":"${mode.name}","note":"${note.replace("\"", "'")}"}"""
            database.billingDao().recordOfflinePaymentTransaction(
                payment = PaymentEntity(
                    id = paymentId,
                    propertyId = "active-property",
                    invoiceId = invoiceId,
                    clientMutationId = clientMutationId,
                    amount = amount,
                    mode = mode.name,
                    note = note.ifBlank { null },
                    paidAtEpochMs = nowMs,
                    syncState = SyncState.PENDING.name,
                ),
                updatedInvoiceStatus = computedNewStatus.name,
                outboxEntry = SyncOutboxEntity(
                    clientMutationId = clientMutationId,
                    entityType = "PAYMENT",
                    entityId = paymentId,
                    endpointPath = "/api/v1/properties/active-property/invoices/$invoiceId/payments",
                    httpMethod = "POST",
                    payloadJson = payloadJson,
                    createdAtEpochMs = nowMs,
                ),
            )
            syncCoordinator.requestImmediateSync()
        }
    }

    fun verifyTenantUpiPayment(invoiceId: String, paymentId: String, approve: Boolean) {
        _uiState.update { state ->
            val updated = state.invoices.map { inv ->
                if (inv.id != invoiceId) inv
                else {
                    val newPayments = inv.payments.map { p ->
                        if (p.id != paymentId) p
                        else p.copy(
                            verificationStatus = if (approve) {
                                PaymentVerificationStatus.APPROVED
                            } else {
                                PaymentVerificationStatus.REJECTED
                            },
                        )
                    }.toImmutableList()

                    val approvedTotal = newPayments
                        .filter { it.verificationStatus == PaymentVerificationStatus.APPROVED }
                        .sumOf { it.amount }
                    val hasPending = newPayments.any {
                        it.verificationStatus == PaymentVerificationStatus.PENDING_APPROVAL
                    }
                    val newStatus = BillingCalculator.computeInvoiceStatus(
                        totalAmount = inv.totalAmount,
                        approvedPaidAmount = approvedTotal,
                        hasPendingUpiProof = hasPending,
                        isPastDueDate = inv.overdueLabel != null,
                    )
                    inv.copy(payments = newPayments, status = newStatus)
                }
            }.toImmutableList()
            state.copy(invoices = updated)
        }
    }

    private fun sampleInitialLedger(): RentLedgerUiState {
        val list = listOf(
            InvoiceUiItem(
                id = "inv-rohan",
                tenantName = "Rohan Sharma",
                roomLabel = "Rm 201",
                billingMonthLabel = "December 2026 Invoice",
                summarySubtitle = "Rent ₹9,500 + Elec ₹620",
                items = listOf(
                    InvoiceLineUi("Base Rent", 9500.0),
                    InvoiceLineUi("Room 201 Electricity (65 units)", 620.0),
                ).toImmutableList(),
                payments = listOf(
                    PaymentEntryUi(
                        id = "pay-rohan-upi",
                        amount = 10120.0,
                        mode = PaymentMode.UPI,
                        subtitle = "Uploaded by Rohan • Today, 10:15 AM",
                        upiRef = "434298112",
                        verificationStatus = PaymentVerificationStatus.PENDING_APPROVAL,
                    ),
                ).toImmutableList(),
                status = InvoiceStatus.PENDING_VERIFICATION,
            ),
            InvoiceUiItem(
                id = "inv-kabir",
                tenantName = "Kabir Verma",
                roomLabel = "Rm 104",
                billingMonthLabel = "December 2026 Invoice",
                summarySubtitle = "Paid ₹5,000 / ₹10,678",
                items = listOf(
                    InvoiceLineUi("Base Rent", 9500.0),
                    InvoiceLineUi("Room 104 Electricity (185 units × ₹9.50 ÷ 2 tenants, 31 days)", 878.0),
                    InvoiceLineUi("Laundry Add-on", 300.0),
                ).toImmutableList(),
                payments = listOf(
                    PaymentEntryUi(
                        id = "pay-kabir-cash",
                        amount = 5000.0,
                        mode = PaymentMode.CASH,
                        subtitle = "Dec 5 • Recorded by Warden",
                        verificationStatus = PaymentVerificationStatus.APPROVED,
                        syncState = SyncState.PENDING,
                    ),
                    PaymentEntryUi(
                        id = "pay-kabir-upi",
                        amount = 5678.0,
                        mode = PaymentMode.UPI,
                        subtitle = "Uploaded by Kabir • Today, 11:20 AM",
                        upiRef = "434219881",
                        verificationStatus = PaymentVerificationStatus.PENDING_APPROVAL,
                    ),
                ).toImmutableList(),
                status = InvoiceStatus.PARTIAL,
                syncState = SyncState.PENDING,
            ),
            InvoiceUiItem(
                id = "inv-siddharth",
                tenantName = "Siddharth Nair",
                roomLabel = "Rm 302",
                billingMonthLabel = "December 2026 Invoice",
                summarySubtitle = "Rent ₹9,500 + Elec ₹350",
                overdueLabel = "6d Overdue",
                items = listOf(
                    InvoiceLineUi("Base Rent", 9500.0),
                    InvoiceLineUi("Room 302 Electricity", 350.0),
                ).toImmutableList(),
                payments = emptyList<PaymentEntryUi>().toImmutableList(),
                status = InvoiceStatus.OVERDUE,
            ),
            InvoiceUiItem(
                id = "inv-aarav",
                tenantName = "Aarav Mehta",
                roomLabel = "Rm 101",
                billingMonthLabel = "December 2026 Invoice",
                summarySubtitle = "Paid in full",
                items = listOf(InvoiceLineUi("Base Rent", 9500.0)).toImmutableList(),
                payments = listOf(
                    PaymentEntryUi(
                        id = "pay-aarav-upi",
                        amount = 9500.0,
                        mode = PaymentMode.UPI,
                        subtitle = "Dec 3 • Verified UPI",
                        upiRef = "433910023",
                        verificationStatus = PaymentVerificationStatus.APPROVED,
                    ),
                ).toImmutableList(),
                status = InvoiceStatus.PAID,
            ),
        ).toImmutableList()

        return RentLedgerUiState(invoices = list)
    }

    class Factory(
        private val database: StayLynfDatabase,
        private val syncCoordinator: SyncCoordinator,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return RentLedgerViewModel(database, syncCoordinator) as T
        }
    }
}
