package com.nuvi.staylynf.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class BillingCalculatorTest {

    @Test
    fun `electricity split matches backend 1-to-1 and conserves exact rupee total`() {
        val result = BillingCalculator.calculateElectricitySplit(
            previousReading = 1420.0,
            currentReading = 1610.0,
            ratePerUnit = 9.5,
            occupants = listOf(
                BillingCalculator.OccupantStaySlice(tenancyId = "aarav", daysStayed = 31),
                BillingCalculator.OccupantStaySlice(tenancyId = "vikram", daysStayed = 15),
            ),
        )

        assertEquals(190.0, result.totalUnits, 0.001)
        assertEquals(1805, result.totalCost)
        assertEquals(1805, result.shares.sumOf { it.amount })
        assertEquals(1217, result.shares.first { it.tenancyId == "aarav" }.amount)
        assertEquals(588, result.shares.first { it.tenancyId == "vikram" }.amount)
    }

    @Test
    fun `exit settlement computes exact net refund matching backend`() {
        val result = BillingCalculator.calculateExitSettlement(
            agreedRent = 9500.0,
            daysStayedInFinalMonth = 20,
            totalDaysInMonth = 31,
            securityDeposit = 9500.0,
            finalElectricityShare = 874.0,
            pendingPreviousDues = 0.0,
            damageDeductions = 500.0,
        )

        assertEquals(6129, result.proratedRent)
        assertEquals(7503, result.totalDeductions)
        assertEquals(1997, result.netRefundToTenant)
    }

    @Test
    fun `effective rent follows tenancy to bed to room to roomType override priority`() {
        assertEquals(
            8500.0,
            resolveEffectiveRent(
                tenancyAgreedRent = 8500.0,
                bedRentOverride = 9000.0,
                roomRentOverride = 9200.0,
                roomTypeBaseRent = 9500.0,
            ),
            0.001,
        )
        assertEquals(
            9000.0,
            resolveEffectiveRent(
                bedRentOverride = 9000.0,
                roomRentOverride = 9200.0,
                roomTypeBaseRent = 9500.0,
            ),
            0.001,
        )
        assertEquals(
            9500.0,
            resolveEffectiveRent(roomTypeBaseRent = 9500.0),
            0.001,
        )
    }
}
