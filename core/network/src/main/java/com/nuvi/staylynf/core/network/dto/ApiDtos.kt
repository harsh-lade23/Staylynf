package com.nuvi.staylynf.core.network.dto

import kotlinx.serialization.Serializable

@Serializable
data class HealthResponseDto(
    val status: String,
    val service: String,
    val environment: String = "development",
    val timestamp: String,
)

@Serializable
data class AuthMeResponseDto(
    val userId: String,
    val firebaseUid: String,
    val role: String,
)

@Serializable
data class RegisterFcmTokenRequestDto(
    val fcmToken: String,
)

@Serializable
data class PropertiesResponseDto(
    val properties: List<PropertyDto> = emptyList(),
)

@Serializable
data class PropertyDto(
    val id: String,
    val ownerId: String = "",
    val name: String,
    val address: String,
    val city: String,
    val upiId: String? = null,
    val electricityRatePerUnit: Double = 9.5,
    val billingDay: Int = 5,
    val billingCycleType: String = "CALENDAR_MONTH",
    val wifiName: String? = null,
    val wifiPassword: String? = null,
    val houseRules: String? = null,
    val role: String = "OWNER",
)

@Serializable
data class CreatePropertyRequestDto(
    val name: String,
    val address: String,
    val city: String,
    val upiId: String? = null,
    val electricityRatePerUnit: Double = 9.5,
    val billingDay: Int = 5,
)

@Serializable
data class FloorsResponseDto(
    val floors: List<FloorDto> = emptyList(),
)

@Serializable
data class FloorDto(
    val id: String,
    val propertyId: String,
    val name: String,
    val wingLabel: String? = null,
    val sortOrder: Int = 0,
    val isArchived: Boolean = false,
)

@Serializable
data class RoomsResponseDto(
    val rooms: List<RoomDto> = emptyList(),
)

@Serializable
data class RoomDto(
    val id: String,
    val propertyId: String,
    val floorId: String,
    val roomTypeId: String? = null,
    val roomTypeName: String? = null,
    val roomNumber: String,
    val electricityMode: String = "SUB_METER",
    val hasSubMeter: Boolean = true,
    val customRentOverride: Double? = null,
    val baseRent: Double = 0.0,
    val beds: List<BedDto> = emptyList(),
)

@Serializable
data class BedDto(
    val id: String,
    val roomId: String,
    val bedLabel: String,
    val customRentOverride: Double? = null,
    val effectiveRent: Double = 0.0,
    val status: String = "VACANT",
)

@Serializable
data class JoinByInviteRequestDto(
    val inviteCode: String,
)

@Serializable
data class JoinByInviteResponseDto(
    val tenancyId: String,
    val propertyName: String,
    val city: String,
    val roomNumber: String,
    val bedLabel: String,
    val agreedRent: Double,
    val securityDeposit: Double,
)

@Serializable
data class InvoicesResponseDto(
    val invoices: List<InvoiceDto> = emptyList(),
)

@Serializable
data class InvoiceDto(
    val id: String,
    val propertyId: String,
    val tenancyId: String,
    val billingMonth: String,
    val totalAmount: Double,
    val paidAmount: Double = 0.0,
    val status: String = "DUE",
    val dueDate: String,
    val items: List<InvoiceItemDto> = emptyList(),
    val payments: List<PaymentDto> = emptyList(),
)

@Serializable
data class InvoiceItemDto(
    val id: String,
    val invoiceId: String,
    val itemType: String,
    val label: String,
    val amount: Double,
    val metadataJson: String? = null,
)

@Serializable
data class PaymentDto(
    val id: String,
    val propertyId: String,
    val invoiceId: String,
    val clientMutationId: String,
    val amount: Double,
    val mode: String,
    val upiRef: String? = null,
    val proofR2Key: String? = null,
    val verificationStatus: String = "APPROVED",
    val note: String? = null,
    val paidAt: Long = 0L,
)

@Serializable
data class RecordPaymentRequestDto(
    val clientMutationId: String,
    val amount: Double,
    val mode: String,
    val upiRef: String? = null,
    val proofR2Key: String? = null,
    val note: String? = null,
)

@Serializable
data class MediaUploadResponseDto(
    val r2Key: String,
    val contentType: String,
    val sizeBytes: Long,
)

@Serializable
data class TenanciesResponseDto(
    val tenancies: List<TenancyDto> = emptyList(),
)

@Serializable
data class TenancyDto(
    val id: String,
    val propertyId: String,
    val bedId: String,
    val tenantUserId: String? = null,
    val tenantName: String,
    val tenantPhone: String,
    val inviteCode: String = "",
    val moveInDate: String,
    val noticeDate: String? = null,
    val moveOutDate: String? = null,
    val agreedRent: Double,
    val securityDeposit: Double = 0.0,
    val noticePeriodDays: Int = 30,
    val kycR2Key: String? = null,
    val status: String = "ACTIVE",
)

@Serializable
data class ComplaintsResponseDto(
    val complaints: List<ComplaintDto> = emptyList(),
)

@Serializable
data class ComplaintDto(
    val id: String,
    val propertyId: String,
    val tenancyId: String,
    val category: String,
    val title: String,
    val description: String = "",
    val photoR2Key: String? = null,
    val status: String = "OPEN",
    val assignedToUserId: String? = null,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
)

@Serializable
data class NoticesResponseDto(
    val notices: List<NoticeDto> = emptyList(),
)

@Serializable
data class NoticeDto(
    val id: String,
    val propertyId: String,
    val floorId: String? = null,
    val title: String,
    val body: String,
    val createdAt: Long = 0L,
)

@Serializable
data class MyStayResponseDto(
    val stay: MyStayDto? = null,
)

@Serializable
data class MyStayDto(
    val tenancyId: String,
    val status: String = "ACTIVE",
    val moveInDate: String = "",
    val noticeDate: String? = null,
    val agreedRent: Double = 0.0,
    val securityDeposit: Double = 0.0,
    val noticePeriodDays: Int = 30,
    val roomNumber: String = "",
    val bedLabel: String = "",
    val property: PropertyDto? = null,
)
