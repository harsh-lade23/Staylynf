import { describe, expect, it } from "vitest";
import {
  calculateElectricitySplit,
  calculateExitSettlement,
  computeInvoiceStatus,
} from "./billing";

describe("Billing Math Engine — Electricity Sub-Meter Proration", () => {
  it("splits electricity proportionally when one tenant joined mid-month and conserves exact total", () => {
    const result = calculateElectricitySplit({
      previousReading: 1420,
      currentReading: 1610, // 190 units
      ratePerUnit: 9.5, // ₹1,805 total
      occupants: [
        { tenancyId: "aarav", daysStayed: 31 },
        { tenancyId: "vikram", daysStayed: 15 },
      ],
    });

    expect(result.totalUnits).toBe(190);
    expect(result.totalCost).toBe(1805);
    expect(result.shares.reduce((s, x) => s + x.amount, 0)).toBe(1805);
    expect(result.shares.find((x) => x.tenancyId === "aarav")?.amount).toBe(1217);
    expect(result.shares.find((x) => x.tenancyId === "vikram")?.amount).toBe(588);
  });

  it("rejects current reading lower than previous reading", () => {
    expect(() =>
      calculateElectricitySplit({
        previousReading: 1500,
        currentReading: 1400,
        ratePerUnit: 9.5,
        occupants: [{ tenancyId: "t1", daysStayed: 30 }],
      }),
    ).toThrow("Current meter reading cannot be less than previous reading");
  });
});

describe("Billing Math Engine — Exit & Deposit Settlement", () => {
  it("computes accurate net refund to tenant", () => {
    const res = calculateExitSettlement({
      agreedRent: 9500,
      daysStayedInFinalMonth: 20,
      totalDaysInMonth: 31,
      securityDeposit: 9500,
      finalElectricityShare: 874,
      pendingPreviousDues: 0,
      damageDeductions: 500,
    });

    expect(res.proratedRent).toBe(6129);
    expect(res.totalDeductions).toBe(7503);
    expect(res.netRefundToTenant).toBe(1997);
  });

  it("returns negative netRefundToTenant when dues exceed security deposit", () => {
    const res = calculateExitSettlement({
      agreedRent: 10000,
      daysStayedInFinalMonth: 30,
      totalDaysInMonth: 30,
      securityDeposit: 8000,
      finalElectricityShare: 1200,
      pendingPreviousDues: 2000,
      damageDeductions: 0,
    });

    expect(res.netRefundToTenant).toBe(-5200);
  });
});

describe("Billing Math Engine — Invoice Status Transitions", () => {
  it("handles Paid, Pending Verification, Partial, Overdue, and Due cleanly", () => {
    expect(
      computeInvoiceStatus({
        totalAmount: 9500,
        approvedPaidAmount: 9500,
        hasPendingUpiProof: false,
        isPastDueDate: true,
      }),
    ).toBe("PAID");

    expect(
      computeInvoiceStatus({
        totalAmount: 9500,
        approvedPaidAmount: 5000,
        hasPendingUpiProof: true,
        isPastDueDate: false,
      }),
    ).toBe("PENDING_VERIFICATION");

    expect(
      computeInvoiceStatus({
        totalAmount: 9500,
        approvedPaidAmount: 5000,
        hasPendingUpiProof: false,
        isPastDueDate: true,
      }),
    ).toBe("PARTIAL");

    expect(
      computeInvoiceStatus({
        totalAmount: 9500,
        approvedPaidAmount: 0,
        hasPendingUpiProof: false,
        isPastDueDate: true,
      }),
    ).toBe("OVERDUE");
  });
});
