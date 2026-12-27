import { Hono } from "hono";
import { describe, expect, it } from "vitest";
import type { AppBindings } from "../types";
import { authMiddleware } from "./auth";
import { requireRole } from "./rbac";

function createProtectedTestApp() {
  const testApp = new Hono<AppBindings>();
  testApp.use("/api/*", authMiddleware);

  testApp.get("/api/owner-only", requireRole("OWNER"), (c) =>
    c.json({ ok: true, role: c.get("userRole") }),
  );

  testApp.get("/api/staff-area", requireRole("OWNER", "WARDEN"), (c) =>
    c.json({ ok: true, role: c.get("userRole") }),
  );

  return testApp;
}

describe("Auth & RBAC Security Middleware", () => {
  const testApp = createProtectedTestApp();

  it("blocks requests with no Authorization header (401)", async () => {
    const res = await testApp.request("/api/owner-only");
    expect(res.status).toBe(401);
  });

  it("blocks WARDEN from OWNER-only revenue routes (403)", async () => {
    const res = await testApp.request("/api/owner-only", {
      headers: { "X-Dev-User-Id": "warden-1", "X-Dev-Role": "WARDEN" },
    });
    expect(res.status).toBe(403);
  });

  it("blocks TENANT from OWNER-only routes (403)", async () => {
    const res = await testApp.request("/api/owner-only", {
      headers: { "X-Dev-User-Id": "tenant-1", "X-Dev-Role": "TENANT" },
    });
    expect(res.status).toBe(403);
  });

  it("allows OWNER into OWNER-only routes (200)", async () => {
    const res = await testApp.request("/api/owner-only", {
      headers: { "X-Dev-User-Id": "owner-1", "X-Dev-Role": "OWNER" },
    });
    expect(res.status).toBe(200);
  });

  it("allows WARDEN into shared OWNER|WARDEN routes (200)", async () => {
    const res = await testApp.request("/api/staff-area", {
      headers: { "X-Dev-User-Id": "warden-1", "X-Dev-Role": "WARDEN" },
    });
    expect(res.status).toBe(200);
  });
});
