package com.nuvi.staylynf.core.model

import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Pure Kotlin offline financial calculator matching `backend/src/domain/billing.ts` 1:1.
 * Enables instant 0ms rupee previews on M9 (Electricity Split) & M10 (Exit Settlement) even offline.
 */
object BillingCalculator {

    data class OccupantStaySlice(
        val tenancyId: String,
        val daysStayed: Int,
    )

    data class ElectricityShare(
        val tenancyId: String,
        val daysStayed: Int,
        val amount: Int,
    )

    data class ElectricitySplitResult(
        val totalUnits: Double,
        val totalCost: Int,
        val shares: List<ElectricityShare>,
    )

    data class ExitSettlementResult(
        val proratedRent: Int,
        val totalDeductions: Int,
        /** Positive => Owner refunds tenant. Negative => Tenant owes owner. */
        val netRefundToTenant: Int,
    )

    fun calculateElectricitySplit(
        previousReading: Double,
        currentReading: Double,
        ratePerUnit: Double,
        occupants: List<OccupantStaySlice>,
    ): ElectricitySplitResult {
        require(currentReading >= previousReading) {
            "Current meter reading cannot be less than previous reading"
        }
        require(ratePerUnit >= 0.0) {
            "Electricity rate per unit cannot be negative"
        }

        val totalUnits = ((currentReading - previousReading) * 100.0).roundToInt() / 100.0
        val totalCost = (totalUnits * ratePerUnit).roundToInt()

        val validOccupants = occupants.filter { it.daysStayed > 0 }
        if (validOccupants.isEmpty() || totalCost == 0) {
            return ElectricitySplitResult(
                totalUnits = totalUnits,
                totalCost = totalCost,
                shares = occupants.map { ElectricityShare(it.tenancyId, it.daysStayed, 0) },
            )
        }

        val totalDays = validOccupants.sumOf { it.daysStayed }
        val mutableAmounts = validOccupants.map { occ ->
            floor((totalCost.toDouble() * occ.daysStayed) / totalDays).toInt()
        }.toMutableList()

        // Conserve exact rupee total by assigning rounding remainder to longest-staying occupants
        var remainder = totalCost - mutableAmounts.sum()
        val sortedIndices = validOccupants.indices.sortedByDescending { validOccupants[it].daysStayed }
        var pointer = 0
        while (remainder > 0 && sortedIndices.isNotEmpty()) {
            val targetIdx = sortedIndices[pointer % sortedIndices.size]
            mutableAmounts[targetIdx] += 1
            remainder -= 1
            pointer += 1
        }

        val shares = validOccupants.mapIndexed { idx, occ ->
            ElectricityShare(
                tenancyId = occ.tenancyId,
                daysStayed = occ.daysStayed,
                amount = mutableAmounts[idx],
            )
        }

        return ElectricitySplitResult(
            totalUnits = totalUnits,
            totalCost = totalCost,
            shares = shares,
        )
    }

    fun calculateExitSettlement(
        agreedRent: Double,
        daysStayedInFinalMonth: Int,
        totalDaysInMonth: Int,
        securityDeposit: Double,
        finalElectricityShare: Double = 0.0,
        pendingPreviousDues: Double = 0.0,
        damageDeductions: Double = 0.0,
    ): ExitSettlementResult {
        require(totalDaysInMonth > 0) { "totalDaysInMonth must be positive" }

        val clampedDays = daysStayedInFinalMonth.coerceIn(0, totalDaysInMonth)
        val proratedRent = ((agreedRent * clampedDays) / totalDaysInMonth).roundToInt()
        val totalDeductions = proratedRent +
            finalElectricityShare.coerceAtLeast(0.0).roundToInt() +
            pendingPreviousDues.coerceAtLeast(0.0).roundToInt() +
            damageDeductions.coerceAtLeast(0.0).roundToInt()

        val netRefundToTenant = securityDeposit.roundToInt() - totalDeductions

        return ExitSettlementResult(
            proratedRent = proratedRent,
            totalDeductions = totalDeductions,
            netRefundToTenant = netRefundToTenant,
        )
    }

    fun computeInvoiceStatus(
        totalAmount: Double,
        approvedPaidAmount: Double,
        hasPendingUpiProof: Boolean,
        isPastDueDate: Boolean,
    ): InvoiceStatus = when {
        approvedPaidAmount >= totalAmount && totalAmount > 0.0 -> InvoiceStatus.PAID
        hasPendingUpiProof -> InvoiceStatus.PENDING_VERIFICATION
        approvedPaidAmount > 0.0 -> InvoiceStatus.PARTIAL
        isPastDueDate -> InvoiceStatus.OVERDUE
        else -> InvoiceStatus.DUE
    }
}
