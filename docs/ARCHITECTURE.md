# StayLynf — Architecture & Engineering Conventions

This document defines the exact folder structure, naming rules, decoupled data model, offline sync engine, performance standards, and CI/CD conventions for **StayLynf**.

---

## 1. Monorepo Directory Structure

```text
Staylynf/
├── app-owner/                   # StayLynf Manager (com.nuvi.staylynf.owner)
├── app-tenant/                  # StayLynf Resident (com.nuvi.staylynf.tenant)
├── build-logic/                 # Gradle Convention Plugins (android-app, android-lib, compose, hilt)
├── core/
│   ├── common/                  # Dispatchers, Result wrappers, Date/Currency formatters
│   ├── model/                   # Pure Kotlin @Immutable domain models & enums
│   ├── designsystem/            # Material 3 Theme, Typography (Plus Jakarta Sans + Inter), Colors, UI Kit
│   ├── auth/                    # Firebase Auth wrapper, Token provider, Session manager
│   ├── database/                # Room DB, DAOs, Entities, Migrations, sync_outbox table
│   ├── network/                 # Retrofit APIs, OkHttp interceptors, DTOs, Error mapper
│   ├── sync/                    # WorkManager OutboxSyncWorker, PullSyncCoordinator, Conflict resolver
│   ├── pdf/                     # On-device Android PdfDocument rent & exit settlement receipts
│   └── testing/                 # Shared test rules, fake repositories, test fixtures
├── feature/
│   ├── auth/                    # Shared Phone OTP / Google Sign-In UI + ViewModels
│   ├── owner-dashboard/         # KPI Dashboard, Quick Actions, Pending UPI strip
│   ├── properties/              # Property setup, Dynamic Floors, Room Types, Rooms, Beds, Onboarding
│   ├── ledger/                  # Invoices, Cash+UPI split payments, UPI approval, Receipt viewer
│   ├── electricity/             # Room sub-meter reading entry & proration preview
│   ├── settlement/              # Notice period & Exit security deposit calculator
│   ├── complaints/              # Shared ticket list, detail, photo upload, status updates
│   ├── notices/                 # Shared notice board + Owner broadcast composer
│   ├── staff/                   # Caretaker/Warden RBAC invite & permission controls
│   └── tenant-home/             # Resident Home, Invite Code join, UPI pay flow, Move-out estimator
├── backend/                     # Cloudflare Workers (TypeScript + Hono + Drizzle ORM + D1 + R2)
├── docker/
│   └── jenkins/                 # Local Docker Compose for CV Jenkins pipeline verification
├── .github/workflows/           # pr-check.yml (Jira + Lint + Test + Build), release.yml
├── Jenkinsfile                  # Declarative Jenkins pipeline (CV proof)
└── docs/
    ├── CONTEXT.md               # Living master tracker & iteration log
    ├── ARCHITECTURE.md          # This file
    ├── UI_DESIGN_SPEC.md        # Screen inventory & Stitch prompts
    ├── Style/                   # Visual design system sheets & Stitch zip
    └── designs/                 # Extracted Stitch tokens & screen exports
```

---

## 2. Decoupled Data Model Principles (Simple v1.0, Easy Future Expansion)

To avoid tightly coupling the codebase to a rigid PG layout, the **Cloudflare D1** and **Room** schemas follow normalized, extensible tables from Day 1:

1. **Dynamic Floors (`floors`):**
   - `floors(id, property_id, name, sort_order, wing_label, is_archived)`
   - Supports arbitrary floor counts & names (`Ground`, `1st Floor`, `Terrace`, `Block B - 2nd`).
2. **Configurable Room Types & Facilities (`room_types`):**
   - `room_types(id, property_id, name, default_bed_capacity, default_monthly_rent, amenities_json, is_default)`
   - Example amenities JSON: `["AC", "ATTACHED_BATH", "BALCONY", "WIFI", "GEYSER"]`.
   - In v1.0 we seed clean default presets (e.g., *AC 2-Sharing*, *Non-AC 3-Sharing*, *Single AC*) so onboarding takes 30 seconds, while future v1.1+ lets owners build unlimited custom room types & filter by facilities without touching the DB schema.
3. **Rooms & Beds with Overrides (`rooms`, `beds`):**
   - `rooms(id, property_id, floor_id, room_type_id, room_number, electricity_mode, has_sub_meter, custom_rent_override, amenities_override_json)`
   - `beds(id, room_id, bed_label, custom_rent_override, status)`
   - Rent resolution priority: `tenancy.agreed_rent` → `bed.custom_rent_override` → `room.custom_rent_override` → `room_type.default_monthly_rent`.
4. **Extensible Invoice Line Items (`invoices` + `invoice_items`):**
   - `invoices(id, tenancy_id, billing_month, total_amount, paid_amount, status, due_date)`
   - `invoice_items(id, invoice_id, item_type, label, amount, metadata_json)`
   - `item_type` supports `RENT`, `ELECTRICITY`, `FOOD`, `LAUNDRY`, `PARKING`, `DAMAGE`, `CUSTOM` — so adding new charge types never requires altering the `invoices` table.
5. **Flexible Billing Cycles & Bed Transfers:**
   - `properties.billing_cycle_type` (`CALENDAR_MONTH` | `ANNIVERSARY`) defaults to `CALENDAR_MONTH` in v1.0.
   - `tenancies` tracks `bed_id`, `move_in_date`, `notice_date`, `move_out_date`, `agreed_rent`, `security_deposit`, `status` — ready for mid-month bed transfers in v1.1.

---

## 3. Real-World Naming Conventions
Keep every file immediately obvious to any senior Android reviewer:
- **Screens:** `<Feature>Screen.kt` (stateless composable taking `uiState` + lambdas) and `<Feature>Route.kt` (collects `ViewModel` state + handles navigation/snackbars).
- **ViewModels:** `<Feature>ViewModel.kt` exposing `val uiState: StateFlow<<Feature>UiState>` and `val effects: Flow<<Feature>Effect>`.
- **State Models:** `<Feature>UiState.kt` annotated with `@Immutable`; list properties use `ImmutableList<T>`.
- **Repositories:** `<Domain>Repository.kt` (interface) and `OfflineFirst<Domain>Repository.kt` (implementation).
- **Entities vs. Domain Models vs. Network DTOs:**
  - `InvoiceEntity` (`:core:database`)
  - `Invoice` (`:core:model`)
  - `InvoiceDto` (`:core:network`)
  - Explicit mapper extensions (`toDomain()`, `toEntity()`).
- **Use Cases:** Only create a UseCase for genuine non-trivial domain logic shared across screens (e.g., `CalculateElectricitySplitUseCase`, `CalculateExitSettlementUseCase`, `RecordSplitPaymentUseCase`).

---

## 4. Offline-First & Sync Architecture
1. **Single Source of Truth (SSOT):** UI **never** renders directly from network responses. Network responses write into Room; UI observes Room `Flow`s.
2. **Idempotent Outbox Writes:**
   - Every local mutation generates a UUID `clientMutationId`.
   - In a single Room `@Transaction`, write the optimistic local entity (marked `syncState = PENDING`) **and** insert a `SyncOutboxEntity`.
   - Enqueue `OutboxSyncWorker` (unique work, `ExistingWorkPolicy.APPEND_OR_REPLACE`, `NetworkType.CONNECTED`).
   - Backend checks `client_mutation_id` unique constraint — duplicate retries return `200 OK` safely with zero duplicate ledger entries.
3. **RBAC Enforcement:**
   - Roles: `OWNER`, `WARDEN`, `TENANT`.
   - UI hides restricted sections for `WARDEN`, **and** Cloudflare Worker middleware enforces the exact same RBAC rules server-side.

---

## 5. Performance & Smoothness Rules
- Enable **Compose Strong Skipping Mode** and audit recompositions on list/dashboard screens.
- Every `LazyColumn`/`LazyRow` must specify stable `key` and `contentType`.
- Compress all captured images (KYC, UPI screenshots, meter photos, complaint photos) off the main thread (`Dispatchers.Default`, max 1080px, ~150KB) before pre-signed R2 upload.
- Add **Baseline Profiles** and enable **R8 Full Mode** before Play Store release.

---

## 6. Git, Jira & CI/CD Conventions
- **Branch format:** `feature/PG-12-short-slug`, `fix/PG-34-short-slug`, `chore/PG-5-short-slug`.
- **Commit format:** Conventional Commits with Jira key, e.g., `feat(ledger): add cash+upi split [PG-14]`.
- **PR Gate (`pr-check.yml`):** Fails automatically if PR title/branch lacks a valid Jira ticket key (`PG-\d+`), or if `ktlint`, `detekt`, unit tests, or debug builds fail.
