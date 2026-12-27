/**
 * Pure financial & billing domain engine for StayLynf.
 * Zero DB/HTTP coupling — deterministic, rupee-accurate, and 100% unit-tested.
 */

export interface OccupantStaySlice {
  tenancyId: string;
  daysStayed: number;
}

export interface ElectricitySplitInput {
  previousReading: number;
  currentReading: number;
  ratePerUnit: number;
  occupants: OccupantStaySlice[];
}

export interface ElectricityShare {
  tenancyId: string;
  daysStayed: number;
  amount: number;
}

export interface ElectricitySplitResult {
  totalUnits: number;
  totalCost: number;
  shares: ElectricityShare[];
}

/**
 * Splits a room's sub-meter electricity bill across active occupants prorated by days stayed.
 * Conserves exact rupee total by assigning any rounding remainder (₹1–2) to the longest-staying occupant.
 */
export function calculateElectricitySplit(
  input: ElectricitySplitInput,
): ElectricitySplitResult {
  if (input.currentReading < input.previousReading) {
    throw new Error("Current meter reading cannot be less than previous reading");
  }
  if (input.ratePerUnit < 0) {
    throw new Error("Electricity rate per unit cannot be negative");
  }

  const totalUnits = Number((input.currentReading - input.previousReading).toFixed(2));
  const totalCost = Math.round(totalUnits * input.ratePerUnit);

  const validOccupants = input.occupants.filter((o) => o.daysStayed > 0);
  if (validOccupants.length === 0 || totalCost === 0) {
    return {
      totalUnits,
      totalCost,
      shares: input.occupants.map((o) => ({
        tenancyId: o.tenancyId,
        daysStayed: o.daysStayed,
        amount: 0,
      })),
    };
  }

  const totalDays = validOccupants.reduce((sum, o) => sum + o.daysStayed, 0);
  const shares: ElectricityShare[] = validOccupants.map((o) => ({
    tenancyId: o.tenancyId,
    daysStayed: o.daysStayed,
    amount: Math.floor((totalCost * o.daysStayed) / totalDays),
  }));

  // Distribute integer rounding remainder so sum(shares) === totalCost exactly
  let remainder = totalCost - shares.reduce((sum, s) => sum + s.amount, 0);
  const sortedByDaysDesc = [...shares].sort((a, b) => b.daysStayed - a.daysStayed);
  let idx = 0;
  while (remainder > 0 && sortedByDaysDesc.length > 0) {
    sortedByDaysDesc[idx % sortedByDaysDesc.length].amount += 1;
    remainder -= 1;
    idx += 1;
  }

  return { totalUnits, totalCost, shares };
}

export interface ExitSettlementInput {
  agreedRent: number;
  daysStayedInFinalMonth: number;
  totalDaysInMonth: number;
  securityDeposit: number;
  finalElectricityShare: number;
  pendingPreviousDues: number;
  damageDeductions: number;
}

export interface ExitSettlementResult {
  proratedRent: number;
  totalDeductions: number;
  /** Positive => PG owner refunds tenant. Negative => Tenant still owes owner. */
  netRefundToTenant: number;
}

export function calculateExitSettlement(
  input: ExitSettlementInput,
): ExitSettlementResult {
  if (input.totalDaysInMonth <= 0) {
    throw new Error("totalDaysInMonth must be positive");
  }
  const clampedDays = Math.max(0, Math.min(input.daysStayedInFinalMonth, input.totalDaysInMonth));
  const proratedRent = Math.round((input.agreedRent * clampedDays) / input.totalDaysInMonth);
  const totalDeductions =
    proratedRent +
    Math.max(0, Math.round(input.finalElectricityShare)) +
    Math.max(0, Math.round(input.pendingPreviousDues)) +
    Math.max(0, Math.round(input.damageDeductions));

  const netRefundToTenant = Math.round(input.securityDeposit) - totalDeductions;

  return {
    proratedRent,
    totalDeductions,
    netRefundToTenant,
  };
}

export type ComputedInvoiceStatus =
  | "PAID"
  | "PENDING_VERIFICATION"
  | "PARTIAL"
  | "OVERDUE"
  | "DUE";

export function computeInvoiceStatus(params: {
  totalAmount: number;
  approvedPaidAmount: number;
  hasPendingUpiProof: boolean;
  isPastDueDate: boolean;
}): ComputedInvoiceStatus {
  if (params.approvedPaidAmount >= params.totalAmount && params.totalAmount > 0) {
    return "PAID";
  }
  if (params.hasPendingUpiProof) {
    return "PENDING_VERIFICATION";
  }
  if (params.approvedPaidAmount > 0) {
    return "PARTIAL";
  }
  return params.isPastDueDate ? "OVERDUE" : "DUE";
}
