export type UserRole = "OWNER" | "WARDEN" | "TENANT";

/**
 * Granular permissions for Caretakers / Wardens scoped per property.
 * Stored as JSON in `property_staff.permissions_json`.
 */
export interface WardenPermissions {
  canViewRooms: boolean;
  canLogMeters: boolean;
  canResolveIssues: boolean;
  canRecordCashPayment: boolean;
  canViewRevenue: boolean; // Always false for default Warden preset
}

export const DEFAULT_WARDEN_PERMISSIONS: WardenPermissions = {
  canViewRooms: true,
  canLogMeters: true,
  canResolveIssues: true,
  canRecordCashPayment: true,
  canViewRevenue: false,
};

/**
 * Cloudflare Worker runtime bindings (configured in wrangler.toml & wrangler secrets).
 */
export interface Env {
  DB: D1Database;
  MEDIA_BUCKET?: R2Bucket;
  ENVIRONMENT: string;
  FIREBASE_PROJECT_ID?: string;
  FIREBASE_SERVICE_ACCOUNT_JSON?: string;
}

/**
 * Per-request context variables populated by Auth & RBAC middleware.
 */
export interface AppVariables {
  userId: string;
  firebaseUid: string;
  userRole: UserRole;
  propertyRole?: UserRole;
  wardenPermissions?: WardenPermissions;
}

export interface AppBindings {
  Bindings: Env;
  Variables: AppVariables;
}
