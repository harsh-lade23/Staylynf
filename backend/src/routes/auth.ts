import { zValidator } from "@hono/zod-validator";
import { eq } from "drizzle-orm";
import { Hono } from "hono";
import { z } from "zod";
import { createDb, users } from "../db";
import { authMiddleware } from "../middleware/auth";
import type { AppBindings } from "../types";

export const authRoutes = new Hono<AppBindings>();

// All /api/v1/auth/* routes require authentication
authRoutes.use("*", authMiddleware);

const registerFcmTokenSchema = z.object({
  fcmToken: z.string().trim().min(10).max(500),
});

/**
 * GET /api/v1/auth/me
 * Returns the authenticated user's resolved ID and role.
 */
authRoutes.get("/me", (c) => {
  return c.json({
    userId: c.get("userId"),
    firebaseUid: c.get("firebaseUid"),
    role: c.get("userRole"),
  });
});

/**
 * POST /api/v1/auth/fcm-token
 * Registers or refreshes the Android device's Firebase Cloud Messaging token for push notifications.
 */
authRoutes.post("/fcm-token", zValidator("json", registerFcmTokenSchema), async (c) => {
  const userId = c.get("userId");
  const { fcmToken } = c.req.valid("json");
  const db = createDb(c.env.DB);

  await db
    .update(users)
    .set({ fcmToken, updatedAt: new Date() })
    .where(eq(users.id, userId));

  return c.json({ ok: true });
});
