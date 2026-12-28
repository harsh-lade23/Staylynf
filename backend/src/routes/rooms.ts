import { zValidator } from "@hono/zod-validator";
import { and, asc, eq, inArray } from "drizzle-orm";
import { Hono } from "hono";
import { z } from "zod";
import { beds, createDb, floors, rooms, roomTypes, tenancies } from "../db";
import { authMiddleware } from "../middleware/auth";
import { requirePropertyAccess } from "../middleware/rbac";
import type { AppBindings } from "../types";

export const roomRoutes = new Hono<AppBindings>();
roomRoutes.use("*", authMiddleware);

const createRoomSchema = z.object({
  id: z.string().min(4).max(120).optional(),
  floorId: z.string().min(1),
  roomTypeId: z.string().min(1).optional(),
  roomNumber: z.string().trim().min(1).max(30),
  bedCount: z.number().int().min(1).max(12).optional(),
  beds: z
    .array(
      z.object({
        id: z.string().min(4).max(120),
        bedLabel: z.string().trim().min(1).max(30),
      }),
    )
    .optional(),
  electricityMode: z
    .enum(["SUB_METER", "FIXED_MONTHLY", "INCLUDED_IN_RENT"])
    .default("SUB_METER"),
  hasSubMeter: z.boolean().default(true),
  customRentOverride: z.number().positive().optional(),
  amenitiesOverride: z.array(z.string().trim().min(1).max(40)).optional(),
});

/**
 * GET /api/v1/properties/:propertyId/rooms
 * Returns rooms with their beds and active tenant summaries (powers M4 Rooms & Beds Floor Map).
 */
roomRoutes.get(
  "/:propertyId/rooms",
  requirePropertyAccess({
    allowedRoles: ["OWNER", "WARDEN"],
    requiredWardenPermission: "canViewRooms",
  }),
  async (c) => {
    const propertyId = c.req.param("propertyId");
    const floorIdFilter = c.req.query("floorId");
    const db = createDb(c.env.DB);

    const roomList = await db
      .select()
      .from(rooms)
      .where(
        floorIdFilter
          ? and(eq(rooms.propertyId, propertyId), eq(rooms.floorId, floorIdFilter))
          : eq(rooms.propertyId, propertyId),
      )
      .orderBy(asc(rooms.roomNumber));

    if (roomList.length === 0) {
      return c.json({ rooms: [] });
    }

    const roomIds = roomList.map((r) => r.id);
    const bedList = await db
      .select()
      .from(beds)
      .where(inArray(beds.roomId, roomIds))
      .orderBy(asc(beds.bedLabel));

    const typeList = await db
      .select()
      .from(roomTypes)
      .where(eq(roomTypes.propertyId, propertyId));
    const typeMap = new Map(typeList.map((t) => [t.id, t]));

    const activeTenancies = await db
      .select()
      .from(tenancies)
      .where(and(eq(tenancies.propertyId, propertyId), inArray(tenancies.status, ["ACTIVE", "ON_NOTICE"])));
    const tenancyByBed = new Map(activeTenancies.map((t) => [t.bedId, t]));

    const bedsByRoom = new Map<string, typeof bedList>();
    for (const b of bedList) {
      const existing = bedsByRoom.get(b.roomId) ?? [];
      existing.push(b);
      bedsByRoom.set(b.roomId, existing);
    }

    const enriched = roomList.map((room) => {
      const rt = room.roomTypeId ? typeMap.get(room.roomTypeId) : undefined;
      const roomBeds = (bedsByRoom.get(room.id) ?? []).map((bed) => {
        const activeTenancy = tenancyByBed.get(bed.id);
        return {
          ...bed,
          effectiveRent:
            activeTenancy?.agreedRent ??
            bed.customRentOverride ??
            room.customRentOverride ??
            rt?.defaultMonthlyRent ??
            0,
          activeTenancy: activeTenancy
            ? {
                id: activeTenancy.id,
                tenantName: activeTenancy.tenantName,
                tenantPhone: activeTenancy.tenantPhone,
                status: activeTenancy.status,
                moveInDate: activeTenancy.moveInDate,
                noticeDate: activeTenancy.noticeDate,
              }
            : null,
        };
      });

      return {
        ...room,
        roomTypeName: rt?.name ?? null,
        baseRent: room.customRentOverride ?? rt?.defaultMonthlyRent ?? 0,
        beds: roomBeds,
      };
    });

    return c.json({ rooms: enriched });
  },
);

/**
 * POST /api/v1/properties/:propertyId/rooms (OWNER only)
 * Creates a room on a floor and auto-generates Bed A, Bed B, ... up to bedCount.
 */
roomRoutes.post(
  "/:propertyId/rooms",
  requirePropertyAccess({ allowedRoles: ["OWNER"] }),
  zValidator("json", createRoomSchema),
  async (c) => {
    const propertyId = c.req.param("propertyId");
    const body = c.req.valid("json");
    const db = createDb(c.env.DB);

    // Verify floor belongs to this property
    const floor = await db.query.floors.findFirst({
      where: and(eq(floors.id, body.floorId), eq(floors.propertyId, propertyId)),
    });
    if (!floor) {
      return c.json({ error: "NOT_FOUND", message: "Floor not found in this property" }, 404);
    }

    let resolvedBedCount = body.bedCount ?? 2;
    if (body.roomTypeId) {
      const rt = await db.query.roomTypes.findFirst({
        where: and(eq(roomTypes.id, body.roomTypeId), eq(roomTypes.propertyId, propertyId)),
      });
      if (!rt) {
        return c.json({ error: "NOT_FOUND", message: "Room type not found in this property" }, 404);
      }
      if (!body.bedCount) {
        resolvedBedCount = rt.defaultBedCapacity;
      }
    }

    const now = new Date();
    const roomId = body.id ?? crypto.randomUUID();

    // Idempotent check for offline-first retries
    const existingRoom = await db.query.rooms.findFirst({ where: eq(rooms.id, roomId) });
    if (existingRoom) {
      const existingBeds = await db.select().from(beds).where(eq(beds.roomId, roomId));
      return c.json({ ...existingRoom, beds: existingBeds }, 200);
    }

    await db.insert(rooms).values({
      id: roomId,
      propertyId,
      floorId: body.floorId,
      roomTypeId: body.roomTypeId ?? null,
      roomNumber: body.roomNumber,
      electricityMode: body.electricityMode,
      hasSubMeter: body.hasSubMeter,
      customRentOverride: body.customRentOverride ?? null,
      amenitiesOverrideJson: body.amenitiesOverride
        ? JSON.stringify(body.amenitiesOverride)
        : null,
      createdAt: now,
    });

    // Use client-provided bed UUIDs for offline-first idempotency, or auto-generate Bed A, B, C...
    const generatedBeds =
      body.beds && body.beds.length > 0
        ? body.beds.map((b) => ({
            id: b.id,
            roomId,
            bedLabel: b.bedLabel,
            customRentOverride: null,
            status: "VACANT" as const,
            createdAt: now,
          }))
        : Array.from({ length: resolvedBedCount }, (_, idx) => ({
            id: crypto.randomUUID(),
            roomId,
            bedLabel: `Bed ${String.fromCharCode(65 + idx)}`,
            customRentOverride: null,
            status: "VACANT" as const,
            createdAt: now,
          }));

    await db.insert(beds).values(generatedBeds);

    return c.json(
      {
        id: roomId,
        propertyId,
        floorId: body.floorId,
        roomNumber: body.roomNumber,
        beds: generatedBeds,
      },
      201,
    );
  },
);
