import { zValidator } from "@hono/zod-validator";
import { and, desc, eq, inArray } from "drizzle-orm";
import { Hono } from "hono";
import { z } from "zod";
import { beds, createDb, invoiceItems, invoices, properties, rooms, tenancies } from "../db";
import { authMiddleware } from "../middleware/auth";
import { requirePropertyAccess } from "../middleware/rbac";
import type { AppBindings } from "../types";

export const tenancyRoutes = new Hono<AppBindings>();
tenancyRoutes.use("/properties/*", authMiddleware);
tenancyRoutes.use("/tenancies/*", authMiddleware);

const onboardTenantSchema = z.object({
  id: z.string().min(4).max(120).optional(),
  bedId: z.string().min(1),
  tenantName: z.string().trim().min(2).max(100),
  tenantPhone: z.string().trim().min(10).max(15),
  inviteCode: z.string().trim().regex(/^\d{6}$/).optional(),
  moveInDate: z.string().regex(/^\d{4}-\d{2}-\d{2}$/, "Use YYYY-MM-DD format"),
  agreedRent: z.number().positive(),
  securityDeposit: z.number().min(0).default(0),
  noticePeriodDays: z.number().int().min(0).max(180).default(30),
  kycR2Key: z.string().optional(),
  initialInvoiceId: z.string().min(4).max(120).optional(),
  initialBillingMonth: z.string().regex(/^\d{4}-\d{2}$/).optional(),
  initialDueDate: z.string().regex(/^\d{4}-\d{2}-\d{2}$/).optional(),
});

const joinByInviteSchema = z.object({
  inviteCode: z.string().trim().regex(/^\d{6}$/, "Invite code must be 6 digits"),
});

function generateSixDigitInviteCode(): string {
  const array = new Uint32Array(1);
  crypto.getRandomValues(array);
  return String(100000 + (array[0] % 900000));
}

/**
 * POST /api/v1/properties/:propertyId/tenancies (OWNER or WARDEN)
 * Assigns a new tenant to a VACANT bed, marks bed OCCUPIED, and returns a 6-digit invite code.
 */
tenancyRoutes.post(
  "/properties/:propertyId/tenancies",
  requirePropertyAccess({ allowedRoles: ["OWNER", "WARDEN"] }),
  zValidator("json", onboardTenantSchema),
  async (c) => {
    const propertyId = c.req.param("propertyId");
    const body = c.req.valid("json");
    const db = createDb(c.env.DB);

    // Ensure bed belongs to this property and is VACANT
    const bedRows = await db
      .select({ bed: beds, room: rooms })
      .from(beds)
      .innerJoin(rooms, eq(beds.roomId, rooms.id))
      .where(and(eq(beds.id, body.bedId), eq(rooms.propertyId, propertyId)));

    const match = bedRows[0];
    if (!match) {
      return c.json({ error: "NOT_FOUND", message: "Bed not found in this property" }, 404);
    }
    if (match.bed.status !== "VACANT") {
      return c.json({ error: "CONFLICT", message: "Selected bed is already occupied" }, 409);
    }

    const now = new Date();
    const tenancyId = body.id ?? crypto.randomUUID();

    // Idempotent check for offline-first retries
    const existingTenancy = await db.query.tenancies.findFirst({ where: eq(tenancies.id, tenancyId) });
    if (existingTenancy) {
      return c.json(
        {
          id: existingTenancy.id,
          inviteCode: existingTenancy.inviteCode,
          roomNumber: match.room.roomNumber,
          bedLabel: match.bed.bedLabel,
          tenantName: existingTenancy.tenantName,
          agreedRent: existingTenancy.agreedRent,
        },
        200,
      );
    }

    const inviteCode = body.inviteCode ?? generateSixDigitInviteCode();

    await db.insert(tenancies).values({
      id: tenancyId,
      propertyId,
      bedId: body.bedId,
      tenantUserId: null,
      tenantName: body.tenantName,
      tenantPhone: body.tenantPhone,
      inviteCode,
      moveInDate: body.moveInDate,
      noticeDate: null,
      moveOutDate: null,
      agreedRent: body.agreedRent,
      securityDeposit: body.securityDeposit,
      noticePeriodDays: body.noticePeriodDays,
      kycR2Key: body.kycR2Key ?? null,
      status: "ACTIVE",
      createdAt: now,
      updatedAt: now,
    });

    await db
      .update(beds)
      .set({ status: "OCCUPIED" })
      .where(eq(beds.id, body.bedId));

    // Optionally seed the tenant's first monthly rent invoice with client UUID so offline payments sync cleanly
    if (body.initialInvoiceId && body.initialBillingMonth && body.initialDueDate) {
      const existingInv = await db.query.invoices.findFirst({
        where: eq(invoices.id, body.initialInvoiceId),
      });
      if (!existingInv) {
        await db.insert(invoices).values({
          id: body.initialInvoiceId,
          propertyId,
          tenancyId,
          billingMonth: body.initialBillingMonth,
          totalAmount: body.agreedRent,
          paidAmount: 0,
          status: "DUE",
          dueDate: body.initialDueDate,
          createdAt: now,
          updatedAt: now,
        });
        await db.insert(invoiceItems).values({
          id: crypto.randomUUID(),
          invoiceId: body.initialInvoiceId,
          itemType: "RENT",
          label: `Base Rent (${match.bed.bedLabel})`,
          amount: body.agreedRent,
          metadataJson: null,
        });
      }
    }

    return c.json(
      {
        id: tenancyId,
        inviteCode,
        roomNumber: match.room.roomNumber,
        bedLabel: match.bed.bedLabel,
        tenantName: body.tenantName,
        agreedRent: body.agreedRent,
      },
      201,
    );
  },
);

/**
 * GET /api/v1/properties/:propertyId/tenancies
 * Lists tenancies for a property. Hides `kycR2Key` from WARDEN role for tenant privacy.
 */
tenancyRoutes.get(
  "/properties/:propertyId/tenancies",
  requirePropertyAccess({ allowedRoles: ["OWNER", "WARDEN"] }),
  async (c) => {
    const propertyId = c.req.param("propertyId");
    const propertyRole = c.get("propertyRole");
    const db = createDb(c.env.DB);

    const list = await db
      .select()
      .from(tenancies)
      .where(eq(tenancies.propertyId, propertyId))
      .orderBy(desc(tenancies.createdAt));

    return c.json({
      tenancies: list.map((t) => ({
        ...t,
        // Privacy guard: only OWNER can view tenant KYC document keys
        kycR2Key: propertyRole === "OWNER" ? t.kycR2Key : null,
      })),
    });
  },
);

/**
 * POST /api/v1/tenancies/join (Resident App — T1 Join PG)
 * Links the authenticated resident user to their tenancy using the 6-digit invite code.
 */
tenancyRoutes.post("/tenancies/join", zValidator("json", joinByInviteSchema), async (c) => {
  const userId = c.get("userId");
  const { inviteCode } = c.req.valid("json");
  const db = createDb(c.env.DB);

  const tenancy = await db.query.tenancies.findFirst({
    where: eq(tenancies.inviteCode, inviteCode),
  });

  if (!tenancy || tenancy.status === "EXITED") {
    return c.json({ error: "NOT_FOUND", message: "Invalid or expired invite code" }, 404);
  }
  if (tenancy.tenantUserId && tenancy.tenantUserId !== userId) {
    return c.json(
      { error: "CONFLICT", message: "This invite code has already been claimed" },
      409,
    );
  }

  await db
    .update(tenancies)
    .set({ tenantUserId: userId, updatedAt: new Date() })
    .where(eq(tenancies.id, tenancy.id));

  const property = await db.query.properties.findFirst({
    where: eq(properties.id, tenancy.propertyId),
  });
  const bed = await db.query.beds.findFirst({
    where: eq(beds.id, tenancy.bedId),
  });
  const room = bed
    ? await db.query.rooms.findFirst({ where: eq(rooms.id, bed.roomId) })
    : null;

  return c.json({
    tenancyId: tenancy.id,
    propertyName: property?.name ?? "",
    city: property?.city ?? "",
    roomNumber: room?.roomNumber ?? "",
    bedLabel: bed?.bedLabel ?? "",
    agreedRent: tenancy.agreedRent,
    securityDeposit: tenancy.securityDeposit,
  });
});

/**
 * GET /api/v1/tenancies/my-stay (Resident App — T2 Home & T6 My PG)
 */
tenancyRoutes.get("/tenancies/my-stay", async (c) => {
  const userId = c.get("userId");
  const db = createDb(c.env.DB);

  const stay = await db.query.tenancies.findFirst({
    where: and(
      eq(tenancies.tenantUserId, userId),
      inArray(tenancies.status, ["ACTIVE", "ON_NOTICE"]),
    ),
  });

  if (!stay) {
    return c.json({ stay: null });
  }

  const property = await db.query.properties.findFirst({
    where: eq(properties.id, stay.propertyId),
  });
  const bed = await db.query.beds.findFirst({ where: eq(beds.id, stay.bedId) });
  const room = bed
    ? await db.query.rooms.findFirst({ where: eq(rooms.id, bed.roomId) })
    : null;

  return c.json({
    stay: {
      tenancyId: stay.id,
      status: stay.status,
      moveInDate: stay.moveInDate,
      noticeDate: stay.noticeDate,
      agreedRent: stay.agreedRent,
      securityDeposit: stay.securityDeposit,
      noticePeriodDays: stay.noticePeriodDays,
      roomNumber: room?.roomNumber ?? "",
      bedLabel: bed?.bedLabel ?? "",
      property: property
        ? {
            id: property.id,
            name: property.name,
            address: property.address,
            city: property.city,
            upiId: property.upiId,
            wifiName: property.wifiName,
            wifiPassword: property.wifiPassword,
            houseRules: property.houseRules,
          }
        : null,
    },
  });
});
