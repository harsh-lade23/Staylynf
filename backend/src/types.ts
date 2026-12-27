export type UserRole = "OWNER" | "WARDEN" | "TENANT";

/**
 * Cloudflare Worker runtime bindings (configured in wrangler.toml & wrangler secrets).
 */
export interface Env {
  DB: D1Database;
  MEDIA_BUCKET: R2Bucket;
  ENVIRONMENT: string;
  FIREBASE_PROJECT_ID?: string;
}

/**
 * Per-request context variables populated by Auth & RBAC middleware (Step 1.3).
 */
export interface AppVariables {
  userId: string;
  firebaseUid: string;
  userRole: UserRole;
}

export interface AppBindings {
  Bindings: Env;
  Variables: AppVariables;
}
