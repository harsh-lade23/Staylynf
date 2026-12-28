package com.nuvi.staylynf.core.network.dto

import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * Accepts both numeric epoch milliseconds (e.g., `1766945820000`) and ISO-8601 UTC strings
 * serialized by Drizzle ORM `Date` columns (e.g., `"2026-12-28T18:17:00.000Z"`).
 */
object EpochMillisSerializer : KSerializer<Long> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("EpochMillis", PrimitiveKind.LONG)

    override fun serialize(encoder: Encoder, value: Long) {
        encoder.encodeLong(value)
    }

    override fun deserialize(decoder: Decoder): Long {
        val jsonDecoder = decoder as? JsonDecoder
        if (jsonDecoder != null) {
            val prim = jsonDecoder.decodeJsonElement() as? JsonPrimitive
            prim?.longOrNull?.let { return it }
            val text = prim?.content?.trim().orEmpty()
            return parseIsoOrEpoch(text)
        }
        return decoder.decodeLong()
    }

    private fun parseIsoOrEpoch(raw: String): Long {
        if (raw.isEmpty()) return 0L
        raw.toLongOrNull()?.let { return it }
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd HH:mm:ss",
        )
        for (pattern in patterns) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }.parse(raw)?.time
            }.getOrNull()
            if (parsed != null) return parsed
        }
        return 0L
    }
}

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
    @Serializable(with = EpochMillisSerializer::class)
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
    @Serializable(with = EpochMillisSerializer::class)
    val createdAt: Long = 0L,
    @Serializable(with = EpochMillisSerializer::class)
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
    @Serializable(with = EpochMillisSerializer::class)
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
