import { Hono } from "hono";
import { authMiddleware } from "../middleware/auth";
import { requirePropertyAccess } from "../middleware/rbac";
import type { AppBindings } from "../types";

export const mediaRoutes = new Hono<AppBindings>();
mediaRoutes.use("*", authMiddleware);

const ALLOWED_CATEGORIES = new Set(["kyc", "upi_proof", "meter", "complaint"]);
const ALLOWED_MIME_TYPES: Record<string, string> = {
  "image/jpeg": "jpg",
  "image/png": "png",
  "image/webp": "webp",
};
const MAX_IMAGE_BYTES = 2 * 1024 * 1024; // 2 MB cap (Android compresses to ~150KB)

/**
 * POST /api/v1/media/:propertyId/:category
 * Uploads a compressed image directly into private Cloudflare R2 storage.
 * Returns the `r2Key` to attach to KYC, UPI proofs, meter readings, or complaints.
 */
mediaRoutes.post(
  "/:propertyId/:category",
  requirePropertyAccess({ allowedRoles: ["OWNER", "WARDEN", "TENANT"] }),
  async (c) => {
    const propertyId = c.req.param("propertyId");
    const category = c.req.param("category");
    const userId = c.get("userId");

    if (!ALLOWED_CATEGORIES.has(category)) {
      return c.json(
        { error: "BAD_REQUEST", message: "Invalid media category" },
        400,
      );
    }

    const contentType = (c.req.header("Content-Type") ?? "").split(";")[0].trim();
    const ext = ALLOWED_MIME_TYPES[contentType];
    if (!ext) {
      return c.json(
        {
          error: "UNSUPPORTED_MEDIA_TYPE",
          message: "Only image/jpeg, image/png, and image/webp uploads are allowed",
        },
        415,
      );
    }

    const bytes = await c.req.arrayBuffer();
    if (bytes.byteLength === 0 || bytes.byteLength > MAX_IMAGE_BYTES) {
      return c.json(
        {
          error: "PAYLOAD_TOO_LARGE",
          message: "Image must be non-empty and under 2 MB",
        },
        413,
      );
    }

    const bucket = c.env.MEDIA_BUCKET;
    if (!bucket) {
      return c.json(
        {
          error: "MEDIA_STORAGE_UNAVAILABLE",
          message: "Cloudflare R2 media storage is not enabled on this deployment yet",
        },
        503,
      );
    }

    const filename = `${crypto.randomUUID()}.${ext}`;
    const r2Key = `${propertyId}/${category}/${filename}`;

    await bucket.put(r2Key, bytes, {
      httpMetadata: { contentType },
      customMetadata: {
        propertyId,
        category,
        uploadedBy: userId,
      },
    });

    return c.json(
      {
        r2Key,
        contentType,
        sizeBytes: bytes.byteLength,
      },
      201,
    );
  },
);

/**
 * GET /api/v1/media/:propertyId/:category/:filename
 * Private, RBAC-protected media streaming from Cloudflare R2 (zero R2 egress fees!).
 * Security rule: `kyc` documents are strictly restricted to OWNER only.
 */
mediaRoutes.get(
  "/:propertyId/:category/:filename",
  requirePropertyAccess({ allowedRoles: ["OWNER", "WARDEN", "TENANT"] }),
  async (c) => {
    const propertyId = c.req.param("propertyId");
    const category = c.req.param("category");
    const filename = c.req.param("filename");
    const propertyRole = c.get("propertyRole");

    if (!ALLOWED_CATEGORIES.has(category)) {
      return c.json({ error: "BAD_REQUEST", message: "Invalid media category" }, 400);
    }

    // Privacy guard: tenant KYC docs can ONLY be viewed by the PG Owner
    if (category === "kyc" && propertyRole !== "OWNER") {
      return c.json(
        { error: "FORBIDDEN", message: "Only the PG Owner can view tenant KYC documents" },
        403,
      );
    }

    const bucket = c.env.MEDIA_BUCKET;
    if (!bucket) {
      return c.json(
        {
          error: "MEDIA_STORAGE_UNAVAILABLE",
          message: "Cloudflare R2 media storage is not enabled on this deployment yet",
        },
        503,
      );
    }

    const r2Key = `${propertyId}/${category}/${filename}`;
    const object = await bucket.get(r2Key);
    if (!object) {
      return c.json({ error: "NOT_FOUND", message: "Media file not found" }, 404);
    }

    const headers = new Headers();
    object.writeHttpMetadata(headers);
    headers.set("Cache-Control", "private, max-age=3600");

    return new Response(object.body, { headers });
  },
);
