import { and, eq } from "drizzle-orm";
import type { MiddlewareHandler } from "hono";
import { createDb, properties, propertyStaff, tenancies } from "../db";
import {
  DEFAULT_WARDEN_PERMISSIONS,
  type AppBindings,
  type UserRole,
  type WardenPermissions,
} from "../types";

/**
 * Simple role gate: blocks requests whose authenticated role is not in `allowedRoles`.
 * Example: `requireRole("OWNER")` for total revenue & staff management routes.
 */
export function requireRole(...allowedRoles: UserRole[]): MiddlewareHandler<AppBindings> {
  return async (c, next) => {
    const role = c.get("userRole");
    if (!role || !allowedRoles.includes(role)) {
      return c.json(
        {
          error: "FORBIDDEN",
          message: "You do not have permission to access this resource",
        },
        403,
      );
    }
    await next();
  };
}

export interface PropertyAccessOptions {
  /** Which property-level roles are permitted on this route. */
  allowedRoles: UserRole[];
  /** Optional granular permission flag required when the caller is a WARDEN. */
  requiredWardenPermission?: keyof WardenPermissions;
  /** Route param name holding the property ID (defaults to "propertyId"). */
  paramName?: string;
}

/**
 * Multi-tenant property isolation & RBAC guard.
 * Verifies in D1 that the caller is either:
 * - the OWNER of `:propertyId`,
 * - an active WARDEN assigned to `:propertyId` (with the required permission flag), or
 * - an active TENANT living in `:propertyId`.
 *
 * Prevents cross-PG data leaks even if a malicious user guesses another PG's UUID.
 */
export function requirePropertyAccess(
  options: PropertyAccessOptions,
): MiddlewareHandler<AppBindings> {
  const paramName = options.paramName ?? "propertyId";

  return async (c, next) => {
    const userId = c.get("userId");
    const propertyId = c.req.param(paramName);

    if (!propertyId) {
      return c.json({ error: "BAD_REQUEST", message: `Missing ${paramName} parameter` }, 400);
    }

    const db = createDb(c.env.DB);

    // 1. Check Owner
    if (options.allowedRoles.includes("OWNER")) {
      const owned = await db.query.properties.findFirst({
        where: and(eq(properties.id, propertyId), eq(properties.ownerId, userId)),
      });
      if (owned) {
        c.set("propertyRole", "OWNER");
        await next();
        return;
      }
    }

    // 2. Check Active Warden + Granular Permission
    if (options.allowedRoles.includes("WARDEN")) {
      const staff = await db.query.propertyStaff.findFirst({
        where: and(
          eq(propertyStaff.propertyId, propertyId),
          eq(propertyStaff.userId, userId),
          eq(propertyStaff.isActive, true),
        ),
      });
      if (staff) {
        let perms: WardenPermissions = DEFAULT_WARDEN_PERMISSIONS;
        try {
          perms = { ...DEFAULT_WARDEN_PERMISSIONS, ...JSON.parse(staff.permissionsJson) };
        } catch {
          perms = DEFAULT_WARDEN_PERMISSIONS;
        }

        if (options.requiredWardenPermission && !perms[options.requiredWardenPermission]) {
          return c.json(
            {
              error: "FORBIDDEN",
              message: "Your Caretaker/Warden role does not allow this action",
            },
            403,
          );
        }

        c.set("propertyRole", "WARDEN");
        c.set("wardenPermissions", perms);
        await next();
        return;
      }
    }

    // 3. Check Active Tenant
    if (options.allowedRoles.includes("TENANT")) {
      const residency = await db.query.tenancies.findFirst({
        where: and(
          eq(tenancies.propertyId, propertyId),
          eq(tenancies.tenantUserId, userId),
        ),
      });
      if (residency && residency.status !== "EXITED") {
        c.set("propertyRole", "TENANT");
        await next();
        return;
      }
    }

    return c.json(
      { error: "FORBIDDEN", message: "You do not have access to this PG property" },
      403,
    );
  };
}
