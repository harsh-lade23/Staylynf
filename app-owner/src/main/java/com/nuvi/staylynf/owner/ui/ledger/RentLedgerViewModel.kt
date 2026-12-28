package com.nuvi.staylynf.owner.ui.ledger

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nuvi.staylynf.core.database.StayLynfDatabase
import com.nuvi.staylynf.core.model.BillingCalculator
import com.nuvi.staylynf.core.model.InvoiceStatus
import com.nuvi.staylynf.core.model.PaymentMode
import com.nuvi.staylynf.core.model.PaymentVerificationStatus
import com.nuvi.staylynf.core.model.SyncState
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
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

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
    val activePropertyId: String? = null,
    val propertyName: String = "StayLynf PG",
    val propertyAddress: String = "",
    val billingMonthLabel: String = "",
    val searchQuery: String = "",
    val selectedFilter: LedgerFilter = LedgerFilter.ALL,
    val invoices: ImmutableList<InvoiceUiItem> = persistentListOf(),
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

@OptIn(ExperimentalCoroutinesApi::class)
class RentLedgerViewModel(
    private val database: StayLynfDatabase,
    private val syncRepository: OwnerSyncRepository,
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedFilter = MutableStateFlow(LedgerFilter.ALL)
    // BUG-17: Support real previous/next month navigation
    private val monthOffset = MutableStateFlow(0)

    private fun monthKeyForOffset(offset: Int): Pair<String, String> {
        val cal = Calendar.getInstance().apply { add(Calendar.MONTH, offset) }
        val key = SimpleDateFormat("yyyy-MM", Locale.US).format(cal.time)
        val label = SimpleDateFormat("MMMM yyyy", Locale.US).format(cal.time)
        return key to label
    }

    fun selectPreviousMonth() {
        monthOffset.value -= 1
    }

    fun selectNextMonth() {
        monthOffset.value += 1
    }

    val uiState: StateFlow<RentLedgerUiState> = combine(
        database.propertyDao().observeProperties(),
        monthOffset,
    ) { properties, offset -> properties.firstOrNull() to monthKeyForOffset(offset) }
        .flatMapLatest { (property, monthPair) ->
            val (monthKey, monthLabel) = monthPair
            if (property == null) {
                flowOf(RentLedgerUiState(billingMonthLabel = monthLabel))
            } else {
                val propertyId = property.id
                combine(
                    database.billingDao().observeInvoicesForMonth(propertyId, monthKey),
                    database.billingDao().observeInvoiceItemsForProperty(propertyId),
                    database.billingDao().observePaymentsForProperty(propertyId),
                    combine(searchQuery, selectedFilter) { q, f -> q to f },
                ) { invoices, allItems, allPayments, filterPair ->
                    val (query, filter) = filterPair
                    val itemsByInvoice = allItems.groupBy { it.invoiceId }
                    val paymentsByInvoice = allPayments.groupBy { it.invoiceId }

                    val uiInvoices = invoices.map { inv ->
                        val lines = itemsByInvoice[inv.id].orEmpty().map {
                            InvoiceLineUi(label = it.label, amount = it.amount)
                        }.ifEmpty {
                            listOf(InvoiceLineUi(label = "Monthly Rent", amount = inv.totalAmount))
                        }.toImmutableList()

                        val payments = paymentsByInvoice[inv.id].orEmpty().map { p ->
                            PaymentEntryUi(
                                id = p.id,
                                amount = p.amount,
                                mode = runCatching { PaymentMode.valueOf(p.mode) }
                                    .getOrDefault(PaymentMode.CASH),
                                subtitle = p.note ?: "${p.mode} payment",
                                upiRef = p.upiRef,
                                verificationStatus = runCatching {
                                    PaymentVerificationStatus.valueOf(p.verificationStatus)
                                }.getOrDefault(PaymentVerificationStatus.APPROVED),
                                syncState = runCatching { SyncState.valueOf(p.syncState) }
                                    .getOrDefault(SyncState.SYNCED),
                            )
                        }.toImmutableList()

                        val status = runCatching { InvoiceStatus.valueOf(inv.status) }
                            .getOrDefault(InvoiceStatus.DUE)

                        val summary = when (status) {
                            InvoiceStatus.PAID -> "Paid in full"
                            InvoiceStatus.PARTIAL -> "Paid ${com.nuvi.staylynf.core.common.IndianCurrencyFormatter.format(inv.paidAmount)} / ${com.nuvi.staylynf.core.common.IndianCurrencyFormatter.format(inv.totalAmount)}"
                            InvoiceStatus.PENDING_VERIFICATION -> "UPI proof pending approval"
                            else -> "Due by ${inv.dueDate}"
                        }

                        InvoiceUiItem(
                            id = inv.id,
                            tenantName = inv.tenantName.ifBlank { "Tenant" },
                            roomLabel = inv.roomNumber.ifBlank { "Room" },
                            billingMonthLabel = "$monthLabel Invoice",
                            summarySubtitle = summary,
                            overdueLabel = if (status == InvoiceStatus.OVERDUE) "Overdue" else null,
                            items = lines,
                            payments = payments,
                            status = status,
                            syncState = runCatching { SyncState.valueOf(inv.syncState) }
                                .getOrDefault(SyncState.SYNCED),
                        )
                    }.toImmutableList()

                    RentLedgerUiState(
                        activePropertyId = propertyId,
                        propertyName = property.name,
                        propertyAddress = property.address,
                        billingMonthLabel = monthLabel,
                        searchQuery = query,
                        selectedFilter = filter,
                        invoices = uiInvoices,
                    )
                }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = RentLedgerUiState(billingMonthLabel = monthKeyForOffset(0).second),
        )

    fun onSearchChange(query: String) {
        searchQuery.value = query
    }

    fun onFilterSelect(filter: LedgerFilter) {
        selectedFilter.value = filter
    }

    fun getInvoiceById(invoiceId: String): InvoiceUiItem? =
        uiState.value.invoices.firstOrNull { it.id == invoiceId }

    fun recordPayment(
        invoiceId: String,
        amount: Double,
        mode: PaymentMode,
        note: String,
    ) {
        val propertyId = uiState.value.activePropertyId ?: return
        val invoice = getInvoiceById(invoiceId) ?: return
        val newApprovedTotal = invoice.approvedPaidAmount + amount
        val hasPending = invoice.payments.any {
            it.verificationStatus == PaymentVerificationStatus.PENDING_APPROVAL
        }
        val newStatus = BillingCalculator.computeInvoiceStatus(
            totalAmount = invoice.totalAmount,
            approvedPaidAmount = newApprovedTotal,
            hasPendingUpiProof = hasPending,
            isPastDueDate = invoice.overdueLabel != null,
        )

        viewModelScope.launch {
            syncRepository.recordOfflinePayment(
                propertyId = propertyId,
                invoiceId = invoiceId,
                amount = amount,
                mode = mode,
                note = note,
                updatedInvoiceStatus = newStatus,
            )
        }
    }

    fun verifyTenantUpiPayment(invoiceId: String, paymentId: String, approve: Boolean) {
        val propertyId = uiState.value.activePropertyId ?: return
        val invoice = getInvoiceById(invoiceId) ?: return
        val updatedPayments = invoice.payments.map { p ->
            if (p.id != paymentId) p
            else p.copy(
                verificationStatus = if (approve) {
                    PaymentVerificationStatus.APPROVED
                } else {
                    PaymentVerificationStatus.REJECTED
                },
            )
        }
        val approvedTotal = updatedPayments
            .filter { it.verificationStatus == PaymentVerificationStatus.APPROVED }
            .sumOf { it.amount }
        val hasPending = updatedPayments.any {
            it.verificationStatus == PaymentVerificationStatus.PENDING_APPROVAL
        }
        val newStatus = BillingCalculator.computeInvoiceStatus(
            totalAmount = invoice.totalAmount,
            approvedPaidAmount = approvedTotal,
            hasPendingUpiProof = hasPending,
            isPastDueDate = invoice.overdueLabel != null,
        )

        viewModelScope.launch {
            syncRepository.verifyTenantUpiPayment(
                propertyId = propertyId,
                invoiceId = invoiceId,
                paymentId = paymentId,
                approve = approve,
                newPaidAmount = approvedTotal,
                newInvoiceStatus = newStatus,
            )
        }
    }

    class Factory(
        private val database: StayLynfDatabase,
        private val syncRepository: OwnerSyncRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return RentLedgerViewModel(database, syncRepository) as T
        }
    }
}
