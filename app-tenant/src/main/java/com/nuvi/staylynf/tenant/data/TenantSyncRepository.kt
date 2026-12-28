package com.nuvi.staylynf.tenant.data

import com.nuvi.staylynf.core.auth.StayLynfAuthManager
import com.nuvi.staylynf.core.database.StayLynfDatabase
import com.nuvi.staylynf.core.database.entity.ComplaintEntity
import com.nuvi.staylynf.core.database.entity.InvoiceEntity
import com.nuvi.staylynf.core.database.entity.InvoiceItemEntity
import com.nuvi.staylynf.core.database.entity.PaymentEntity
import com.nuvi.staylynf.core.database.entity.PropertyEntity
import com.nuvi.staylynf.core.database.entity.SyncOutboxEntity
import com.nuvi.staylynf.core.database.entity.TenancyEntity
import com.nuvi.staylynf.core.model.ComplaintStatus
import com.nuvi.staylynf.core.model.InvoiceStatus
import com.nuvi.staylynf.core.model.PaymentMode
import com.nuvi.staylynf.core.model.PaymentVerificationStatus
import com.nuvi.staylynf.core.model.SyncState
import com.nuvi.staylynf.core.model.TenancyStatus
import com.nuvi.staylynf.core.model.UserRole
import com.nuvi.staylynf.core.network.StayLynfApiService
import com.nuvi.staylynf.core.network.dto.JoinByInviteRequestDto
import com.nuvi.staylynf.core.network.dto.JoinByInviteResponseDto
import com.nuvi.staylynf.core.sync.SyncCoordinator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Offline-first repository for StayLynf Resident (:app-tenant).
 * Room DB is SSOT; every write persists locally + enqueues an idempotent sync_outbox mutation.
 */
class TenantSyncRepository(
    private val authManager: StayLynfAuthManager,
    private val database: StayLynfDatabase,
    private val apiService: StayLynfApiService,
    private val syncCoordinator: SyncCoordinator,
) {

    /**
     * Redeems a 6-digit PG Owner Invite Code against live Cloudflare D1 (`POST /api/v1/tenancies/join`),
     * persists the active stay & property into Room, and pulls the resident's invoices.
     */
    suspend fun joinByInviteCode(inviteCode: String): Result<JoinByInviteResponseDto> = runCatching {
        apiService.getMe()
        val joined = apiService.joinByInviteCode(JoinByInviteRequestDto(inviteCode = inviteCode.trim()))
        val todayIso = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val currentUser = authManager.currentUser.value
        val propertyId = "pg-${joined.tenancyId}"

        withContext(Dispatchers.IO) {
            database.clearAllTables()
        }

        database.propertyDao().upsertProperty(
            PropertyEntity(
                id = propertyId,
                ownerId = "",
                name = joined.propertyName,
                address = joined.city,
                city = joined.city,
                currentUserRole = UserRole.TENANT.name,
                syncState = SyncState.SYNCED.name,
            ),
        )
        database.propertyDao().upsertTenancies(
            listOf(
                TenancyEntity(
                    id = joined.tenancyId,
                    propertyId = propertyId,
                    bedId = "bed-${joined.tenancyId}",
                    roomNumber = joined.roomNumber,
                    bedLabel = joined.bedLabel,
                    tenantUserId = currentUser?.uid,
                    tenantName = currentUser?.displayName?.takeIf { it.isNotBlank() } ?: "Resident",
                    tenantPhone = currentUser?.phoneNumber.orEmpty(),
                    inviteCode = inviteCode.trim(),
                    moveInDate = todayIso,
                    agreedRent = joined.agreedRent,
                    securityDeposit = joined.securityDeposit,
                    status = TenancyStatus.ACTIVE.name,
                    syncState = SyncState.SYNCED.name,
                ),
            ),
        )

        // Best-effort initial invoice pull right after joining
        runCatching { pullResidentInvoices() }
        joined
    }

    /**
     * Pulls the resident's real invoices, line items (rent + electricity breakdown), and payments
     * from Cloudflare D1 (`GET /api/v1/tenancies/my-invoices`) into Room SSOT.
     */
    suspend fun pullResidentInvoices(): Result<Int> {
        syncCoordinator.requestImmediateSync()
        return runCatching {
            // BUG-10: Refresh stay & property details (Wi-Fi password, House Rules, Owner UPI ID)
            runCatching {
                val stayDto = apiService.getMyStay().stay
                val propDto = stayDto?.property
                if (stayDto != null && propDto != null) {
                    database.propertyDao().upsertProperty(
                        PropertyEntity(
                            id = propDto.id,
                            ownerId = propDto.ownerId,
                            name = propDto.name,
                            address = propDto.address,
                            city = propDto.city,
                            upiId = propDto.upiId,
                            electricityRatePerUnit = propDto.electricityRatePerUnit,
                            billingDay = propDto.billingDay,
                            billingCycleType = propDto.billingCycleType,
                            wifiName = propDto.wifiName,
                            wifiPassword = propDto.wifiPassword,
                            houseRules = propDto.houseRules,
                            currentUserRole = UserRole.TENANT.name,
                            syncState = SyncState.SYNCED.name,
                        ),
                    )
                }
            }

            val invoices = apiService.getMyInvoices().invoices
            if (invoices.isNotEmpty()) {
                database.billingDao().upsertInvoices(
                    invoices.map { inv ->
                        InvoiceEntity(
                            id = inv.id,
                            propertyId = inv.propertyId,
                            tenancyId = inv.tenancyId,
                            billingMonth = inv.billingMonth,
                            totalAmount = inv.totalAmount,
                            paidAmount = inv.paidAmount,
                            status = inv.status,
                            dueDate = inv.dueDate,
                            syncState = SyncState.SYNCED.name,
                        )
                    },
                )
                val allItems = invoices.flatMap { inv ->
                    inv.items.map { item ->
                        InvoiceItemEntity(
                            id = item.id,
                            invoiceId = item.invoiceId,
                            itemType = item.itemType,
                            label = item.label,
                            amount = item.amount,
                            metadataJson = item.metadataJson,
                        )
                    }
                }
                if (allItems.isNotEmpty()) {
                    database.billingDao().upsertInvoiceItems(allItems)
                }

                val allPayments = invoices.flatMap { inv ->
                    inv.payments.map { p ->
                        PaymentEntity(
                            id = p.id,
                            propertyId = p.propertyId,
                            invoiceId = p.invoiceId,
                            clientMutationId = p.clientMutationId,
                            amount = p.amount,
                            mode = p.mode,
                            upiRef = p.upiRef,
                            proofR2Key = p.proofR2Key,
                            verificationStatus = p.verificationStatus,
                            note = p.note,
                            paidAtEpochMs = p.paidAt,
                            syncState = SyncState.SYNCED.name,
                        )
                    }
                }
                if (allPayments.isNotEmpty()) {
                    database.billingDao().upsertPayments(allPayments)
                }
            }

            // Also pull latest resident maintenance ticket statuses (OPEN -> IN_PROGRESS -> RESOLVED)
            runCatching {
                val remoteComplaints = apiService.getMyComplaints().complaints
                if (remoteComplaints.isNotEmpty()) {
                    database.billingDao().upsertComplaints(
                        remoteComplaints.map { c ->
                            ComplaintEntity(
                                id = c.id,
                                propertyId = c.propertyId,
                                tenancyId = c.tenancyId,
                                category = c.category,
                                title = c.title,
                                description = c.description,
                                photoR2Key = c.photoR2Key,
                                status = c.status,
                                assignedToUserId = c.assignedToUserId,
                                createdAtEpochMs = c.createdAt,
                                updatedAtEpochMs = c.updatedAt,
                                syncState = SyncState.SYNCED.name,
                            )
                        },
                    )
                }
            }
            invoices.size
        }
    }

    /**
     * Records a tenant-submitted UPI payment proof (UTR + optional screenshot) offline-first
     * with `PENDING_APPROVAL` status until the PG Owner verifies it.
     */
    suspend fun submitUpiPaymentProof(
        propertyId: String,
        invoiceId: String,
        amount: Double,
        upiRef: String,
        proofUri: String?,
    ) {
        val paymentId = UUID.randomUUID().toString()
        val clientMutationId = UUID.randomUUID().toString()
        val nowMs = System.currentTimeMillis()
        val cleanUtr = upiRef.trim()

        database.billingDao().upsertPayment(
            PaymentEntity(
                id = paymentId,
                propertyId = propertyId,
                invoiceId = invoiceId,
                clientMutationId = clientMutationId,
                amount = amount,
                mode = PaymentMode.UPI.name,
                upiRef = cleanUtr,
                proofR2Key = proofUri,
                verificationStatus = PaymentVerificationStatus.PENDING_APPROVAL.name,
                note = "UTR: $cleanUtr",
                paidAtEpochMs = nowMs,
                syncState = SyncState.PENDING.name,
            ),
        )
        database.billingDao().applyOptimisticPaymentToInvoice(
            invoiceId = invoiceId,
            deltaAmount = 0.0, // Remains unapproved until owner verifies
            newStatus = InvoiceStatus.PENDING_VERIFICATION.name,
            syncState = SyncState.PENDING.name,
        )
        val proofKey = proofUri?.takeIf { it.isNotBlank() } ?: "utr:$cleanUtr"
        database.syncOutboxDao().enqueue(
            SyncOutboxEntity(
                clientMutationId = clientMutationId,
                entityType = "UPI_PROOF",
                entityId = paymentId,
                endpointPath = "/api/v1/tenancies/my-invoices/$invoiceId/upi-proof",
                httpMethod = "POST",
                payloadJson = """{"clientMutationId":"$clientMutationId","amount":$amount,"upiRef":"${escapeJson(cleanUtr)}","proofR2Key":"${escapeJson(proofKey)}"}""",
                createdAtEpochMs = nowMs,
            ),
        )
        syncCoordinator.requestImmediateSync()
    }

    /**
     * Creates a new resident maintenance complaint offline-first in Room + sync_outbox.
     */
    suspend fun raiseComplaint(
        propertyId: String,
        tenancyId: String,
        tenantName: String,
        roomNumber: String,
        category: String,
        title: String,
        description: String,
        photoUri: String?,
    ) {
        val complaintId = UUID.randomUUID().toString()
        val nowMs = System.currentTimeMillis()
        val cleanTitle = title.trim()
        val cleanDesc = description.trim().ifBlank { cleanTitle }

        database.billingDao().upsertComplaints(
            listOf(
                ComplaintEntity(
                    id = complaintId,
                    propertyId = propertyId,
                    tenancyId = tenancyId,
                    tenantName = tenantName,
                    roomNumber = roomNumber,
                    category = category,
                    title = cleanTitle,
                    description = cleanDesc,
                    photoR2Key = photoUri,
                    status = ComplaintStatus.OPEN.name,
                    createdAtEpochMs = nowMs,
                    updatedAtEpochMs = nowMs,
                    syncState = SyncState.PENDING.name,
                ),
            ),
        )
        database.syncOutboxDao().enqueue(
            SyncOutboxEntity(
                clientMutationId = UUID.randomUUID().toString(),
                entityType = "COMPLAINT",
                entityId = complaintId,
                endpointPath = "/api/v1/tenancies/my-complaints",
                httpMethod = "POST",
                payloadJson = """{"id":"$complaintId","category":"${escapeJson(category)}","title":"${escapeJson(cleanTitle)}","description":"${escapeJson(cleanDesc)}"}""",
                createdAtEpochMs = nowMs,
            ),
        )
        syncCoordinator.requestImmediateSync()
    }

    suspend fun clearLocalSessionAndSignOut() {
        withContext(Dispatchers.IO) {
            database.clearAllTables()
        }
        authManager.signOut()
    }

    private fun escapeJson(value: String): String =
        value
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "")
}
