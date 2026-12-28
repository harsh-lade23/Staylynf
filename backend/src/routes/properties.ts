import { zValidator } from "@hono/zod-validator";
import { and, asc, eq } from "drizzle-orm";
import { Hono } from "hono";
import { z } from "zod";
import { createDb, floors, properties, propertyStaff, roomTypes } from "../db";
import { authMiddleware } from "../middleware/auth";
import { requirePropertyAccess } from "../middleware/rbac";
import type { AppBindings } from "../types";

export const propertyRoutes = new Hono<AppBindings>();
propertyRoutes.use("*", authMiddleware);

const createPropertySchema = z.object({
  name: z.string().trim().min(2).max(100),
  address: z.string().trim().min(2).max(250),
  city: z.string().trim().min(2).max(80),
  upiId: z.string().trim().max(100).optional(),
  electricityRatePerUnit: z.number().min(0).max(50).default(9.5),
  billingDay: z.number().int().min(1).max(28).default(5),
  billingCycleType: z
    .enum(["CALENDAR_MONTH", "JOIN_DATE_ANNIVERSARY"])
    .default("CALENDAR_MONTH"),
  wifiName: z.string().trim().max(80).optional(),
  wifiPassword: z.string().trim().max(80).optional(),
  houseRules: z.string().trim().max(2000).optional(),
});

const updatePropertySchema = createPropertySchema.partial();

const createFloorSchema = z.object({
  id: z.string().min(4).max(120).optional(),
  name: z.string().trim().min(1).max(50),
  wingLabel: z.string().trim().max(50).optional(),
  sortOrder: z.number().int().min(0).max(100).default(0),
});

const createRoomTypeSchema = z.object({
  name: z.string().trim().min(2).max(80),
  defaultBedCapacity: z.number().int().min(1).max(12).default(2),
  defaultMonthlyRent: z.number().positive(),
  amenities: z.array(z.string().trim().min(1).max(40)).default([]),
});

/**
 * POST /api/v1/properties
 * Creates a new PG property and seeds 1 starter floor + 2 common Room Type presets
 * so first-time owners can start adding rooms immediately.
 */
propertyRoutes.post("/", zValidator("json", createPropertySchema), async (c) => {
  const userId = c.get("userId");
  const body = c.req.valid("json");
  const db = createDb(c.env.DB);
  const now = new Date();
  const propertyId = crypto.randomUUID();

  await db.insert(properties).values({
    id: propertyId,
    ownerId: userId,
    name: body.name,
    address: body.address,
    city: body.city,
    upiId: body.upiId ?? null,
    electricityRatePerUnit: body.electricityRatePerUnit,
    billingDay: body.billingDay,
    billingCycleType: body.billingCycleType,
    wifiName: body.wifiName ?? null,
    wifiPassword: body.wifiPassword ?? null,
    houseRules: body.houseRules ?? null,
    createdAt: now,
    updatedAt: now,
  });

  // Seed default Floor 1 + 2 starter Room Types (fully editable/extensible later)
  await db.insert(floors).values({
    id: crypto.randomUUID(),
    propertyId,
    name: "Floor 1",
    wingLabel: null,
    sortOrder: 1,
    isArchived: false,
    createdAt: now,
  });

  await db.insert(roomTypes).values([
    {
      id: crypto.randomUUID(),
      propertyId,
      name: "AC 2-Sharing",
      defaultBedCapacity: 2,
      defaultMonthlyRent: 9500,
      amenitiesJson: JSON.stringify(["AC", "WIFI", "ATTACHED_BATH"]),
      isDefault: true,
      createdAt: now,
    },
    {
      id: crypto.randomUUID(),
      propertyId,
      name: "Non-AC 3-Sharing",
      defaultBedCapacity: 3,
      defaultMonthlyRent: 7000,
      amenitiesJson: JSON.stringify(["WIFI"]),
      isDefault: false,
      createdAt: now,
    },
  ]);

  return c.json({ id: propertyId, ...body, role: "OWNER" }, 201);
});

/**
 * GET /api/v1/properties
 * Lists all PG properties accessible to the caller (as OWNER or active WARDEN).
 */
propertyRoutes.get("/", async (c) => {
  const userId = c.get("userId");
  const db = createDb(c.env.DB);

  const owned = await db
    .select()
    .from(properties)
    .where(eq(properties.ownerId, userId));

  const staffLinks = await db
    .select({ property: properties })
    .from(propertyStaff)
    .innerJoin(properties, eq(propertyStaff.propertyId, properties.id))
    .where(and(eq(propertyStaff.userId, userId), eq(propertyStaff.isActive, true)));

  return c.json({
    properties: [
      ...owned.map((p) => ({ ...p, role: "OWNER" as const })),
      ...staffLinks.map((s) => ({ ...s.property, role: "WARDEN" as const })),
    ],
  });
});

/**
 * PATCH /api/v1/properties/:propertyId (OWNER only)
 */
propertyRoutes.patch(
  "/:propertyId",
  requirePropertyAccess({ allowedRoles: ["OWNER"] }),
  zValidator("json", updatePropertySchema),
  async (c) => {
    const propertyId = c.req.param("propertyId");
    const body = c.req.valid("json");
    const db = createDb(c.env.DB);

    await db
      .update(properties)
      .set({ ...body, updatedAt: new Date() })
      .where(eq(properties.id, propertyId));

    const updated = await db.query.properties.findFirst({
      where: eq(properties.id, propertyId),
    });
    return c.json({ property: updated });
  },
);

/**
 * GET /api/v1/properties/:propertyId/floors
 */
propertyRoutes.get(
  "/:propertyId/floors",
  requirePropertyAccess({ allowedRoles: ["OWNER", "WARDEN"] }),
  async (c) => {
    const propertyId = c.req.param("propertyId");
    const db = createDb(c.env.DB);

    const list = await db
      .select()
      .from(floors)
      .where(and(eq(floors.propertyId, propertyId), eq(floors.isArchived, false)))
      .orderBy(asc(floors.sortOrder), asc(floors.name));

    return c.json({ floors: list });
  },
);

/**
 * POST /api/v1/properties/:propertyId/floors (OWNER only)
 */
propertyRoutes.post(
  "/:propertyId/floors",
  requirePropertyAccess({ allowedRoles: ["OWNER"] }),
  zValidator("json", createFloorSchema),
  async (c) => {
    const propertyId = c.req.param("propertyId");
    const body = c.req.valid("json");
    const db = createDb(c.env.DB);
    const id = body.id ?? crypto.randomUUID();

    const existing = await db.query.floors.findFirst({ where: eq(floors.id, id) });
    if (existing) {
      return c.json(existing, 200);
    }

    await db.insert(floors).values({
      id,
      propertyId,
      name: body.name,
      wingLabel: body.wingLabel ?? null,
      sortOrder: body.sortOrder,
      isArchived: false,
      createdAt: new Date(),
    });

    return c.json({ id, propertyId, ...body }, 201);
  },
);

/**
 * GET /api/v1/properties/:propertyId/room-types
 */
propertyRoutes.get(
  "/:propertyId/room-types",
  requirePropertyAccess({ allowedRoles: ["OWNER", "WARDEN"] }),
  async (c) => {
    const propertyId = c.req.param("propertyId");
    const db = createDb(c.env.DB);

    const list = await db
      .select()
      .from(roomTypes)
      .where(eq(roomTypes.propertyId, propertyId));

    return c.json({
      roomTypes: list.map((rt) => ({
        ...rt,
        amenities: safeParseStringArray(rt.amenitiesJson),
      })),
    });
  },
);

/**
 * POST /api/v1/properties/:propertyId/room-types (OWNER only)
 */
propertyRoutes.post(
  "/:propertyId/room-types",
  requirePropertyAccess({ allowedRoles: ["OWNER"] }),
  zValidator("json", createRoomTypeSchema),
  async (c) => {
    const propertyId = c.req.param("propertyId");
    const body = c.req.valid("json");
    const db = createDb(c.env.DB);
    const id = crypto.randomUUID();

    await db.insert(roomTypes).values({
      id,
      propertyId,
      name: body.name,
      defaultBedCapacity: body.defaultBedCapacity,
      defaultMonthlyRent: body.defaultMonthlyRent,
      amenitiesJson: JSON.stringify(body.amenities),
      isDefault: false,
      createdAt: new Date(),
    });

    return c.json({ id, propertyId, ...body }, 201);
  },
);

function safeParseStringArray(raw: string | null): string[] {
  if (!raw) return [];
  try {
    const parsed = JSON.parse(raw);
    return Array.isArray(parsed) ? parsed.filter((x) => typeof x === "string") : [];
  } catch {
    return [];
  }
}
