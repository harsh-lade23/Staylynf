package com.nuvi.staylynf.core.model

data class Tenancy(
    val id: String,
    val propertyId: String,
    val bedId: String,
    val roomNumber: String = "",
    val bedLabel: String = "",
    val tenantUserId: String? = null,
    val tenantName: String,
    val tenantPhone: String,
    val inviteCode: String,
    val moveInDate: String, // ISO YYYY-MM-DD
    val noticeDate: String? = null,
    val moveOutDate: String? = null,
    val agreedRent: Double,
    val securityDeposit: Double = 0.0,
    val noticePeriodDays: Int = 30,
    val kycR2Key: String? = null,
    val status: TenancyStatus = TenancyStatus.ACTIVE,
    val syncState: SyncState = SyncState.SYNCED,
)

data class MeterReading(
    val id: String,
    val propertyId: String,
    val roomId: String,
    val billingMonth: String, // YYYY-MM
    val previousReading: Double,
    val currentReading: Double,
    val ratePerUnit: Double,
    val photoR2Key: String? = null,
    val recordedAtEpochMs: Long,
    val syncState: SyncState = SyncState.SYNCED,
)

data class Invoice(
    val id: String,
    val propertyId: String,
    val tenancyId: String,
    val tenantName: String = "",
    val roomNumber: String = "",
    val billingMonth: String, // YYYY-MM
    val totalAmount: Double,
    val paidAmount: Double = 0.0,
    val status: InvoiceStatus = InvoiceStatus.DUE,
    val dueDate: String, // ISO YYYY-MM-DD
    val items: List<InvoiceItem> = emptyList(),
    val payments: List<Payment> = emptyList(),
    val syncState: SyncState = SyncState.SYNCED,
) {
    val remainingDue: Double
        get() = (totalAmount - paidAmount).coerceAtLeast(0.0)
}

data class InvoiceItem(
    val id: String,
    val invoiceId: String,
    val itemType: InvoiceItemType,
    val label: String,
    val amount: Double,
    val metadataJson: String? = null,
)

data class Payment(
    val id: String,
    val propertyId: String,
    val invoiceId: String,
    val clientMutationId: String,
    val amount: Double,
    val mode: PaymentMode,
    val upiRef: String? = null,
    val proofR2Key: String? = null,
    val verificationStatus: PaymentVerificationStatus = PaymentVerificationStatus.APPROVED,
    val note: String? = null,
    val paidAtEpochMs: Long,
    val syncState: SyncState = SyncState.SYNCED,
)

data class Complaint(
    val id: String,
    val propertyId: String,
    val tenancyId: String,
    val tenantName: String = "",
    val roomNumber: String = "",
    val category: String,
    val title: String,
    val description: String,
    val photoR2Key: String? = null,
    val status: ComplaintStatus = ComplaintStatus.OPEN,
    val assignedToUserId: String? = null,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val syncState: SyncState = SyncState.SYNCED,
)

data class Notice(
    val id: String,
    val propertyId: String,
    val floorId: String? = null,
    val title: String,
    val body: String,
    val createdAtEpochMs: Long,
    val syncState: SyncState = SyncState.SYNCED,
)
