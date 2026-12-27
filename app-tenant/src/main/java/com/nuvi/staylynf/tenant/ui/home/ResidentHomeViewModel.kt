package com.nuvi.staylynf.tenant.ui.home

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nuvi.staylynf.core.database.StayLynfDatabase
import com.nuvi.staylynf.core.model.ComplaintStatus
import com.nuvi.staylynf.core.model.InvoiceStatus
import com.nuvi.staylynf.tenant.data.TenantSyncRepository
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

@Immutable
data class ResidentInvoiceLineUi(
    val label: String,
    val amount: Double,
    val itemType: String,
)

@Immutable
data class ResidentInvoiceUi(
    val id: String,
    val propertyId: String,
    val billingMonth: String,
    val totalAmount: Double,
    val paidAmount: Double,
    val status: InvoiceStatus,
    val dueDate: String,
    val items: ImmutableList<ResidentInvoiceLineUi>,
) {
    val remainingDue: Double get() = (totalAmount - paidAmount).coerceAtLeast(0.0)
}

@Immutable
data class ResidentNoticeSummaryUi(
    val id: String,
    val title: String,
    val body: String,
)

@Immutable
data class ResidentComplaintSummaryUi(
    val id: String,
    val title: String,
    val category: String,
    val status: ComplaintStatus,
)

@Immutable
data class ResidentDashboardUiState(
    val residentName: String = "Resident",
    val propertyId: String? = null,
    val propertyName: String = "My PG",
    val propertyCity: String = "",
    val ownerUpiId: String? = null,
    val roomAndBedLabel: String = "",
    val agreedRent: Double = 0.0,
    val securityDeposit: Double = 0.0,
    val isSyncing: Boolean = false,
    val syncError: String? = null,
    val pendingSyncCount: Int = 0,
    val invoices: ImmutableList<ResidentInvoiceUi> = persistentListOf(),
    val latestNotice: ResidentNoticeSummaryUi? = null,
    val activeComplaint: ResidentComplaintSummaryUi? = null,
) {
    val currentInvoice: ResidentInvoiceUi? get() = invoices.firstOrNull()
    val pastInvoices: ImmutableList<ResidentInvoiceUi> get() = invoices.drop(1).toImmutableList()
}

@OptIn(ExperimentalCoroutinesApi::class)
class ResidentHomeViewModel(
    private val database: StayLynfDatabase,
    private val syncRepository: TenantSyncRepository,
) : ViewModel() {

    private val isSyncing = MutableStateFlow(false)
    private val syncError = MutableStateFlow<String?>(null)

    init {
        refresh()
    }

    private val metaFlow = combine(
        isSyncing,
        syncError,
        database.syncOutboxDao().observePendingCount(),
    ) { syncing, err, pending -> Triple(syncing, err, pending) }

    val uiState: StateFlow<ResidentDashboardUiState> = combine(
        database.propertyDao().observeProperties(),
        database.propertyDao().observeActiveResidentStay(),
    ) { props, stay -> props.firstOrNull() to stay }
        .flatMapLatest { (property, stay) ->
            if (stay == null) {
                combine(metaFlow, flowOf(Unit)) { (syncing, err, pending), _ ->
                    ResidentDashboardUiState(
                        isSyncing = syncing,
                        syncError = err,
                        pendingSyncCount = pending,
                    )
                }
            } else {
                val propertyId = property?.id ?: stay.propertyId
                combine(
                    database.billingDao().observeInvoicesForTenancy(stay.id),
                    database.billingDao().observeInvoiceItemsForProperty(propertyId),
                    database.billingDao().observeNotices(propertyId),
                    database.billingDao().observeComplaints(propertyId),
                    metaFlow,
                ) { invoices, allItems, notices, complaints, (syncing, err, pending) ->
                    val itemsByInv = allItems.groupBy { it.invoiceId }
                    val uiInvoices = invoices.map { inv ->
                        val lines = itemsByInv[inv.id].orEmpty().map {
                            ResidentInvoiceLineUi(it.label, it.amount, it.itemType)
                        }.ifEmpty {
                            listOf(ResidentInvoiceLineUi("Monthly Rent", inv.totalAmount, "RENT"))
                        }.toImmutableList()

                        ResidentInvoiceUi(
                            id = inv.id,
                            propertyId = inv.propertyId,
                            billingMonth = inv.billingMonth,
                            totalAmount = inv.totalAmount,
                            paidAmount = inv.paidAmount,
                            status = runCatching { InvoiceStatus.valueOf(inv.status) }
                                .getOrDefault(InvoiceStatus.DUE),
                            dueDate = inv.dueDate,
                            items = lines,
                        )
                    }.toImmutableList()

                    val latestNotice = notices.firstOrNull()?.let {
                        ResidentNoticeSummaryUi(it.id, it.title, it.body)
                    }
                    val activeComplaint = complaints
                        .firstOrNull { it.status != ComplaintStatus.RESOLVED.name }
                        ?.let {
                            ResidentComplaintSummaryUi(
                                id = it.id,
                                title = it.title,
                                category = it.category,
                                status = runCatching { ComplaintStatus.valueOf(it.status) }
                                    .getOrDefault(ComplaintStatus.OPEN),
                            )
                        }

                    ResidentDashboardUiState(
                        residentName = stay.tenantName.substringBefore(" ").ifBlank { "Resident" },
                        propertyId = propertyId,
                        propertyName = property?.name ?: "My PG",
                        propertyCity = property?.city.orEmpty(),
                        ownerUpiId = property?.upiId,
                        roomAndBedLabel = "${stay.roomNumber} (${stay.bedLabel})",
                        agreedRent = stay.agreedRent,
                        securityDeposit = stay.securityDeposit,
                        isSyncing = syncing,
                        syncError = err,
                        pendingSyncCount = pending,
                        invoices = uiInvoices,
                        latestNotice = latestNotice,
                        activeComplaint = activeComplaint,
                    )
                }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ResidentDashboardUiState(isSyncing = true),
        )

    fun refresh() {
        viewModelScope.launch {
            isSyncing.value = true
            syncError.value = null
            val res = syncRepository.pullResidentInvoices()
            res.onFailure { err ->
                syncError.value = "Could not sync latest bills: ${err.localizedMessage ?: "Offline"}"
            }
            isSyncing.value = false
        }
    }

    fun submitUpiProof(
        invoice: ResidentInvoiceUi,
        upiRef: String,
        proofUri: String?,
    ) {
        viewModelScope.launch {
            syncRepository.submitUpiPaymentProof(
                propertyId = invoice.propertyId,
                invoiceId = invoice.id,
                amount = invoice.remainingDue,
                upiRef = upiRef,
                proofUri = proofUri,
            )
        }
    }

    class Factory(
        private val database: StayLynfDatabase,
        private val syncRepository: TenantSyncRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ResidentHomeViewModel(database, syncRepository) as T
        }
    }
}
