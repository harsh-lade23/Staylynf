package com.nuvi.staylynf.core.database.mapper

import com.nuvi.staylynf.core.database.entity.BedEntity
import com.nuvi.staylynf.core.database.entity.ComplaintEntity
import com.nuvi.staylynf.core.database.entity.FloorEntity
import com.nuvi.staylynf.core.database.entity.InvoiceEntity
import com.nuvi.staylynf.core.database.entity.InvoiceItemEntity
import com.nuvi.staylynf.core.database.entity.NoticeEntity
import com.nuvi.staylynf.core.database.entity.PaymentEntity
import com.nuvi.staylynf.core.database.entity.PropertyEntity
import com.nuvi.staylynf.core.database.entity.RoomEntity
import com.nuvi.staylynf.core.database.entity.TenancyEntity
import com.nuvi.staylynf.core.model.Bed
import com.nuvi.staylynf.core.model.BedStatus
import com.nuvi.staylynf.core.model.BillingCycleType
import com.nuvi.staylynf.core.model.Complaint
import com.nuvi.staylynf.core.model.ComplaintStatus
import com.nuvi.staylynf.core.model.ElectricityBillingMode
import com.nuvi.staylynf.core.model.Floor
import com.nuvi.staylynf.core.model.Invoice
import com.nuvi.staylynf.core.model.InvoiceItem
import com.nuvi.staylynf.core.model.InvoiceItemType
import com.nuvi.staylynf.core.model.InvoiceStatus
import com.nuvi.staylynf.core.model.Notice
import com.nuvi.staylynf.core.model.Payment
import com.nuvi.staylynf.core.model.PaymentMode
import com.nuvi.staylynf.core.model.PaymentVerificationStatus
import com.nuvi.staylynf.core.model.Property
import com.nuvi.staylynf.core.model.Room
import com.nuvi.staylynf.core.model.SyncState
import com.nuvi.staylynf.core.model.Tenancy
import com.nuvi.staylynf.core.model.TenancyStatus
import com.nuvi.staylynf.core.model.UserRole

fun PropertyEntity.toDomain(): Property = Property(
    id = id,
    ownerId = ownerId,
    name = name,
    address = address,
    city = city,
    upiId = upiId,
    electricityRatePerUnit = electricityRatePerUnit,
    billingDay = billingDay,
    billingCycleType = runCatching { BillingCycleType.valueOf(billingCycleType) }
        .getOrDefault(BillingCycleType.CALENDAR_MONTH),
    wifiName = wifiName,
    wifiPassword = wifiPassword,
    houseRules = houseRules,
    currentUserRole = runCatching { UserRole.valueOf(currentUserRole) }.getOrDefault(UserRole.OWNER),
    syncState = runCatching { SyncState.valueOf(syncState) }.getOrDefault(SyncState.SYNCED),
)

fun FloorEntity.toDomain(): Floor = Floor(
    id = id,
    propertyId = propertyId,
    name = name,
    wingLabel = wingLabel,
    sortOrder = sortOrder,
    isArchived = isArchived,
)

fun RoomEntity.toDomain(beds: List<Bed> = emptyList()): Room = Room(
    id = id,
    propertyId = propertyId,
    floorId = floorId,
    roomTypeId = roomTypeId,
    roomTypeName = roomTypeName,
    roomNumber = roomNumber,
    electricityMode = runCatching { ElectricityBillingMode.valueOf(electricityMode) }
        .getOrDefault(ElectricityBillingMode.SUB_METER),
    hasSubMeter = hasSubMeter,
    customRentOverride = customRentOverride,
    baseRent = baseRent,
    beds = beds,
    syncState = runCatching { SyncState.valueOf(syncState) }.getOrDefault(SyncState.SYNCED),
)

fun BedEntity.toDomain(): Bed = Bed(
    id = id,
    roomId = roomId,
    bedLabel = bedLabel,
    customRentOverride = customRentOverride,
    effectiveRent = effectiveRent,
    status = runCatching { BedStatus.valueOf(status) }.getOrDefault(BedStatus.VACANT),
    activeTenancyId = activeTenancyId,
    activeTenantName = activeTenantName,
)

fun TenancyEntity.toDomain(): Tenancy = Tenancy(
    id = id,
    propertyId = propertyId,
    bedId = bedId,
    roomNumber = roomNumber,
    bedLabel = bedLabel,
    tenantUserId = tenantUserId,
    tenantName = tenantName,
    tenantPhone = tenantPhone,
    inviteCode = inviteCode,
    moveInDate = moveInDate,
    noticeDate = noticeDate,
    moveOutDate = moveOutDate,
    agreedRent = agreedRent,
    securityDeposit = securityDeposit,
    noticePeriodDays = noticePeriodDays,
    kycR2Key = kycR2Key,
    status = runCatching { TenancyStatus.valueOf(status) }.getOrDefault(TenancyStatus.ACTIVE),
    syncState = runCatching { SyncState.valueOf(syncState) }.getOrDefault(SyncState.SYNCED),
)

fun InvoiceEntity.toDomain(
    items: List<InvoiceItem> = emptyList(),
    payments: List<Payment> = emptyList(),
): Invoice = Invoice(
    id = id,
    propertyId = propertyId,
    tenancyId = tenancyId,
    tenantName = tenantName,
    roomNumber = roomNumber,
    billingMonth = billingMonth,
    totalAmount = totalAmount,
    paidAmount = paidAmount,
    status = runCatching { InvoiceStatus.valueOf(status) }.getOrDefault(InvoiceStatus.DUE),
    dueDate = dueDate,
    items = items,
    payments = payments,
    syncState = runCatching { SyncState.valueOf(syncState) }.getOrDefault(SyncState.SYNCED),
)

fun InvoiceItemEntity.toDomain(): InvoiceItem = InvoiceItem(
    id = id,
    invoiceId = invoiceId,
    itemType = runCatching { InvoiceItemType.valueOf(itemType) }.getOrDefault(InvoiceItemType.CUSTOM),
    label = label,
    amount = amount,
    metadataJson = metadataJson,
)

fun PaymentEntity.toDomain(): Payment = Payment(
    id = id,
    propertyId = propertyId,
    invoiceId = invoiceId,
    clientMutationId = clientMutationId,
    amount = amount,
    mode = runCatching { PaymentMode.valueOf(mode) }.getOrDefault(PaymentMode.CASH),
    upiRef = upiRef,
    proofR2Key = proofR2Key,
    verificationStatus = runCatching { PaymentVerificationStatus.valueOf(verificationStatus) }
        .getOrDefault(PaymentVerificationStatus.APPROVED),
    note = note,
    paidAtEpochMs = paidAtEpochMs,
    syncState = runCatching { SyncState.valueOf(syncState) }.getOrDefault(SyncState.SYNCED),
)

fun ComplaintEntity.toDomain(): Complaint = Complaint(
    id = id,
    propertyId = propertyId,
    tenancyId = tenancyId,
    tenantName = tenantName,
    roomNumber = roomNumber,
    category = category,
    title = title,
    description = description,
    photoR2Key = photoR2Key,
    status = runCatching { ComplaintStatus.valueOf(status) }.getOrDefault(ComplaintStatus.OPEN),
    assignedToUserId = assignedToUserId,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs,
    syncState = runCatching { SyncState.valueOf(syncState) }.getOrDefault(SyncState.SYNCED),
)

fun NoticeEntity.toDomain(): Notice = Notice(
    id = id,
    propertyId = propertyId,
    floorId = floorId,
    title = title,
    body = body,
    createdAtEpochMs = createdAtEpochMs,
    syncState = runCatching { SyncState.valueOf(syncState) }.getOrDefault(SyncState.SYNCED),
)
