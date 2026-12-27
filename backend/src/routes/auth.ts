import { Hono } from "hono";
import { authMiddleware } from "../middleware/auth";
import type { AppBindings } from "../types";

export const authRoutes = new Hono<AppBindings>();

// All /api/v1/auth/* routes require authentication
authRoutes.use("*", authMiddleware);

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
