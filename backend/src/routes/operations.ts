import { zValidator } from "@hono/zod-validator";
import { and, desc, eq, inArray } from "drizzle-orm";
import { Hono } from "hono";
import { z } from "zod";
import {
  complaints,
  createDb,
  notices,
  propertyStaff,
  tenancies,
  users,
} from "../db";
import { authMiddleware } from "../middleware/auth";
import { requirePropertyAccess } from "../middleware/rbac";
import { DEFAULT_WARDEN_PERMISSIONS, type AppBindings } from "../types";

export const operationsRoutes = new Hono<AppBindings>();
operationsRoutes.use("/properties/*", authMiddleware);
operationsRoutes.use("/tenancies/*", authMiddleware);

const createComplaintSchema = z.object({
  id: z.string().min(4).max(120).optional(),
  category: z.string().trim().min(2).max(50),
  title: z.string().trim().min(3).max(120),
  description: z.string().trim().min(3).max(1000),
  photoR2Key: z.string().optional(),
});

const updateComplaintSchema = z.object({
  status: z.enum(["OPEN", "ASSIGNED", "IN_PROGRESS", "RESOLVED"]).optional(),
  assignedToUserId: z.string().optional(),
});

const createNoticeSchema = z.object({
  title: z.string().trim().min(2).max(120),
  body: z.string().trim().min(2).max(2000),
  floorId: z.string().optional(),
});

const inviteStaffSchema = z.object({
  phone: z.string().trim().min(10).max(15),
  permissions: z
    .object({
      canViewRooms: z.boolean().default(true),
      canLogMeters: z.boolean().default(true),
      canResolveIssues: z.boolean().default(true),
      canRecordCashPayment: z.boolean().default(true),
      canViewRevenue: z.boolean().default(false),
    })
    .optional(),
});

// --- Resident Complaints (T5) ---
operationsRoutes.post(
  "/tenancies/my-complaints",
  zValidator("json", createComplaintSchema),
  async (c) => {
    const userId = c.get("userId");
    const body = c.req.valid("json");
    const db = createDb(c.env.DB);

    const stay = await db.query.tenancies.findFirst({
      where: and(
        eq(tenancies.tenantUserId, userId),
        inArray(tenancies.status, ["ACTIVE", "ON_NOTICE"]),
      ),
    });
    if (!stay) {
      return c.json({ error: "FORBIDDEN", message: "No active PG stay found" }, 403);
    }

    const now = new Date();
    const id = body.id ?? crypto.randomUUID();
    const existing = await db.query.complaints.findFirst({ where: eq(complaints.id, id) });
    if (existing) {
      return c.json({ id: existing.id, status: existing.status, duplicate: true }, 200);
    }
    await db.insert(complaints).values({
      id,
      propertyId: stay.propertyId,
      tenancyId: stay.id,
      category: body.category,
      title: body.title,
      description: body.description,
      photoR2Key: body.photoR2Key ?? null,
      status: "OPEN",
      assignedToUserId: null,
      createdAt: now,
      updatedAt: now,
    });

    return c.json({ id, status: "OPEN", ...body }, 201);
  },
);

operationsRoutes.get("/tenancies/my-complaints", async (c) => {
  const userId = c.get("userId");
  const db = createDb(c.env.DB);

  const stay = await db.query.tenancies.findFirst({
    where: and(
      eq(tenancies.tenantUserId, userId),
      inArray(tenancies.status, ["ACTIVE", "ON_NOTICE"]),
    ),
  });
  if (!stay) return c.json({ complaints: [] });

  const list = await db
    .select()
    .from(complaints)
    .where(eq(complaints.tenancyId, stay.id))
    .orderBy(desc(complaints.createdAt));

  return c.json({ complaints: list });
});

// --- Manager / Warden Complaints Board (M11) ---
operationsRoutes.get(
  "/properties/:propertyId/complaints",
  requirePropertyAccess({
    allowedRoles: ["OWNER", "WARDEN"],
    requiredWardenPermission: "canResolveIssues",
  }),
  async (c) => {
    const propertyId = c.req.param("propertyId");
    const db = createDb(c.env.DB);

    const list = await db
      .select()
      .from(complaints)
      .where(eq(complaints.propertyId, propertyId))
      .orderBy(desc(complaints.createdAt));

    return c.json({ complaints: list });
  },
);

operationsRoutes.patch(
  "/properties/:propertyId/complaints/:complaintId",
  requirePropertyAccess({
    allowedRoles: ["OWNER", "WARDEN"],
    requiredWardenPermission: "canResolveIssues",
  }),
  zValidator("json", updateComplaintSchema),
  async (c) => {
    const propertyId = c.req.param("propertyId");
    const complaintId = c.req.param("complaintId");
    const body = c.req.valid("json");
    const db = createDb(c.env.DB);

    await db
      .update(complaints)
      .set({ ...body, updatedAt: new Date() })
      .where(and(eq(complaints.id, complaintId), eq(complaints.propertyId, propertyId)));

    const updated = await db.query.complaints.findFirst({
      where: eq(complaints.id, complaintId),
    });
    return c.json({ complaint: updated });
  },
);

// --- Notices (M11 & T6) ---
operationsRoutes.post(
  "/properties/:propertyId/notices",
  requirePropertyAccess({ allowedRoles: ["OWNER", "WARDEN"] }),
  zValidator("json", createNoticeSchema),
  async (c) => {
    const propertyId = c.req.param("propertyId");
    const userId = c.get("userId");
    const body = c.req.valid("json");
    const db = createDb(c.env.DB);

    const id = crypto.randomUUID();
    await db.insert(notices).values({
      id,
      propertyId,
      floorId: body.floorId ?? null,
      title: body.title,
      body: body.body,
      createdByUserId: userId,
      createdAt: new Date(),
    });

    return c.json({ id, propertyId, ...body }, 201);
  },
);

operationsRoutes.get(
  "/properties/:propertyId/notices",
  requirePropertyAccess({ allowedRoles: ["OWNER", "WARDEN", "TENANT"] }),
  async (c) => {
    const propertyId = c.req.param("propertyId");
    const db = createDb(c.env.DB);

    const list = await db
      .select()
      .from(notices)
      .where(eq(notices.propertyId, propertyId))
      .orderBy(desc(notices.createdAt));

    return c.json({ notices: list });
  },
);

// --- Staff / Caretaker RBAC Invite (M12 — OWNER only) ---
operationsRoutes.post(
  "/properties/:propertyId/staff",
  requirePropertyAccess({ allowedRoles: ["OWNER"] }),
  zValidator("json", inviteStaffSchema),
  async (c) => {
    const propertyId = c.req.param("propertyId");
    const body = c.req.valid("json");
    const db = createDb(c.env.DB);

    const staffUser = await db.query.users.findFirst({
      where: eq(users.phone, body.phone),
    });
    if (!staffUser) {
      return c.json(
        {
          error: "NOT_FOUND",
          message: "No StayLynf account found for this phone number. Ask your caretaker to sign in first.",
        },
        404,
      );
    }

    const permissions = { ...DEFAULT_WARDEN_PERMISSIONS, ...(body.permissions ?? {}) };
    const id = crypto.randomUUID();
    await db.insert(propertyStaff).values({
      id,
      propertyId,
      userId: staffUser.id,
      role: "WARDEN",
      permissionsJson: JSON.stringify(permissions),
      isActive: true,
      createdAt: new Date(),
    });

    return c.json({ id, userId: staffUser.id, role: "WARDEN", permissions }, 201);
  },
);
