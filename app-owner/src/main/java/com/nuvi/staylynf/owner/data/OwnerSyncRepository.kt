package com.nuvi.staylynf.owner.data

import com.nuvi.staylynf.core.auth.StayLynfAuthManager
import com.nuvi.staylynf.core.database.StayLynfDatabase
import com.nuvi.staylynf.core.database.entity.BedEntity
import com.nuvi.staylynf.core.database.entity.ComplaintEntity
import com.nuvi.staylynf.core.database.entity.FloorEntity
import com.nuvi.staylynf.core.database.entity.InvoiceEntity
import com.nuvi.staylynf.core.database.entity.InvoiceItemEntity
import com.nuvi.staylynf.core.database.entity.NoticeEntity
import com.nuvi.staylynf.core.database.entity.PaymentEntity
import com.nuvi.staylynf.core.database.entity.PropertyEntity
import com.nuvi.staylynf.core.database.entity.RoomEntity
import com.nuvi.staylynf.core.database.entity.RoomTypeEntity
import com.nuvi.staylynf.core.database.entity.SyncOutboxEntity
import com.nuvi.staylynf.core.database.entity.TenancyEntity
import com.nuvi.staylynf.core.model.BedStatus
import com.nuvi.staylynf.core.model.ComplaintStatus
import com.nuvi.staylynf.core.model.InvoiceItemType
import com.nuvi.staylynf.core.model.InvoiceStatus
import com.nuvi.staylynf.core.model.PaymentMode
import com.nuvi.staylynf.core.model.PaymentVerificationStatus
import com.nuvi.staylynf.core.model.SyncState
import com.nuvi.staylynf.core.model.TenancyStatus
import com.nuvi.staylynf.core.network.StayLynfApiService
import com.nuvi.staylynf.core.network.dto.CreatePropertyRequestDto
import com.nuvi.staylynf.core.sync.SyncCoordinator
import kotlinx.coroutines.flow.first
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.random.Random

/**
 * Single offline-first coordinator for StayLynf Manager (:app-owner).
 * - Room DB is always the Single Source of Truth for UI.
 * - Every write persists to Room immediately and either executes live or queues in `sync_outbox`
 *   for WorkManager to drain into Cloudflare D1.
 * - `pullAllForActiveProperty()` hydrates Room from live Cloudflare D1 on login / refresh.
 */
class OwnerSyncRepository(
    private val authManager: StayLynfAuthManager,
    private val database: StayLynfDatabase,
    private val apiService: StayLynfApiService,
    private val syncCoordinator: SyncCoordinator,
) {

    fun currentBillingMonthKey(): String =
        SimpleDateFormat("yyyy-MM", Locale.US).format(Date())

    fun currentBillingMonthLabel(): String =
        SimpleDateFormat("MMMM yyyy", Locale.US).format(Date())

    /**
     * Pulls Properties, Floors, Rooms/Beds, and current-month Invoices from live Cloudflare D1
     * into Room SSOT. Safe to call offline (errors are caught cleanly without crashing UI).
     */
    suspend fun pullAllForActiveProperty(): Result<Int> {
        syncCoordinator.requestImmediateSync()
        return runCatching {
            val properties = apiService.getProperties().properties
            if (properties.isNotEmpty()) {
                database.propertyDao().upsertProperties(
                    properties.map { dto ->
                        PropertyEntity(
                            id = dto.id,
                            ownerId = dto.ownerId,
                            name = dto.name,
                            address = dto.address,
                            city = dto.city,
                            upiId = dto.upiId,
                            electricityRatePerUnit = dto.electricityRatePerUnit,
                            billingDay = dto.billingDay,
                            billingCycleType = dto.billingCycleType,
                            wifiName = dto.wifiName,
                            wifiPassword = dto.wifiPassword,
                            houseRules = dto.houseRules,
                            currentUserRole = dto.role,
                            syncState = SyncState.SYNCED.name,
                        )
                    },
                )
            }

            val activeProperty = database.propertyDao().observeProperties().first().firstOrNull()
                ?: return@runCatching 0
            val propertyId = activeProperty.id

            // Pull Floors
            runCatching {
                val floors = apiService.getFloors(propertyId).floors
                if (floors.isNotEmpty()) {
                    database.propertyDao().upsertFloors(
                        floors.map { f ->
                            FloorEntity(
                                id = f.id,
                                propertyId = f.propertyId,
                                name = f.name,
                                wingLabel = f.wingLabel,
                                sortOrder = f.sortOrder,
                                isArchived = f.isArchived,
                            )
                        },
                    )
                }
            }

            // Pull Rooms & Beds
            runCatching {
                val rooms = apiService.getRooms(propertyId).rooms
                if (rooms.isNotEmpty()) {
                    database.propertyDao().upsertRooms(
                        rooms.map { r ->
                            RoomEntity(
                                id = r.id,
                                propertyId = r.propertyId,
                                floorId = r.floorId,
                                roomTypeId = r.roomTypeId,
                                roomTypeName = r.roomTypeName,
                                roomNumber = r.roomNumber,
                                electricityMode = r.electricityMode,
                                hasSubMeter = r.hasSubMeter,
                                customRentOverride = r.customRentOverride,
                                baseRent = r.baseRent,
                                syncState = SyncState.SYNCED.name,
                            )
                        },
                    )
                    val allBeds = rooms.flatMap { r ->
                        r.beds.map { b ->
                            BedEntity(
                                id = b.id,
                                roomId = b.roomId,
                                bedLabel = b.bedLabel,
                                customRentOverride = b.customRentOverride,
                                effectiveRent = b.effectiveRent,
                                status = b.status,
                            )
                        }
                    }
                    if (allBeds.isNotEmpty()) {
                        database.propertyDao().upsertBeds(allBeds)
                    }
                }
            }

            // Pull Tenancies first so Invoices & Complaints can be enriched with tenantName & roomNumber
            val roomNumberByBedId = mutableMapOf<String, String>()
            runCatching {
                val rooms = apiService.getRooms(propertyId).rooms
                rooms.forEach { r ->
                    r.beds.forEach { b -> roomNumberByBedId[b.id] = r.roomNumber }
                }
            }
            val tenancyById = mutableMapOf<String, com.nuvi.staylynf.core.network.dto.TenancyDto>()
            runCatching {
                val tenancies = apiService.getTenancies(propertyId).tenancies
                tenancies.forEach { tenancyById[it.id] = it }
                if (tenancies.isNotEmpty()) {
                    database.propertyDao().upsertTenancies(
                        tenancies.map { t ->
                            TenancyEntity(
                                id = t.id,
                                propertyId = t.propertyId,
                                bedId = t.bedId,
                                tenantUserId = t.tenantUserId,
                                tenantName = t.tenantName,
                                tenantPhone = t.tenantPhone,
                                inviteCode = t.inviteCode,
                                moveInDate = t.moveInDate,
                                noticeDate = t.noticeDate,
                                moveOutDate = t.moveOutDate,
                                agreedRent = t.agreedRent,
                                securityDeposit = t.securityDeposit,
                                noticePeriodDays = t.noticePeriodDays,
                                kycR2Key = t.kycR2Key,
                                status = t.status,
                                syncState = SyncState.SYNCED.name,
                            )
                        },
                    )
                }
            }

            // Pull Current Month Invoices + Line Items + Payments
            runCatching {
                val monthKey = currentBillingMonthKey()
                val invoices = apiService.getPropertyInvoices(propertyId, monthKey).invoices
                if (invoices.isNotEmpty()) {
                    database.billingDao().upsertInvoices(
                        invoices.map { inv ->
                            val tenant = tenancyById[inv.tenancyId]
                            val roomNum = tenant?.let { roomNumberByBedId[it.bedId] }.orEmpty()
                            InvoiceEntity(
                                id = inv.id,
                                propertyId = inv.propertyId,
                                tenancyId = inv.tenancyId,
                                tenantName = tenant?.tenantName.orEmpty(),
                                roomNumber = roomNum,
                                billingMonth = inv.billingMonth,
                                totalAmount = inv.totalAmount,
                                paidAmount = inv.paidAmount,
                                status = inv.status,
                                dueDate = inv.dueDate,
                                syncState = SyncState.SYNCED.name,
                            )
                        },
                    )
                    val items = invoices.flatMap { inv ->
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
                    if (items.isNotEmpty()) {
                        database.billingDao().deleteInvoiceItemsForInvoices(invoices.map { it.id })
                        database.billingDao().upsertInvoiceItems(items)
                    }

                    val payments = invoices.flatMap { inv ->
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
                    if (payments.isNotEmpty()) database.billingDao().upsertPayments(payments)
                }
            }

            // Pull Complaints & Notices (BUG-09)
            runCatching {
                val complaints = apiService.getComplaints(propertyId).complaints
                if (complaints.isNotEmpty()) {
                    database.billingDao().upsertComplaints(
                        complaints.map { c ->
                            val tenant = tenancyById[c.tenancyId]
                            val roomNum = tenant?.let { roomNumberByBedId[it.bedId] }.orEmpty()
                            ComplaintEntity(
                                id = c.id,
                                propertyId = c.propertyId,
                                tenancyId = c.tenancyId,
                                tenantName = tenant?.tenantName.orEmpty(),
                                roomNumber = roomNum,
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
            runCatching {
                val notices = apiService.getNotices(propertyId).notices
                if (notices.isNotEmpty()) {
                    database.billingDao().upsertNotices(
                        notices.map { n ->
                            NoticeEntity(
                                id = n.id,
                                propertyId = n.propertyId,
                                floorId = n.floorId,
                                title = n.title,
                                body = n.body,
                                createdAtEpochMs = n.createdAt,
                                syncState = SyncState.SYNCED.name,
                            )
                        },
                    )
                }
            }

            properties.size
        }
    }

    /**
     * Creates a new PG Property in Cloudflare D1 (if online) or queues it in `sync_outbox` (if offline),
     * and persists Property + starter Floor 1 + starter Room Types into Room immediately.
     */
    suspend fun createProperty(
        name: String,
        cityAndLocality: String,
        upiId: String?,
        electricityRatePerUnit: Double,
        billingDay: Int,
    ): String {
        val ownerUid = authManager.currentUser.value?.uid ?: "offline-owner"
        val cleanName = name.trim()
        val cleanCity = cityAndLocality.trim()
        val cleanUpi = upiId?.trim()?.ifBlank { null }

        // Try live Cloudflare creation first so we receive the canonical D1 property UUID
        val remoteCreated = runCatching {
            apiService.createProperty(
                CreatePropertyRequestDto(
                    name = cleanName,
                    address = cleanCity,
                    city = cleanCity,
                    upiId = cleanUpi,
                    electricityRatePerUnit = electricityRatePerUnit,
                    billingDay = billingDay,
                ),
            )
        }.getOrNull()

        val propertyId = remoteCreated?.id ?: UUID.randomUUID().toString()
        val syncState = if (remoteCreated != null) SyncState.SYNCED else SyncState.PENDING

        val dao = database.propertyDao()
        dao.upsertProperty(
            PropertyEntity(
                id = propertyId,
                ownerId = remoteCreated?.ownerId?.ifBlank { ownerUid } ?: ownerUid,
                name = cleanName,
                address = cleanCity,
                city = cleanCity,
                upiId = cleanUpi,
                electricityRatePerUnit = electricityRatePerUnit,
                billingDay = billingDay,
                syncState = syncState.name,
            ),
        )

        // Fetch canonical server-seeded floors when created online so addRoom uses real D1 floorIds
        val remoteFloors = if (remoteCreated != null) {
            runCatching { apiService.getFloors(propertyId).floors }.getOrNull()
        } else null

        if (!remoteFloors.isNullOrEmpty()) {
            dao.upsertFloors(
                remoteFloors.map { f ->
                    FloorEntity(
                        id = f.id,
                        propertyId = f.propertyId,
                        name = f.name,
                        wingLabel = f.wingLabel,
                        sortOrder = f.sortOrder,
                        isArchived = f.isArchived,
                    )
                },
            )
        } else {
            dao.upsertFloors(
                listOf(
                    FloorEntity(
                        id = UUID.randomUUID().toString(),
                        propertyId = propertyId,
                        name = "Floor 1",
                        sortOrder = 1,
                    ),
                ),
            )
        }
        dao.upsertRoomTypes(
            listOf(
                RoomTypeEntity(
                    id = UUID.randomUUID().toString(),
                    propertyId = propertyId,
                    name = "AC 2-Sharing",
                    defaultBedCapacity = 2,
                    defaultMonthlyRent = 9500.0,
                    amenitiesJson = """["AC","WIFI","ATTACHED_BATH"]""",
                    isDefault = true,
                ),
                RoomTypeEntity(
                    id = UUID.randomUUID().toString(),
                    propertyId = propertyId,
                    name = "Non-AC 3-Sharing",
                    defaultBedCapacity = 3,
                    defaultMonthlyRent = 7000.0,
                    amenitiesJson = """["WIFI"]""",
                    isDefault = false,
                ),
            ),
        )

        if (remoteCreated == null) {
            val mutationId = UUID.randomUUID().toString()
            val upiJson = cleanUpi?.let { "\"${escapeJson(it)}\"" } ?: "null"
            val payload = """{"name":"${escapeJson(cleanName)}","address":"${escapeJson(cleanCity)}","city":"${escapeJson(cleanCity)}","upiId":$upiJson,"electricityRatePerUnit":$electricityRatePerUnit,"billingDay":$billingDay}"""
            database.syncOutboxDao().enqueue(
                SyncOutboxEntity(
                    clientMutationId = mutationId,
                    entityType = "PROPERTY",
                    entityId = propertyId,
                    endpointPath = "/api/v1/properties",
                    httpMethod = "POST",
                    payloadJson = payload,
                    createdAtEpochMs = System.currentTimeMillis(),
                ),
            )
            syncCoordinator.requestImmediateSync()
        }

        return propertyId
    }

    suspend fun addRoom(
        propertyId: String,
        roomNumber: String,
        floorName: String,
        isAc: Boolean,
        bedCount: Int,
        monthlyRent: Double,
    ) {
        val dao = database.propertyDao()
        val existingFloors = dao.observeFloors(propertyId).first()
        val matchedFloor = existingFloors.firstOrNull { it.name.equals(floorName, ignoreCase = true) }
        val nowMs = System.currentTimeMillis()
        val floorId = matchedFloor?.id ?: UUID.randomUUID().toString().also { newFloorId ->
            val sortOrder = existingFloors.size + 1
            dao.upsertFloors(
                listOf(
                    FloorEntity(
                        id = newFloorId,
                        propertyId = propertyId,
                        name = floorName,
                        sortOrder = sortOrder,
                    ),
                ),
            )
            // Enqueue floor creation BEFORE room creation so Cloudflare D1 never 404s on new floors (BUG-12)
            database.syncOutboxDao().enqueue(
                SyncOutboxEntity(
                    clientMutationId = UUID.randomUUID().toString(),
                    entityType = "FLOOR",
                    entityId = newFloorId,
                    endpointPath = "/api/v1/properties/$propertyId/floors",
                    httpMethod = "POST",
                    payloadJson = """{"id":"$newFloorId","name":"${escapeJson(floorName)}","sortOrder":$sortOrder}""",
                    createdAtEpochMs = nowMs,
                ),
            )
        }

        val roomId = UUID.randomUUID().toString()
        val sharingLabel = if (bedCount == 1) "Single" else "$bedCount-Sharing"
        val subtitle = "${if (isAc) "AC" else "Non-AC"} • $sharingLabel"
        val cleanRoomNumber = roomNumber.trim()

        dao.upsertRooms(
            listOf(
                RoomEntity(
                    id = roomId,
                    propertyId = propertyId,
                    floorId = floorId,
                    roomNumber = cleanRoomNumber,
                    roomTypeName = subtitle,
                    baseRent = monthlyRent,
                    syncState = SyncState.PENDING.name,
                ),
            ),
        )
        val beds = (0 until bedCount).map { idx ->
            BedEntity(
                id = UUID.randomUUID().toString(),
                roomId = roomId,
                bedLabel = "Bed ${'A' + idx}",
                effectiveRent = monthlyRent,
                status = BedStatus.VACANT.name,
            )
        }
        dao.upsertBeds(beds)

        val bedsJson = beds.joinToString(",") { b ->
            """{"id":"${b.id}","bedLabel":"${escapeJson(b.bedLabel)}"}"""
        }
        val mutationId = UUID.randomUUID().toString()
        val payload = """{"id":"$roomId","floorId":"$floorId","roomNumber":"${escapeJson(cleanRoomNumber)}","bedCount":$bedCount,"beds":[$bedsJson],"customRentOverride":$monthlyRent,"hasSubMeter":true}"""
        database.syncOutboxDao().enqueue(
            SyncOutboxEntity(
                clientMutationId = mutationId,
                entityType = "ROOM",
                entityId = roomId,
                endpointPath = "/api/v1/properties/$propertyId/rooms",
                httpMethod = "POST",
                payloadJson = payload,
                createdAtEpochMs = nowMs + 1,
            ),
        )
        syncCoordinator.requestImmediateSync()
    }

    /**
     * Onboards a tenant into a vacant bed:
     * 1. Creates TenancyEntity + marks BedEntity OCCUPIED in Room.
     * 2. Automatically creates the tenant's first monthly InvoiceEntity + Base Rent line item in Room
     *    so the Rent Ledger immediately reflects real dues with zero fake data.
     * 3. Enqueues idempotent outbox mutation for Cloudflare D1.
     */
    suspend fun onboardTenant(
        propertyId: String,
        roomId: String,
        roomNumber: String,
        bedId: String,
        bedLabel: String,
        tenantName: String,
        tenantPhone: String,
        moveInDate: String,
        monthlyRent: Double,
        securityDeposit: Double,
        noticePeriodDays: Int,
        inviteCode: String = Random.nextInt(100000, 999999).toString(),
        kycPhotoUri: String? = null,
    ): String {
        val tenancyId = UUID.randomUUID().toString()
        val cleanName = tenantName.trim()
        val cleanPhone = tenantPhone.trim()
        val cleanKyc = kycPhotoUri?.takeIf { it.isNotBlank() }

        database.propertyDao().upsertTenancies(
            listOf(
                TenancyEntity(
                    id = tenancyId,
                    propertyId = propertyId,
                    bedId = bedId,
                    roomNumber = roomNumber,
                    bedLabel = bedLabel,
                    tenantName = cleanName,
                    tenantPhone = cleanPhone,
                    inviteCode = inviteCode,
                    moveInDate = moveInDate,
                    agreedRent = monthlyRent,
                    securityDeposit = securityDeposit,
                    noticePeriodDays = noticePeriodDays,
                    kycR2Key = cleanKyc,
                    status = TenancyStatus.ACTIVE.name,
                    syncState = SyncState.PENDING.name,
                ),
            ),
        )

        database.propertyDao().upsertBeds(
            listOf(
                BedEntity(
                    id = bedId,
                    roomId = roomId,
                    bedLabel = bedLabel,
                    effectiveRent = monthlyRent,
                    status = BedStatus.OCCUPIED.name,
                    activeTenancyId = tenancyId,
                    activeTenantName = cleanName,
                ),
            ),
        )

        // Generate current month's real rent invoice using property's billingDay (never a past date for new move-in, BUG-25)
        val monthKey = currentBillingMonthKey()
        val property = database.propertyDao().observeProperties().first().firstOrNull { it.id == propertyId }
        val billingDayStr = (property?.billingDay ?: 5).coerceIn(1, 28).toString().padStart(2, '0')
        val candidateDue = "$monthKey-$billingDayStr"
        val dueDate = if (moveInDate.length == 10 && moveInDate > candidateDue) moveInDate else candidateDue

        val invoiceId = UUID.randomUUID().toString()
        database.billingDao().upsertInvoices(
            listOf(
                InvoiceEntity(
                    id = invoiceId,
                    propertyId = propertyId,
                    tenancyId = tenancyId,
                    tenantName = cleanName,
                    roomNumber = roomNumber,
                    billingMonth = monthKey,
                    totalAmount = monthlyRent,
                    paidAmount = 0.0,
                    status = InvoiceStatus.DUE.name,
                    dueDate = dueDate,
                    syncState = SyncState.PENDING.name,
                ),
            ),
        )
        database.billingDao().upsertInvoiceItems(
            listOf(
                InvoiceItemEntity(
                    id = UUID.randomUUID().toString(),
                    invoiceId = invoiceId,
                    itemType = InvoiceItemType.RENT.name,
                    label = "Base Rent ($bedLabel)",
                    amount = monthlyRent,
                ),
            ),
        )

        val kycJsonPart = cleanKyc?.let { ""","kycR2Key":"${escapeJson(it)}"""" } ?: ""
        val mutationId = UUID.randomUUID().toString()
        val payload = """{"id":"$tenancyId","bedId":"$bedId","tenantName":"${escapeJson(cleanName)}","tenantPhone":"${escapeJson(cleanPhone)}","inviteCode":"$inviteCode","moveInDate":"${escapeJson(moveInDate)}","agreedRent":$monthlyRent,"securityDeposit":$securityDeposit,"noticePeriodDays":$noticePeriodDays$kycJsonPart,"initialInvoiceId":"$invoiceId","initialBillingMonth":"$monthKey","initialDueDate":"$dueDate"}"""
        database.syncOutboxDao().enqueue(
            SyncOutboxEntity(
                clientMutationId = mutationId,
                entityType = "TENANCY",
                entityId = tenancyId,
                endpointPath = "/api/v1/properties/$propertyId/tenancies",
                httpMethod = "POST",
                payloadJson = payload,
                createdAtEpochMs = System.currentTimeMillis(),
            ),
        )
        syncCoordinator.requestImmediateSync()

        return inviteCode
    }

    suspend fun recordOfflinePayment(
        propertyId: String,
        invoiceId: String,
        amount: Double,
        mode: PaymentMode,
        note: String,
        updatedInvoiceStatus: InvoiceStatus,
    ) {
        val paymentId = UUID.randomUUID().toString()
        val clientMutationId = UUID.randomUUID().toString()
        val nowMs = System.currentTimeMillis()
        val payloadJson = """{"clientMutationId":"$clientMutationId","amount":$amount,"mode":"${mode.name}","note":"${escapeJson(note)}"}"""

        database.billingDao().recordOfflinePaymentTransaction(
            payment = PaymentEntity(
                id = paymentId,
                propertyId = propertyId,
                invoiceId = invoiceId,
                clientMutationId = clientMutationId,
                amount = amount,
                mode = mode.name,
                note = note.ifBlank { null },
                paidAtEpochMs = nowMs,
                syncState = SyncState.PENDING.name,
            ),
            updatedInvoiceStatus = updatedInvoiceStatus.name,
            outboxEntry = SyncOutboxEntity(
                clientMutationId = clientMutationId,
                entityType = "PAYMENT",
                entityId = paymentId,
                endpointPath = "/api/v1/properties/$propertyId/invoices/$invoiceId/payments",
                httpMethod = "POST",
                payloadJson = payloadJson,
                createdAtEpochMs = nowMs,
            ),
        )
        syncCoordinator.requestImmediateSync()
    }

    suspend fun verifyTenantUpiPayment(
        propertyId: String,
        invoiceId: String,
        paymentId: String,
        approve: Boolean,
        newPaidAmount: Double,
        newInvoiceStatus: InvoiceStatus,
    ) {
        val verificationStatus = if (approve) {
            PaymentVerificationStatus.APPROVED.name
        } else {
            PaymentVerificationStatus.REJECTED.name
        }
        database.billingDao().updatePaymentVerificationStatus(paymentId, verificationStatus)
        database.billingDao().updateInvoiceStatusAndPaid(
            invoiceId = invoiceId,
            paidAmount = newPaidAmount,
            status = newInvoiceStatus.name,
            syncState = SyncState.PENDING.name,
        )
        val mutationId = UUID.randomUUID().toString()
        val action = if (approve) "APPROVE" else "REJECT"
        val payload = """{"action":"$action"}"""
        database.syncOutboxDao().enqueue(
            SyncOutboxEntity(
                clientMutationId = mutationId,
                entityType = "PAYMENT_VERIFY",
                entityId = paymentId,
                endpointPath = "/api/v1/properties/$propertyId/payments/$paymentId/verify",
                httpMethod = "POST",
                payloadJson = payload,
                createdAtEpochMs = System.currentTimeMillis(),
            ),
        )
        syncCoordinator.requestImmediateSync()
    }

    suspend fun updateComplaintStatus(
        propertyId: String,
        complaintId: String,
        newStatus: ComplaintStatus,
    ) {
        val nowMs = System.currentTimeMillis()
        database.billingDao().updateComplaintStatus(
            complaintId = complaintId,
            status = newStatus.name,
            updatedAt = nowMs,
            syncState = SyncState.PENDING.name,
        )
        val mutationId = UUID.randomUUID().toString()
        database.syncOutboxDao().enqueue(
            SyncOutboxEntity(
                clientMutationId = mutationId,
                entityType = "COMPLAINT",
                entityId = complaintId,
                endpointPath = "/api/v1/properties/$propertyId/complaints/$complaintId",
                httpMethod = "PATCH",
                payloadJson = """{"status":"${newStatus.name}"}""",
                createdAtEpochMs = nowMs,
            ),
        )
        syncCoordinator.requestImmediateSync()
    }

    suspend fun createNotice(
        propertyId: String,
        title: String,
        body: String,
    ) {
        val noticeId = UUID.randomUUID().toString()
        val nowMs = System.currentTimeMillis()
        val cleanTitle = title.trim()
        val cleanBody = body.trim()

        database.billingDao().upsertNotices(
            listOf(
                NoticeEntity(
                    id = noticeId,
                    propertyId = propertyId,
                    title = cleanTitle,
                    body = cleanBody,
                    createdAtEpochMs = nowMs,
                    syncState = SyncState.PENDING.name,
                ),
            ),
        )
        val mutationId = UUID.randomUUID().toString()
        database.syncOutboxDao().enqueue(
            SyncOutboxEntity(
                clientMutationId = mutationId,
                entityType = "NOTICE",
                entityId = noticeId,
                endpointPath = "/api/v1/properties/$propertyId/notices",
                httpMethod = "POST",
                payloadJson = """{"title":"${escapeJson(cleanTitle)}","body":"${escapeJson(cleanBody)}"}""",
                createdAtEpochMs = nowMs,
            ),
        )
        syncCoordinator.requestImmediateSync()
    }

    /**
     * BUG-11: Real Property Settings update (Room + PATCH /api/v1/properties/:propertyId).
     */
    suspend fun updatePropertySettings(
        property: PropertyEntity,
        newName: String = property.name,
        newUpiId: String? = property.upiId,
        newElectricityRate: Double = property.electricityRatePerUnit,
        newBillingDay: Int = property.billingDay,
    ) {
        val cleanName = newName.trim().ifBlank { property.name }
        val cleanUpi = newUpiId?.trim()?.ifBlank { null }
        val clampedDay = newBillingDay.coerceIn(1, 28)
        database.propertyDao().upsertProperty(
            property.copy(
                name = cleanName,
                upiId = cleanUpi,
                electricityRatePerUnit = newElectricityRate,
                billingDay = clampedDay,
                syncState = SyncState.PENDING.name,
            ),
        )
        val upiPart = cleanUpi?.let { ""","upiId":"${escapeJson(it)}"""" } ?: ""
        database.syncOutboxDao().enqueue(
            SyncOutboxEntity(
                clientMutationId = UUID.randomUUID().toString(),
                entityType = "PROPERTY_UPDATE",
                entityId = property.id,
                endpointPath = "/api/v1/properties/${property.id}",
                httpMethod = "PATCH",
                payloadJson = """{"name":"${escapeJson(cleanName)}","electricityRatePerUnit":$newElectricityRate,"billingDay":$clampedDay$upiPart}""",
                createdAtEpochMs = System.currentTimeMillis(),
            ),
        )
        syncCoordinator.requestImmediateSync()
    }

    /**
     * BUG-11: Real Caretaker / Warden RBAC invite (`POST /api/v1/properties/:propertyId/staff`).
     */
    suspend fun inviteWarden(propertyId: String, phoneDigits10: String) {
        val phoneE164 = "+91${phoneDigits10.filter(Char::isDigit).takeLast(10)}"
        database.syncOutboxDao().enqueue(
            SyncOutboxEntity(
                clientMutationId = UUID.randomUUID().toString(),
                entityType = "STAFF_INVITE",
                entityId = phoneE164,
                endpointPath = "/api/v1/properties/$propertyId/staff",
                httpMethod = "POST",
                payloadJson = """{"phone":"$phoneE164","role":"WARDEN"}""",
                createdAtEpochMs = System.currentTimeMillis(),
            ),
        )
        syncCoordinator.requestImmediateSync()
    }

    /**
     * BUG-07: Finalizes exit settlement in Room AND enqueues `POST .../settle-exit` to Cloudflare D1.
     */
    suspend fun settleExit(
        propertyId: String,
        tenancy: TenancyEntity,
        bed: BedEntity?,
        moveOutDateIso: String,
        daysStayedInFinalMonth: Int,
        totalDaysInMonth: Int,
        finalElectricityShare: Double,
        pendingPreviousDues: Double,
        damageDeductions: Double,
    ) {
        database.propertyDao().upsertTenancies(
            listOf(
                tenancy.copy(
                    moveOutDate = moveOutDateIso,
                    status = TenancyStatus.EXITED.name,
                    syncState = SyncState.PENDING.name,
                ),
            ),
        )
        if (bed != null) {
            database.propertyDao().upsertBeds(
                listOf(
                    bed.copy(
                        status = BedStatus.VACANT.name,
                        activeTenancyId = null,
                        activeTenantName = null,
                    ),
                ),
            )
        }
        database.syncOutboxDao().enqueue(
            SyncOutboxEntity(
                clientMutationId = UUID.randomUUID().toString(),
                entityType = "EXIT_SETTLEMENT",
                entityId = tenancy.id,
                endpointPath = "/api/v1/properties/$propertyId/tenancies/${tenancy.id}/settle-exit",
                httpMethod = "POST",
                payloadJson = """{"moveOutDate":"$moveOutDateIso","daysStayedInFinalMonth":$daysStayedInFinalMonth,"totalDaysInMonth":$totalDaysInMonth,"finalElectricityShare":$finalElectricityShare,"pendingPreviousDues":$pendingPreviousDues,"damageDeductions":$damageDeductions}""",
                createdAtEpochMs = System.currentTimeMillis(),
            ),
        )
        syncCoordinator.requestImmediateSync()
    }

    /**
     * BUG-16: Marks an active tenant & bed as ON_NOTICE locally in Room.
     */
    suspend fun markOnNotice(propertyId: String, bedId: String) {
        val todayIso = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val beds = database.propertyDao().observeBedsForProperty(propertyId).first()
        val bed = beds.firstOrNull { it.id == bedId } ?: return
        database.propertyDao().upsertBeds(listOf(bed.copy(status = BedStatus.ON_NOTICE.name)))
        val tenancies = database.propertyDao().observeTenancies(propertyId).first()
        val tenancy = tenancies.firstOrNull { it.bedId == bedId && it.status == TenancyStatus.ACTIVE.name }
        if (tenancy != null) {
            database.propertyDao().upsertTenancies(
                listOf(tenancy.copy(status = TenancyStatus.ON_NOTICE.name, noticeDate = todayIso)),
            )
        }
    }

    private fun escapeJson(value: String): String =
        value
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "")
}
