import { describe, expect, it } from "vitest";
import { app } from "./index";

describe("StayLynf API — Health & Error Handling", () => {
  it("returns 200 OK on GET /api/v1/health", async () => {
    const res = await app.request("/api/v1/health");
    expect(res.status).toBe(200);

    const body = (await res.json()) as {
      status: string;
      service: string;
      timestamp: string;
    };
    expect(body.status).toBe("ok");
    expect(body.service).toBe("staylynf-api");
    expect(body.timestamp).toBeTruthy();
  });

  it("returns structured JSON 404 for unknown routes", async () => {
    const res = await app.request("/api/v1/does-not-exist");
    expect(res.status).toBe(404);

    const body = (await res.json()) as { error: string; message: string };
    expect(body.error).toBe("NOT_FOUND");
  });
});
