package com.nuvi.staylynf.core.model

/**
 * Role-based access control (RBAC) roles enforced on both UI and Cloudflare Worker API.
 */
enum class UserRole {
    OWNER,
    WARDEN,
    TENANT,
}

enum class BedStatus {
    VACANT,
    OCCUPIED,
    ON_NOTICE,
}

enum class TenancyStatus {
    ACTIVE,
    ON_NOTICE,
    EXITED,
}

enum class InvoiceStatus {
    DUE,
    PARTIAL,
    PENDING_VERIFICATION,
    OVERDUE,
    PAID,
}

enum class InvoiceItemType {
    RENT,
    ELECTRICITY,
    FOOD,
    LAUNDRY,
    PARKING,
    DAMAGE,
    DEPOSIT_OFFSET,
    CUSTOM,
}

enum class PaymentMode {
    CASH,
    UPI,
    BANK_TRANSFER,
}

enum class PaymentVerificationStatus {
    APPROVED,
    PENDING_APPROVAL,
    REJECTED,
}

enum class SyncState {
    SYNCED,
    PENDING,
    FAILED,
}

/**
 * Decoupled extensibility enums (see docs/ARCHITECTURE.md Section 2).
 * Allows mixed room electricity rules & billing cycles without schema rewrites.
 */
enum class ElectricityBillingMode {
    SUB_METER,
    FIXED_MONTHLY,
    INCLUDED_IN_RENT,
}

enum class BillingCycleType {
    CALENDAR_MONTH,
    JOIN_DATE_ANNIVERSARY,
}

enum class ComplaintStatus {
    OPEN,
    ASSIGNED,
    IN_PROGRESS,
    RESOLVED,
}
