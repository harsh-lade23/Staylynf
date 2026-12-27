import { zValidator } from "@hono/zod-validator";
import { and, desc, eq, inArray } from "drizzle-orm";
import { Hono } from "hono";
import { z } from "zod";
import {
  beds,
  createDb,
  invoiceItems,
  invoices,
  meterReadings,
  payments,
  properties,
  rooms,
  tenancies,
} from "../db";
import {
  calculateElectricitySplit,
  calculateExitSettlement,
  computeInvoiceStatus,
} from "../domain/billing";
import { authMiddleware } from "../middleware/auth";
import { requirePropertyAccess } from "../middleware/rbac";
import type { AppBindings } from "../types";

export const billingRoutes = new Hono<AppBindings>();
billingRoutes.use("/properties/*", authMiddleware);
billingRoutes.use("/tenancies/*", authMiddleware);

const generateInvoicesSchema = z.object({
  billingMonth: z.string().regex(/^\d{4}-\d{2}$/, "Use YYYY-MM format"),
});

const recordPaymentSchema = z.object({
  clientMutationId: z.string().min(4).max(120).optional(),
  amount: z.number().positive(),
  mode: z.enum(["CASH", "UPI", "BANK_TRANSFER"]),
  upiRef: z.string().trim().max(100).optional(),
  proofR2Key: z.string().trim().max(250).optional(),
  note: z.string().trim().max(300).optional(),
});

const verifyPaymentSchema = z.object({
  action: z.enum(["APPROVE", "REJECT"]),
  note: z.string().trim().max(300).optional(),
});

const submitUpiProofSchema = z.object({
  clientMutationId: z.string().min(4).max(120).optional(),
  amount: z.number().positive(),
  upiRef: z.string().trim().max(100).optional(),
  proofR2Key: z.string().trim().min(1).max(250),
});

const meterReadingSchema = z.object({
  billingMonth: z.string().regex(/^\d{4}-\d{2}$/, "Use YYYY-MM format"),
  previousReading: z.number().min(0),
  currentReading: z.number().min(0),
  ratePerUnit: z.number().min(0).optional(),
  photoR2Key: z.string().optional(),
  occupantDays: z
    .array(
      z.object({
        tenancyId: z.string().min(1),
        daysStayed: z.number().int().min(1).max(31),
      }),
    )
    .min(1),
});

const settleExitSchema = z.object({
  moveOutDate: z.string().regex(/^\d{4}-\d{2}-\d{2}$/, "Use YYYY-MM-DD format"),
  daysStayedInFinalMonth: z.number().int().min(0).max(31),
  totalDaysInMonth: z.number().int().min(28).max(31).default(30),
  finalElectricityShare: z.number().min(0).default(0),
  pendingPreviousDues: z.number().min(0).default(0),
  damageDeductions: z.number().min(0).default(0),
});

async function recalculateInvoice(db: ReturnType<typeof createDb>, invoiceId: string) {
  const inv = await db.query.invoices.findFirst({ where: eq(invoices.id, invoiceId) });
  if (!inv) return null;

  const items = await db
    .select()
    .from(invoiceItems)
    .where(eq(invoiceItems.invoiceId, invoiceId));
  const totalAmount = items.reduce((sum, item) => sum + item.amount, 0);

  const txns = await db
    .select()
    .from(payments)
    .where(eq(payments.invoiceId, invoiceId));

  const approvedPaidAmount = txns
    .filter((p) => p.verificationStatus === "APPROVED")
    .reduce((sum, p) => sum + p.amount, 0);
  const hasPendingUpiProof = txns.some((p) => p.verificationStatus === "PENDING_APPROVAL");
  const todayIso = new Date().toISOString().slice(0, 10);

  const status = computeInvoiceStatus({
    totalAmount,
    approvedPaidAmount,
    hasPendingUpiProof,
    isPastDueDate: todayIso > inv.dueDate,
  });

  await db
    .update(invoices)
    .set({
      totalAmount,
      paidAmount: approvedPaidAmount,
      status,
      updatedAt: new Date(),
    })
    .where(eq(invoices.id, invoiceId));

  return { invoiceId, totalAmount, paidAmount: approvedPaidAmount, status };
}

/**
 * POST /api/v1/properties/:propertyId/invoices/generate (OWNER only)
 * Generates monthly base-rent invoices for all active/on-notice tenants.
 */
billingRoutes.post(
  "/properties/:propertyId/invoices/generate",
  requirePropertyAccess({ allowedRoles: ["OWNER"] }),
  zValidator("json", generateInvoicesSchema),
  async (c) => {
    const propertyId = c.req.param("propertyId");
    const { billingMonth } = c.req.valid("json");
    const db = createDb(c.env.DB);

    const prop = await db.query.properties.findFirst({ where: eq(properties.id, propertyId) });
    if (!prop) return c.json({ error: "NOT_FOUND", message: "Property not found" }, 404);

    const activeTenancies = await db
      .select()
      .from(tenancies)
      .where(
        and(
          eq(tenancies.propertyId, propertyId),
          inArray(tenancies.status, ["ACTIVE", "ON_NOTICE"]),
        ),
      );

    const dueDay = String(prop.billingDay).padStart(2, "0");
    const dueDate = `${billingMonth}-${dueDay}`;
    const now = new Date();
    let createdCount = 0;

    for (const t of activeTenancies) {
      const existing = await db.query.invoices.findFirst({
        where: and(eq(invoices.tenancyId, t.id), eq(invoices.billingMonth, billingMonth)),
      });
      if (existing) continue;

      const invoiceId = crypto.randomUUID();
      await db.insert(invoices).values({
        id: invoiceId,
        propertyId,
        tenancyId: t.id,
        billingMonth,
        totalAmount: t.agreedRent,
        paidAmount: 0,
        status: "DUE",
        dueDate,
        createdAt: now,
        updatedAt: now,
      });

      await db.insert(invoiceItems).values({
        id: crypto.randomUUID(),
        invoiceId,
        itemType: "RENT",
        label: `Monthly Rent (${billingMonth})`,
        amount: t.agreedRent,
        metadataJson: null,
      });

      createdCount += 1;
    }

    return c.json({ billingMonth, createdCount }, 201);
  },
);

/**
 * GET /api/v1/properties/:propertyId/invoices (OWNER or WARDEN)
 * Monthly Rent Ledger with itemized breakdown & payment history.
 */
billingRoutes.get(
  "/properties/:propertyId/invoices",
  requirePropertyAccess({ allowedRoles: ["OWNER", "WARDEN"] }),
  async (c) => {
    const propertyId = c.req.param("propertyId");
    const billingMonth = c.req.query("billingMonth");
    const db = createDb(c.env.DB);

    const invList = await db
      .select()
      .from(invoices)
      .where(
        billingMonth
          ? and(eq(invoices.propertyId, propertyId), eq(invoices.billingMonth, billingMonth))
          : eq(invoices.propertyId, propertyId),
      )
      .orderBy(desc(invoices.createdAt));

    if (invList.length === 0) return c.json({ invoices: [] });

    const invIds = invList.map((i) => i.id);
    const items = await db
      .select()
      .from(invoiceItems)
      .where(inArray(invoiceItems.invoiceId, invIds));
    const txns = await db
      .select()
      .from(payments)
      .where(inArray(payments.invoiceId, invIds))
      .orderBy(desc(payments.paidAt));

    return c.json({
      invoices: invList.map((inv) => ({
        ...inv,
        items: items.filter((it) => it.invoiceId === inv.id),
        payments: txns.filter((p) => p.invoiceId === inv.id),
      })),
    });
  },
);

/**
 * POST /api/v1/properties/:propertyId/invoices/:invoiceId/payments
 * Idempotent Cash/UPI/Bank Split-Payment logger (safe for offline Room WorkManager retries!).
 */
billingRoutes.post(
  "/properties/:propertyId/invoices/:invoiceId/payments",
  requirePropertyAccess({
    allowedRoles: ["OWNER", "WARDEN"],
    requiredWardenPermission: "canRecordCashPayment",
  }),
  zValidator("json", recordPaymentSchema),
  async (c) => {
    const propertyId = c.req.param("propertyId");
    const invoiceId = c.req.param("invoiceId");
    const userId = c.get("userId");
    const body = c.req.valid("json");
    const db = createDb(c.env.DB);

    const clientMutationId =
      c.req.header("X-Client-Mutation-Id") ?? body.clientMutationId ?? crypto.randomUUID();

    // Idempotency check: return existing payment safely on offline retry
    const duplicate = await db.query.payments.findFirst({
      where: eq(payments.clientMutationId, clientMutationId),
    });
    if (duplicate) {
      return c.json({ duplicate: true, payment: duplicate }, 200);
    }

    const inv = await db.query.invoices.findFirst({
      where: and(eq(invoices.id, invoiceId), eq(invoices.propertyId, propertyId)),
    });
    if (!inv) {
      return c.json({ error: "NOT_FOUND", message: "Invoice not found in this property" }, 404);
    }

    const paymentId = crypto.randomUUID();
    await db.insert(payments).values({
      id: paymentId,
      propertyId,
      invoiceId,
      clientMutationId,
      amount: body.amount,
      mode: body.mode,
      upiRef: body.upiRef ?? null,
      proofR2Key: body.proofR2Key ?? null,
      verificationStatus: "APPROVED",
      recordedByUserId: userId,
      note: body.note ?? null,
      paidAt: new Date(),
    });

    const summary = await recalculateInvoice(db, invoiceId);
    return c.json({ duplicate: false, paymentId, invoiceSummary: summary }, 201);
  },
);

/**
 * POST /api/v1/properties/:propertyId/payments/:paymentId/verify (OWNER only)
 * Approves or rejects a tenant-uploaded UPI payment screenshot.
 */
billingRoutes.post(
  "/properties/:propertyId/payments/:paymentId/verify",
  requirePropertyAccess({ allowedRoles: ["OWNER"] }),
  zValidator("json", verifyPaymentSchema),
  async (c) => {
    const propertyId = c.req.param("propertyId");
    const paymentId = c.req.param("paymentId");
    const { action, note } = c.req.valid("json");
    const db = createDb(c.env.DB);

    const payment = await db.query.payments.findFirst({
      where: and(eq(payments.id, paymentId), eq(payments.propertyId, propertyId)),
    });
    if (!payment) {
      return c.json({ error: "NOT_FOUND", message: "Payment not found" }, 404);
    }

    const newStatus = action === "APPROVE" ? "APPROVED" : "REJECTED";
    await db
      .update(payments)
      .set({ verificationStatus: newStatus, note: note ?? payment.note })
      .where(eq(payments.id, paymentId));

    const summary = await recalculateInvoice(db, payment.invoiceId);
    return c.json({ paymentId, verificationStatus: newStatus, invoiceSummary: summary });
  },
);

/**
 * POST /api/v1/properties/:propertyId/rooms/:roomId/meter-readings (OWNER or WARDEN)
 * Logs room sub-meter reading, splits electricity prorated by days stayed, and attaches to invoices.
 */
billingRoutes.post(
  "/properties/:propertyId/rooms/:roomId/meter-readings",
  requirePropertyAccess({
    allowedRoles: ["OWNER", "WARDEN"],
    requiredWardenPermission: "canLogMeters",
  }),
  zValidator("json", meterReadingSchema),
  async (c) => {
    const propertyId = c.req.param("propertyId");
    const roomId = c.req.param("roomId");
    const userId = c.get("userId");
    const body = c.req.valid("json");
    const db = createDb(c.env.DB);

    const prop = await db.query.properties.findFirst({ where: eq(properties.id, propertyId) });
    const room = await db.query.rooms.findFirst({
      where: and(eq(rooms.id, roomId), eq(rooms.propertyId, propertyId)),
    });
    if (!prop || !room) {
      return c.json({ error: "NOT_FOUND", message: "Property or room not found" }, 404);
    }

    const rate = body.ratePerUnit ?? prop.electricityRatePerUnit;
    let split;
    try {
      split = calculateElectricitySplit({
        previousReading: body.previousReading,
        currentReading: body.currentReading,
        ratePerUnit: rate,
        occupants: body.occupantDays,
      });
    } catch (e) {
      return c.json(
        { error: "VALIDATION_ERROR", message: e instanceof Error ? e.message : "Invalid reading" },
        400,
      );
    }

    const readingId = crypto.randomUUID();
    await db.insert(meterReadings).values({
      id: readingId,
      propertyId,
      roomId,
      billingMonth: body.billingMonth,
      previousReading: body.previousReading,
      currentReading: body.currentReading,
      ratePerUnit: rate,
      photoR2Key: body.photoR2Key ?? null,
      recordedByUserId: userId,
      recordedAt: new Date(),
    });

    // Attach transparent ELECTRICITY line item to each occupant's monthly invoice if present
    for (const share of split.shares) {
      const inv = await db.query.invoices.findFirst({
        where: and(
          eq(invoices.tenancyId, share.tenancyId),
          eq(invoices.billingMonth, body.billingMonth),
        ),
      });
      if (!inv) continue;

      await db.insert(invoiceItems).values({
        id: crypto.randomUUID(),
        invoiceId: inv.id,
        itemType: "ELECTRICITY",
        label: `Room ${room.roomNumber} Electricity (${split.totalUnits} units)`,
        amount: share.amount,
        metadataJson: JSON.stringify({
          readingId,
          previousReading: body.previousReading,
          currentReading: body.currentReading,
          totalUnits: split.totalUnits,
          ratePerUnit: rate,
          daysStayed: share.daysStayed,
          photoR2Key: body.photoR2Key ?? null,
        }),
      });
      await recalculateInvoice(db, inv.id);
    }

    return c.json({ readingId, ...split }, 201);
  },
);

/**
 * POST /api/v1/properties/:propertyId/tenancies/:tenancyId/settle-exit (OWNER only)
 * Computes final prorated exit & deposit settlement and marks bed VACANT.
 */
billingRoutes.post(
  "/properties/:propertyId/tenancies/:tenancyId/settle-exit",
  requirePropertyAccess({ allowedRoles: ["OWNER"] }),
  zValidator("json", settleExitSchema),
  async (c) => {
    const propertyId = c.req.param("propertyId");
    const tenancyId = c.req.param("tenancyId");
    const body = c.req.valid("json");
    const db = createDb(c.env.DB);

    const tenancy = await db.query.tenancies.findFirst({
      where: and(eq(tenancies.id, tenancyId), eq(tenancies.propertyId, propertyId)),
    });
    if (!tenancy) {
      return c.json({ error: "NOT_FOUND", message: "Tenancy not found" }, 404);
    }

    const settlement = calculateExitSettlement({
      agreedRent: tenancy.agreedRent,
      daysStayedInFinalMonth: body.daysStayedInFinalMonth,
      totalDaysInMonth: body.totalDaysInMonth,
      securityDeposit: tenancy.securityDeposit,
      finalElectricityShare: body.finalElectricityShare,
      pendingPreviousDues: body.pendingPreviousDues,
      damageDeductions: body.damageDeductions,
    });

    await db
      .update(tenancies)
      .set({
        moveOutDate: body.moveOutDate,
        status: "EXITED",
        updatedAt: new Date(),
      })
      .where(eq(tenancies.id, tenancyId));

    await db
      .update(beds)
      .set({ status: "VACANT" })
      .where(eq(beds.id, tenancy.bedId));

    return c.json({
      tenancyId,
      tenantName: tenancy.tenantName,
      securityDeposit: tenancy.securityDeposit,
      ...settlement,
    });
  },
);

/**
 * GET /api/v1/tenancies/my-invoices (Resident App — T2 & T3)
 */
billingRoutes.get("/tenancies/my-invoices", async (c) => {
  const userId = c.get("userId");
  const db = createDb(c.env.DB);

  const stay = await db.query.tenancies.findFirst({
    where: and(
      eq(tenancies.tenantUserId, userId),
      inArray(tenancies.status, ["ACTIVE", "ON_NOTICE"]),
    ),
  });
  if (!stay) return c.json({ invoices: [] });

  const invList = await db
    .select()
    .from(invoices)
    .where(eq(invoices.tenancyId, stay.id))
    .orderBy(desc(invoices.billingMonth));

  if (invList.length === 0) return c.json({ invoices: [] });

  const invIds = invList.map((i) => i.id);
  const items = await db
    .select()
    .from(invoiceItems)
    .where(inArray(invoiceItems.invoiceId, invIds));
  const txns = await db
    .select()
    .from(payments)
    .where(inArray(payments.invoiceId, invIds))
    .orderBy(desc(payments.paidAt));

  return c.json({
    invoices: invList.map((inv) => ({
      ...inv,
      items: items.filter((it) => it.invoiceId === inv.id),
      payments: txns.filter((p) => p.invoiceId === inv.id),
    })),
  });
});

/**
 * POST /api/v1/tenancies/my-invoices/:invoiceId/upi-proof (Resident App — T4)
 */
billingRoutes.post(
  "/tenancies/my-invoices/:invoiceId/upi-proof",
  zValidator("json", submitUpiProofSchema),
  async (c) => {
    const userId = c.get("userId");
    const invoiceId = c.req.param("invoiceId");
    const body = c.req.valid("json");
    const db = createDb(c.env.DB);

    const stay = await db.query.tenancies.findFirst({
      where: and(
        eq(tenancies.tenantUserId, userId),
        inArray(tenancies.status, ["ACTIVE", "ON_NOTICE"]),
      ),
    });
    if (!stay) {
      return c.json({ error: "FORBIDDEN", message: "No active PG stay linked to your account" }, 403);
    }

    const inv = await db.query.invoices.findFirst({
      where: and(eq(invoices.id, invoiceId), eq(invoices.tenancyId, stay.id)),
    });
    if (!inv) {
      return c.json({ error: "NOT_FOUND", message: "Invoice not found" }, 404);
    }

    const clientMutationId =
      c.req.header("X-Client-Mutation-Id") ?? body.clientMutationId ?? crypto.randomUUID();
    const duplicate = await db.query.payments.findFirst({
      where: eq(payments.clientMutationId, clientMutationId),
    });
    if (duplicate) return c.json({ duplicate: true, payment: duplicate }, 200);

    const paymentId = crypto.randomUUID();
    await db.insert(payments).values({
      id: paymentId,
      propertyId: stay.propertyId,
      invoiceId: inv.id,
      clientMutationId,
      amount: body.amount,
      mode: "UPI",
      upiRef: body.upiRef ?? null,
      proofR2Key: body.proofR2Key,
      verificationStatus: "PENDING_APPROVAL",
      recordedByUserId: userId,
      note: "Submitted by tenant via Resident app",
      paidAt: new Date(),
    });

    const summary = await recalculateInvoice(db, inv.id);
    return c.json({ paymentId, invoiceSummary: summary }, 201);
  },
);
