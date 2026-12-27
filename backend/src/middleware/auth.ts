import { eq } from "drizzle-orm";
import type { MiddlewareHandler } from "hono";
import { createRemoteJWKSet, jwtVerify } from "jose";
import { createDb, users } from "../db";
import type { AppBindings, UserRole } from "../types";

const FIREBASE_JWKS_URL = new URL(
  "https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com",
);

// Cached remote JWKS fetcher (uses Web Crypto API natively on Cloudflare Workers)
const firebaseJwks = createRemoteJWKSet(FIREBASE_JWKS_URL);

export interface VerifiedFirebaseIdentity {
  firebaseUid: string;
  email?: string;
  phone?: string;
  name?: string;
}

/**
 * Verifies a Firebase Auth ID Token (RS256 JWT) using Google's public JWKS keys.
 * Checks cryptographic signature, expiry, issuer, audience (project ID), and subject (uid).
 */
export async function verifyFirebaseIdToken(
  token: string,
  projectId: string,
): Promise<VerifiedFirebaseIdentity> {
  const { payload } = await jwtVerify(token, firebaseJwks, {
    issuer: `https://securetoken.google.com/${projectId}`,
    audience: projectId,
  });

  if (!payload.sub || typeof payload.sub !== "string") {
    throw new Error("Token missing subject (uid)");
  }

  return {
    firebaseUid: payload.sub,
    email: typeof payload.email === "string" ? payload.email : undefined,
    phone: typeof payload.phone_number === "string" ? payload.phone_number : undefined,
    name: typeof payload.name === "string" ? payload.name : undefined,
  };
}

/**
 * Auth middleware for protected `/api/v1/*` routes.
 * - Production: strictly verifies `Authorization: Bearer <Firebase ID Token>`.
 * - Local dev only (`ENVIRONMENT === "development"`): allows `X-Dev-User-Id` & `X-Dev-Role`
 *   headers so developers can test endpoints locally before linking a Firebase project.
 */
export const authMiddleware: MiddlewareHandler<AppBindings> = async (c, next) => {
  const isDev = (c.env?.ENVIRONMENT ?? "development") === "development";
  const devUserId = c.req.header("X-Dev-User-Id");

  if (isDev && devUserId) {
    const devRoleHeader = c.req.header("X-Dev-Role")?.toUpperCase();
    const role: UserRole =
      devRoleHeader === "OWNER" || devRoleHeader === "WARDEN" || devRoleHeader === "TENANT"
        ? devRoleHeader
        : "OWNER";

    c.set("userId", devUserId);
    c.set("firebaseUid", `dev-${devUserId}`);
    c.set("userRole", role);
    await next();
    return;
  }

  const authHeader = c.req.header("Authorization");
  if (!authHeader || !authHeader.startsWith("Bearer ")) {
    return c.json(
      { error: "UNAUTHORIZED", message: "Missing or malformed Authorization header" },
      401,
    );
  }

  const token = authHeader.slice("Bearer ".length).trim();
  const projectId = c.env?.FIREBASE_PROJECT_ID;
  if (!projectId) {
    console.error("FIREBASE_PROJECT_ID is not configured");
    return c.json(
      { error: "AUTH_MISCONFIGURED", message: "Authentication service is not configured" },
      500,
    );
  }

  try {
    const identity = await verifyFirebaseIdToken(token, projectId);
    const db = createDb(c.env.DB);

    let existing = await db.query.users.findFirst({
      where: eq(users.firebaseUid, identity.firebaseUid),
    });

    // Auto-provision user record on first authenticated API call
    if (!existing) {
      const now = new Date();
      const newId = crypto.randomUUID();
      await db.insert(users).values({
        id: newId,
        firebaseUid: identity.firebaseUid,
        name: identity.name ?? identity.phone ?? "StayLynf User",
        phone: identity.phone ?? null,
        email: identity.email ?? null,
        defaultRole: "TENANT",
        createdAt: now,
        updatedAt: now,
      });
      existing = await db.query.users.findFirst({
        where: eq(users.id, newId),
      });
    }

    if (!existing) {
      return c.json({ error: "UNAUTHORIZED", message: "Unable to resolve user profile" }, 401);
    }

    c.set("userId", existing.id);
    c.set("firebaseUid", existing.firebaseUid);
    c.set("userRole", existing.defaultRole);
    await next();
  } catch (err) {
    console.warn("Firebase token verification failed:", err);
    return c.json(
      { error: "UNAUTHORIZED", message: "Invalid or expired authentication token" },
      401,
    );
  }
};
