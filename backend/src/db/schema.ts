import {
  index,
  integer,
  real,
  sqliteTable,
  text,
  uniqueIndex,
} from "drizzle-orm/sqlite-core";

/**
 * StayLynf Canonical Cloud Database Schema (Cloudflare D1 / SQLite via Drizzle ORM).
 *
 * Design principles (see docs/ARCHITECTURE.md Section 2):
 * 1. Normalized & decoupled: dynamic `floors`, configurable `room_types` with amenities,
 *    per-room/per-bed rent overrides, and extensible `invoice_items` — simple in v1.0,
 *    zero-rewrite expansion in v1.1+.
 * 2. Offline-first idempotency: `payments.client_mutation_id` is UNIQUE so retried
 *    WorkManager outbox writes can never create duplicate rent entries.
 */

// 1. Users (Owners, Wardens, Tenants authenticated via Firebase Auth)
export const users = sqliteTable(
  "users",
  {
    id: text("id").primaryKey(),
    firebaseUid: text("firebase_uid").notNull().unique(),
    name: text("name").notNull(),
    phone: text("phone"),
    email: text("email"),
    defaultRole: text("default_role", { enum: ["OWNER", "WARDEN", "TENANT"] })
      .notNull()
      .default("TENANT"),
    fcmToken: text("fcm_token"),
    createdAt: integer("created_at", { mode: "timestamp_ms" }).notNull(),
    updatedAt: integer("updated_at", { mode: "timestamp_ms" }).notNull(),
  },
  (t) => [index("idx_users_phone").on(t.phone)],
);

// 2. PG / Co-Living Properties
export const properties = sqliteTable(
  "properties",
  {
    id: text("id").primaryKey(),
    ownerId: text("owner_id")
      .notNull()
      .references(() => users.id, { onDelete: "cascade" }),
    name: text("name").notNull(),
    address: text("address").notNull(),
    city: text("city").notNull(),
    upiId: text("upi_id"),
    electricityRatePerUnit: real("electricity_rate_per_unit").notNull().default(9.0),
    billingDay: integer("billing_day").notNull().default(1),
    billingCycleType: text("billing_cycle_type", {
      enum: ["CALENDAR_MONTH", "JOIN_DATE_ANNIVERSARY"],
    })
      .notNull()
      .default("CALENDAR_MONTH"),
    wifiName: text("wifi_name"),
    wifiPassword: text("wifi_password"),
    houseRules: text("house_rules"),
    createdAt: integer("created_at", { mode: "timestamp_ms" }).notNull(),
    updatedAt: integer("updated_at", { mode: "timestamp_ms" }).notNull(),
  },
  (t) => [index("idx_properties_owner").on(t.ownerId)],
);

// 3. Property Staff (Caretakers / Wardens with scoped RBAC permissions)
export const propertyStaff = sqliteTable(
  "property_staff",
  {
    id: text("id").primaryKey(),
    propertyId: text("property_id")
      .notNull()
      .references(() => properties.id, { onDelete: "cascade" }),
    userId: text("user_id")
      .notNull()
      .references(() => users.id, { onDelete: "cascade" }),
    role: text("role", { enum: ["WARDEN"] }).notNull().default("WARDEN"),
    // JSON permissions preset, e.g. {"canViewRooms":true,"canLogMeters":true,"canResolveIssues":true,"canViewRevenue":false}
    permissionsJson: text("permissions_json").notNull(),
    isActive: integer("is_active", { mode: "boolean" }).notNull().default(true),
    createdAt: integer("created_at", { mode: "timestamp_ms" }).notNull(),
  },
  (t) => [
    uniqueIndex("uq_property_staff_pair").on(t.propertyId, t.userId),
    index("idx_property_staff_user").on(t.userId),
  ],
);

// 4. Dynamic Floors & Wings (never hardcoded to 1, 2, 3)
export const floors = sqliteTable(
  "floors",
  {
    id: text("id").primaryKey(),
    propertyId: text("property_id")
      .notNull()
      .references(() => properties.id, { onDelete: "cascade" }),
    name: text("name").notNull(), // e.g., "Ground Floor", "Floor 1", "Terrace"
    wingLabel: text("wing_label"), // Optional: "Wing A", "Block B"
    sortOrder: integer("sort_order").notNull().default(0),
    isArchived: integer("is_archived", { mode: "boolean" }).notNull().default(false),
    createdAt: integer("created_at", { mode: "timestamp_ms" }).notNull(),
  },
  (t) => [index("idx_floors_property").on(t.propertyId, t.sortOrder)],
);

// 5. Configurable Room Types & Facilities (AC, Attached Bath, Balcony, bed capacity, base rent)
export const roomTypes = sqliteTable(
  "room_types",
  {
    id: text("id").primaryKey(),
    propertyId: text("property_id")
      .notNull()
      .references(() => properties.id, { onDelete: "cascade" }),
    name: text("name").notNull(), // e.g., "AC 2-Sharing", "Single Deluxe"
    defaultBedCapacity: integer("default_bed_capacity").notNull().default(2),
    defaultMonthlyRent: real("default_monthly_rent").notNull(),
    // JSON array of facility tags, e.g. ["AC", "ATTACHED_BATH", "WIFI", "GEYSER"]
    amenitiesJson: text("amenities_json").notNull().default("[]"),
    isDefault: integer("is_default", { mode: "boolean" }).notNull().default(false),
    createdAt: integer("created_at", { mode: "timestamp_ms" }).notNull(),
  },
  (t) => [index("idx_room_types_property").on(t.propertyId)],
);

// 6. Rooms (links Floor + RoomType with optional rent/amenity overrides)
export const rooms = sqliteTable(
  "rooms",
  {
    id: text("id").primaryKey(),
    propertyId: text("property_id")
      .notNull()
      .references(() => properties.id, { onDelete: "cascade" }),
    floorId: text("floor_id")
      .notNull()
      .references(() => floors.id, { onDelete: "cascade" }),
    roomTypeId: text("room_type_id").references(() => roomTypes.id, {
      onDelete: "set null",
    }),
    roomNumber: text("room_number").notNull(), // e.g., "101", "A-204"
    electricityMode: text("electricity_mode", {
      enum: ["SUB_METER", "FIXED_MONTHLY", "INCLUDED_IN_RENT"],
    })
      .notNull()
      .default("SUB_METER"),
    hasSubMeter: integer("has_sub_meter", { mode: "boolean" }).notNull().default(true),
    customRentOverride: real("custom_rent_override"),
    amenitiesOverrideJson: text("amenities_override_json"),
    createdAt: integer("created_at", { mode: "timestamp_ms" }).notNull(),
  },
  (t) => [
    uniqueIndex("uq_rooms_property_number").on(t.propertyId, t.roomNumber),
    index("idx_rooms_floor").on(t.floorId),
  ],
);

// 7. Beds inside Rooms (supports per-bed rent override, e.g., corner/window bed)
export const beds = sqliteTable(
  "beds",
  {
    id: text("id").primaryKey(),
    roomId: text("room_id")
      .notNull()
      .references(() => rooms.id, { onDelete: "cascade" }),
    bedLabel: text("bed_label").notNull(), // e.g., "Bed A", "Bed B"
    customRentOverride: real("custom_rent_override"),
    status: text("status", { enum: ["VACANT", "OCCUPIED", "ON_NOTICE"] })
      .notNull()
      .default("VACANT"),
    createdAt: integer("created_at", { mode: "timestamp_ms" }).notNull(),
  },
  (t) => [index("idx_beds_room").on(t.roomId)],
);

// 8. Tenancies (Active & historical stays, invite code linking, notice & exit dates)
export const tenancies = sqliteTable(
  "tenancies",
  {
    id: text("id").primaryKey(),
    propertyId: text("property_id")
      .notNull()
      .references(() => properties.id, { onDelete: "cascade" }),
    bedId: text("bed_id")
      .notNull()
      .references(() => beds.id, { onDelete: "restrict" }),
    tenantUserId: text("tenant_user_id").references(() => users.id, {
      onDelete: "set null",
    }),
    tenantName: text("tenant_name").notNull(),
    tenantPhone: text("tenant_phone").notNull(),
    inviteCode: text("invite_code").notNull().unique(), // 6-digit join code for Resident app
    moveInDate: text("move_in_date").notNull(), // ISO YYYY-MM-DD
    noticeDate: text("notice_date"),
    moveOutDate: text("move_out_date"),
    agreedRent: real("agreed_rent").notNull(),
    securityDeposit: real("security_deposit").notNull().default(0),
    noticePeriodDays: integer("notice_period_days").notNull().default(30),
    kycR2Key: text("kyc_r2_key"), // Private R2 key (Owner-only visibility)
    status: text("status", { enum: ["ACTIVE", "ON_NOTICE", "EXITED"] })
      .notNull()
      .default("ACTIVE"),
    createdAt: integer("created_at", { mode: "timestamp_ms" }).notNull(),
    updatedAt: integer("updated_at", { mode: "timestamp_ms" }).notNull(),
  },
  (t) => [
    index("idx_tenancies_property_status").on(t.propertyId, t.status),
    index("idx_tenancies_tenant_user").on(t.tenantUserId),
    index("idx_tenancies_bed").on(t.bedId),
  ],
);

// 9. Room Sub-Meter Electricity Readings
export const meterReadings = sqliteTable(
  "meter_readings",
  {
    id: text("id").primaryKey(),
    propertyId: text("property_id")
      .notNull()
      .references(() => properties.id, { onDelete: "cascade" }),
    roomId: text("room_id")
      .notNull()
      .references(() => rooms.id, { onDelete: "cascade" }),
    billingMonth: text("billing_month").notNull(), // "YYYY-MM", e.g., "2026-12"
    previousReading: real("previous_reading").notNull(),
    currentReading: real("current_reading").notNull(),
    ratePerUnit: real("rate_per_unit").notNull(),
    photoR2Key: text("photo_r2_key"),
    recordedByUserId: text("recorded_by_user_id")
      .notNull()
      .references(() => users.id),
    recordedAt: integer("recorded_at", { mode: "timestamp_ms" }).notNull(),
  },
  (t) => [
    uniqueIndex("uq_meter_room_month").on(t.roomId, t.billingMonth),
    index("idx_meter_property_month").on(t.propertyId, t.billingMonth),
  ],
);

// 10. Monthly Invoices
export const invoices = sqliteTable(
  "invoices",
  {
    id: text("id").primaryKey(),
    propertyId: text("property_id")
      .notNull()
      .references(() => properties.id, { onDelete: "cascade" }),
    tenancyId: text("tenancy_id")
      .notNull()
      .references(() => tenancies.id, { onDelete: "cascade" }),
    billingMonth: text("billing_month").notNull(), // "YYYY-MM"
    totalAmount: real("total_amount").notNull(),
    paidAmount: real("paid_amount").notNull().default(0),
    status: text("status", {
      enum: ["DUE", "PARTIAL", "PENDING_VERIFICATION", "OVERDUE", "PAID"],
    })
      .notNull()
      .default("DUE"),
    dueDate: text("due_date").notNull(), // ISO YYYY-MM-DD
    createdAt: integer("created_at", { mode: "timestamp_ms" }).notNull(),
    updatedAt: integer("updated_at", { mode: "timestamp_ms" }).notNull(),
  },
  (t) => [
    uniqueIndex("uq_invoices_tenancy_month").on(t.tenancyId, t.billingMonth),
    index("idx_invoices_property_month_status").on(
      t.propertyId,
      t.billingMonth,
      t.status,
    ),
  ],
);

// 11. Extensible Invoice Line Items (Rent, Electricity, Food, Laundry, Parking, Damage, Custom)
export const invoiceItems = sqliteTable(
  "invoice_items",
  {
    id: text("id").primaryKey(),
    invoiceId: text("invoice_id")
      .notNull()
      .references(() => invoices.id, { onDelete: "cascade" }),
    itemType: text("item_type", {
      enum: [
        "RENT",
        "ELECTRICITY",
        "FOOD",
        "LAUNDRY",
        "PARKING",
        "DAMAGE",
        "DEPOSIT_OFFSET",
        "CUSTOM",
      ],
    }).notNull(),
    label: text("label").notNull(),
    amount: real("amount").notNull(),
    metadataJson: text("metadata_json"), // e.g., electricity proration math for Resident transparency
  },
  (t) => [index("idx_invoice_items_invoice").on(t.invoiceId)],
);

// 12. Split-Tender Payments (Cash + UPI + Bank Transfer, with Offline Idempotency Key)
export const payments = sqliteTable(
  "payments",
  {
    id: text("id").primaryKey(),
    propertyId: text("property_id")
      .notNull()
      .references(() => properties.id, { onDelete: "cascade" }),
    invoiceId: text("invoice_id")
      .notNull()
      .references(() => invoices.id, { onDelete: "cascade" }),
    // Idempotency key generated on Android before queuing in Room sync_outbox
    clientMutationId: text("client_mutation_id").notNull().unique(),
    amount: real("amount").notNull(),
    mode: text("mode", { enum: ["CASH", "UPI", "BANK_TRANSFER"] }).notNull(),
    upiRef: text("upi_ref"),
    proofR2Key: text("proof_r2_key"),
    verificationStatus: text("verification_status", {
      enum: ["APPROVED", "PENDING_APPROVAL", "REJECTED"],
    })
      .notNull()
      .default("APPROVED"),
    recordedByUserId: text("recorded_by_user_id")
      .notNull()
      .references(() => users.id),
    note: text("note"),
    paidAt: integer("paid_at", { mode: "timestamp_ms" }).notNull(),
  },
  (t) => [
    index("idx_payments_invoice").on(t.invoiceId),
    index("idx_payments_property_verification").on(
      t.propertyId,
      t.verificationStatus,
    ),
  ],
);

// 13. Maintenance Complaints & SLA Status Tracking
export const complaints = sqliteTable(
  "complaints",
  {
    id: text("id").primaryKey(),
    propertyId: text("property_id")
      .notNull()
      .references(() => properties.id, { onDelete: "cascade" }),
    tenancyId: text("tenancy_id")
      .notNull()
      .references(() => tenancies.id, { onDelete: "cascade" }),
    category: text("category").notNull(), // Plumbing, Electrical, Wi-Fi, Cleaning, Food, Other
    title: text("title").notNull(),
    description: text("description").notNull(),
    photoR2Key: text("photo_r2_key"),
    status: text("status", {
      enum: ["OPEN", "ASSIGNED", "IN_PROGRESS", "RESOLVED"],
    })
      .notNull()
      .default("OPEN"),
    assignedToUserId: text("assigned_to_user_id").references(() => users.id, {
      onDelete: "set null",
    }),
    createdAt: integer("created_at", { mode: "timestamp_ms" }).notNull(),
    updatedAt: integer("updated_at", { mode: "timestamp_ms" }).notNull(),
  },
  (t) => [index("idx_complaints_property_status").on(t.propertyId, t.status)],
);

// 14. Property & Floor Announcements / Notices
export const notices = sqliteTable(
  "notices",
  {
    id: text("id").primaryKey(),
    propertyId: text("property_id")
      .notNull()
      .references(() => properties.id, { onDelete: "cascade" }),
    // Null = entire property; non-null = specific floor only
    floorId: text("floor_id").references(() => floors.id, {
      onDelete: "set null",
    }),
    title: text("title").notNull(),
    body: text("body").notNull(),
    createdByUserId: text("created_by_user_id")
      .notNull()
      .references(() => users.id),
    createdAt: integer("created_at", { mode: "timestamp_ms" }).notNull(),
  },
  (t) => [index("idx_notices_property_created").on(t.propertyId, t.createdAt)],
);
