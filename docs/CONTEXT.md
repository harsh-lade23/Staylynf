# StayLynf — Master Project Context & Living Tracker

> **RULE FOR EVERY ITERATION:** Read this file at the start of every session and update **Current Status**, **Phase Checklist**, and **Iteration Log** at the end of every milestone so context is never lost across chats.

---

## 1. Project Identity
- **Brand Name:** **StayLynf**
  - **App 1 (`:app-owner`):** *StayLynf Manager* — `com.nuvi.staylynf.owner` (PG Owners & Caretakers/Wardens)
  - **App 2 (`:app-tenant`):** *StayLynf Resident* — `com.nuvi.staylynf.tenant` (PG Tenants)
- **GitHub Repository:** `https://github.com/harsh-lade23/Staylynf.git` *(Personal account `harsh-lade23` — MUST use repo-local Git config only, never global company config!)*
- **Workspace Root:** `/Users/harsh.lade/Desktop/xyz/personal/Portfoliio/Staylynf`
- **Current Android Baseline:** AGP `9.5.3`, Kotlin `2.2.10`, Compose BOM `2026.02.01`, `compileSdk = 37`, `targetSdk = 37`, `minSdk = 24`, Java 11.

---

## 2. UI Design & Visual System References (LOCKED)
- **Figma File Key:** `QPtsWEziporiYtx1JHOZaB` (Live Figma MCP access verified!)
  - URL: `https://www.figma.com/design/QPtsWEziporiYtx1JHOZaB/Untitled?node-id=0-1&m=dev&t=g2AGxyOQOBhkoJ88-1`
- **Figma Screen → Node ID Map (Use directly with `get_design_context`):**
  - **Manager App (`:app-owner`):**
    - `1:3` — Login & Role Welcome
    - `1:58` — Set Up Your PG
    - `1:133` — Owner Home Dashboard
    - `1:283` — Warden Home Dashboard
    - `1:430` — Rooms & Beds
    - `1:567` — Room 101 Detail
    - `1:679` — Add Tenant • Room 101 (Bed C)
    - `1:770` — Tenant Added & Invite Code
    - `1:817` — Rent Ledger
    - `1:965` — Invoice & Record Payment
    - `1:1058` — Record Cash / UPI Payment
    - `1:1133` — Sub-Meter Electricity Billing
    - `1:1225` — Exit & Deposit Settlement
    - `1:1311` — Issues & Notices
    - `1:1433` — Staff & Settings
  - **Resident App (`:app-tenant`):**
    - `1:1744` — Resident Join PG
    - `1:1797` — Resident Home Dashboard
    - `1:1888` — Resident Bills & Receipts
    - `1:1977` — Pay Rent via UPI
    - `1:1530` (alt `2:2039`) — Resident Maintenance & Issues
    - `1:1618` (alt `2:2127`) — Resident My PG & Profile
- **Canonical Design Tokens (Extracted & Verified):**
  - [`docs/designs/stitch_export/staylynf_design_system.md`](./designs/stitch_export/staylynf_design_system.md) — Complete YAML tokens for Colors, Typography (`Plus Jakarta Sans` + `Inter` with `tnum`), Spacing (`4/8/12/16/24/32dp`, `48dp` min touch target), Radii (`8/12/16/24/full`), Elevation, Motion (`120ms`/`240ms`/`160ms`), and Voice rules.
  - Visual reference sheets in [`docs/Style/`](./Style/): `Design Overview.png`, `Design Colors.png`, `Design Typography Name.png`, `Design Spacing.png`, `Design Border Radius.png`, `Design Components.png`, `stitch_staylynf_co_living_ui.zip`.

---

## 3. Locked Architectural Decisions
| Area | Decision |
| :--- | :--- |
| **Client Stack** | Native Android — Kotlin, Jetpack Compose (Material 3), Room (SSOT), Hilt DI, Retrofit + OkHttp + Kotlinx Serialization, WorkManager, Coil 3, Paging 3 |
| **App Packaging** | **Two separate apps** (`:app-owner` + `:app-tenant`) in one multi-module Gradle monorepo sharing `:core:*` and `:feature:*` modules |
| **Backend Stack** | **₹0/month Serverless:** Cloudflare Workers (TypeScript + Hono) + Cloudflare D1 (SQLite + Drizzle ORM) + Cloudflare R2 (KYC/receipt/complaint photos via pre-signed URLs) + Firebase Auth (JWT verified via JWKS) + FCM HTTP v1 + Crashlytics |
| **Offline-First Strategy** | Room DB is Single Source of Truth (UI observes Room `Flow`s). All writes go to Room + `sync_outbox` with `client_mutation_id` idempotency keys drained by WorkManager |
| **CI/CD & DevOps** | GitHub Actions (PR Jira-ticket-key validation, `ktlint`, `detekt`, unit tests, dual-app builds) + Jira Cloud Free (`PG` project) + Local Dockerized `Jenkinsfile` (for CV proof) |
| **Play Store Privacy** | Both apps launch **100% free** (no paid IAPs on Personal Play Console account) so home address stays private. Both require 12 testers × 14 consecutive days closed testing |

---

## 4. Extensibility & Edge Cases Backlog (Keep Architecture Decoupled!)
> **CRITICAL ENGINEERING RULE:** Keep v1.0 UI simple and fast to ship, **but** design our D1 + Room schema and domain models so these real-world PG features plug in cleanly later with **zero breaking schema rewrites**:

1. **Flexible Floors & Wings (`floors` table):** Never hardcode integer floor numbers (`1, 2, 3`). Support dynamic floor creation, custom labels (`Ground Floor`, `1st Floor`, `Terrace`, `Wing A - Floor 2`), ordering (`sort_order`), and bulk room generation per floor.
2. **Configurable Room Types & Facilities (`room_types` + `amenities`):** Owners should be able to define room types based on **facilities** (`AC`, `Attached Bath`, `Balcony`, `Geyser`, `Study Table`, `Cupboard`), **bed capacity** (`1/2/3/4+ sharing`), and **default price**, while allowing **per-room or per-bed rent overrides** (e.g., corner bed or window bed priced differently).
   - *v1.0 UX:* Keep it simple with "+ Add Floor", "+ Add Room" (pick quick Room Type preset like *AC 2-Sharing* or custom rent/beds).
   - *Future v1.1+ UX:* Full "Manage Floors & Room Types" builder + facility filter chips — powered by the exact same normalized tables!
3. **Flexible Billing Cycles:** Default to 1st-of-month calendar billing in v1.0, but store `billing_cycle_type` (`CALENDAR_MONTH` vs. `JOIN_DATE_ANNIVERSARY`) on `properties`/`tenancies` so anniversary billing works later without migration pain.
4. **Electricity Modes per Room:** Store `electricity_billing_mode` (`SUB_METER`, `FIXED_MONTHLY`, `INCLUDED_IN_RENT`) on each room so PGs with mixed AC/non-AC rules work cleanly.
5. **Mid-Month Bed Transfer:** Model `tenancies` with `bed_id` + effective dates (or a future `bed_transfer_history` table) so moving a tenant from Room 101 → Room 204 mid-month preserves historical invoices and electricity splits.
6. **Custom Recurring & One-Time Add-Ons:** Store invoice line items (`invoice_items` table: `RENT`, `ELECTRICITY`, `FOOD`, `LAUNDRY`, `PARKING`, `LATE_FEE`, `CUSTOM`) instead of hardcoding fixed columns only — allows any PG to add custom charges effortlessly.

---

## 5. Documentation Index
- [`docs/CONTEXT.md`](./CONTEXT.md) — Living tracker, design references, edge cases, phase checklists, iteration log
- [`docs/SETUP.md`](./SETUP.md) — Multi-device developer setup, personal Git isolation, secrets & build guide
- [`docs/ARCHITECTURE.md`](./ARCHITECTURE.md) — Module graph, naming conventions, decoupled DB schema, offline sync spec, performance rules, CI/CD spec
- [`docs/UI_DESIGN_SPEC.md`](./UI_DESIGN_SPEC.md) — Complete Stitch screen inventory & UX flows for both apps
- [`docs/designs/stitch_export/staylynf_design_system.md`](./designs/stitch_export/staylynf_design_system.md) — Canonical design system tokens
- [`docs/E2E_BUG_REPORT.md`](./E2E_BUG_REPORT.md) — Live MobileCraft E2E audit & bug fixes (`PG-25`–`PG-27`)
- [`docs/PLAY_STORE_RELEASE_CHECKLIST.md`](./PLAY_STORE_RELEASE_CHECKLIST.md) — Keystore, Firebase release SHA, `.aab` signing, Data Safety, and 12-tester × 14-day Play Store launch guide

---

## 6. Current Status & Roadmap
- **Active Phase:** `Phase 5 Complete — Ready for Play Store Closed Testing`
- **Live Cloud Infrastructure:**
  - **Firebase Project:** `staylynf` (both `app-owner/google-services.json` and `app-tenant/google-services.json` installed & gitignored; Google Sign-In & Phone OTP enabled)
  - **Cloudflare Worker API:** `https://staylynf-api.staylynf-api.workers.dev` (APAC D1 database `staylynf-db`, 14 tables migrated, ₹0/mo free tier, live verified cross-app)
- **Next Immediate Step:** Generate production upload keystore (`docs/PLAY_STORE_RELEASE_CHECKLIST.md`), register release SHA-1/SHA-256 in Firebase, build signed `.aab`s, and upload to Google Play Closed Testing (12 testers × 14 days).

| Phase | Milestone | Status |
| :--- | :--- | :--- |
| **Phase 0A** | Project init + Docs (`CONTEXT.md`, `ARCHITECTURE.md`, `UI_DESIGN_SPEC.md`) | **Done** |
| **Phase 0B** | UI Design in Google Stitch + Figma Dev link + Design System tokens saved | **Done** |
| **Phase 0C** | Multi-module monorepo refactor (`:app-owner`, `:app-tenant`, `:core:*`), `:core:designsystem`, GitHub + Jira CI PR gate | **Done** |
| **Phase 1** | Cloudflare Workers + D1 (decoupled schema) + R2 + Firebase Auth/FCM Backend (`backend/`) | **Done** *(Deployed live!)* |
| **Phase 2** | Shared Core Modules (`model`, `database`, `network`, `sync`, `auth`, `pdf`) + App Containers | **Done** |
| **Phase 3** | *StayLynf Manager* (`:app-owner`) full Figma UI implementation (all 15 frames) | **Done** |
| **Phase 3.6** | *StayLynf Manager* (`:app-owner`) Production Integration (Live Firebase Auth, Zero Fake Data, Real Camera/KYC, Full Cloud Sync) | **Done** |
| **Phase 4** | *StayLynf Resident* (`:app-tenant`) full feature implementation (all 6 frames, Room SSOT, Live API, UPI Pay, PDF, Camera) | **Done** |
| **Phase 5** | R8 Release Minification/Shrinking, Dockerized `Jenkinsfile`, Live Cross-App E2E Verification, Play Store Release Checklist | **Done** |

---

## 7. Active Phase Checklist (`Phase 4` — Completed!)
- [x] **4.1 — Resident Join PG & 4-Tab Nav Shell (`1:1744`):** Added Compose Navigation, Lifecycle & conditional `google-services` plugin to `:app-tenant`, built `TenantSyncRepository` (live `POST /api/v1/tenancies/join`, `GET /api/v1/tenancies/my-invoices`, offline UPI proof & complaint outbox mutations, Room wipe on logout), Figma `1:1744` `ResidentJoinPgScreen` + `ResidentJoinViewModel` with real Google Sign-In, 6-digit invite code boxes, Loading/Error+Retry states, and 4-tab `TenantNavHost` (`BUILD SUCCESSFUL in 5s`).
- [x] **4.2 — Resident Home, Bills & Pay via UPI (`1:1797`, `1:1888`, `1:1977`):** Built `ResidentHomeViewModel` (100% Room SSOT + live `/api/v1/tenancies/my-invoices` sync + Loading/Error+Retry), `ResidentHomeScreen`, `ResidentBillsScreen` (itemized rent/electricity + offline A4 PDF receipt share via `FileProvider`), and `PayRentUpiBottomSheet` (real `upi://pay` deep link + UTR & Camera/Gallery screenshot proof) (`BUILD SUCCESSFUL in 2s`).
- [x] **4.3 — Maintenance Issues & My PG / Move-Out Estimator (`1:1530`, `1:1618`):** Built `ResidentIssuesScreen` (raise ticket with real Camera/Gallery photo capture + 3-step live timeline) and `ResidentMyPgScreen` (1-tap Wi-Fi copy, House Rules, live Move-Out Deposit Refund Estimator via `BillingCalculator`, real Sign Out clearing Room DB) (`BUILD SUCCESSFUL in 4s`).

*(Phase 3.6 completed: 3.6A Live Cloudflare Worker + APAC D1 `PG-17`, 3.6B Real Firebase Phone OTP + Credential Manager Google Sign-In + Session Persistence `PG-18`, 3.6C+D Zero Hardcoded Data + Full Room SSOT + Bidirectional `OwnerSyncRepository` `PG-19`.)*

*(Phase 3 completed: 3.1 Login & Property Setup `1:3`/`1:58`, 3.2 Owner & Warden Dashboards `1:133`/`1:283`, 3.3 Rooms/Beds & Tenant Invite `1:430`/`1:567`/`1:679`/`1:770`, 3.4 Rent Ledger/Split Payments/Electricity/Exit `1:817`/`1:965`/`1:1058`/`1:1133`/`1:1225`, 3.5 Issues & Notices + Staff RBAC & Sync Settings `1:1311`/`1:1433`.)*

---

## 8. Iteration Log
- **2026-12-27 (Iteration 0):** Android Studio project initialized at `Staylynf/` (`com.nuvi.staylynf`). Created persistent documentation backbone (`CONTEXT.md`, `ARCHITECTURE.md`, `UI_DESIGN_SPEC.md`).
- **2026-12-27 (Iteration 1):** Phase 0B completed. Saved Figma Dev link (`QPtsWEziporiYtx1JHOZaB`), extracted Stitch Design System (`staylynf_design_system.md` + `docs/Style/*.png`). Added decoupled extensibility requirements (dynamic floors/wings, configurable room types & facilities, flexible invoice line items, billing cycles, bed transfers) and Phase 0C execution checklist.
- **2026-12-27 (Iteration 2):** Step 0C.2 completed. Refactored project into 10-module monorepo (`:app-owner`, `:app-tenant`, `:core:{common,model,designsystem,auth,database,network,sync,pdf}`). Verified both debug APKs and all core modules compile cleanly (`BUILD SUCCESSFUL in 18s`). Note: Gradle builds use Android Studio JBR at `/Applications/Android Studio.app/Contents/jbr/Contents/Home`.
- **2026-12-27 (Iteration 3):** Step 0C.3 completed. Built `:core:designsystem` 1:1 from `staylynf_design_system.md` (bundled `Plus Jakarta Sans` + `Inter` TTFs, `StayLynfTheme`, semantic colors, `tnum` numeric styles, and 7 reusable Compose component files with previews). Wired `StayLynfTheme` into `OwnerMainActivity` and `TenantMainActivity` and verified both APKs (`BUILD SUCCESSFUL in 24s`).
- **2026-12-27 (Iteration 4):** Step 0C.4 implemented. Isolated personal Git identity (`harsh-lade23`, `~/.git-credentials-staylynf`, zero global config changes), hardened `.gitignore`, added `docs/SETUP.md`, pushed initial `main` commit (`c17594e`), and created PR branch `chore/PG-1-add-ci-pr-gate` with `.github/workflows/pr-check.yml` and `.github/pull_request_template.md`.
- **2026-12-27 (Iteration 5):** PR #1 merged to `main` (`db241b4`). Started Phase 1 on branch `feat/PG-2-backend-bootstrap`: scaffolded `backend/` (Cloudflare Workers + Hono + TypeScript + Drizzle/Wrangler config + `/api/v1/health` + Vitest tests) and added `Backend Typecheck & Test` to GitHub Actions PR gate.
- **2026-12-27 (Iteration 6):** PR #2 merged to `main` (`1daebf3`). Completed Step 1.2 on `feat/PG-3-d1-schema-migrations`: built 14-table decoupled Drizzle D1 schema (`backend/src/db/schema.ts`), generated & SQLite-verified initial SQL migration (`backend/drizzle/`), and added monorepo path-filtering to `.github/workflows/pr-check.yml` so backend PRs skip Android Gradle builds.
- **2026-12-27 (Iteration 7):** Completed Step 1.3 on `feat/PG-4-auth-rbac-middleware`: added `jose` Web Crypto RS256 Firebase JWKS auth middleware (`auth.ts`), multi-tenant property RBAC & Warden permission guard (`rbac.ts`), `/api/v1/auth/me`, and RBAC security tests (`7/7` passing in 7ms).
- **2026-12-27 (Iteration 8):** PR #4 merged (`cffc890`). Completed Step 1.4A on `feat/PG-5-property-room-tenant-apis`: built Properties, Dynamic Floors, Room Types, Rooms/Beds (auto-bed generation + rent override priority), and Tenant Onboarding + 6-digit Invite Code Join APIs (`properties.ts`, `rooms.ts`, `tenancies.ts`). Verified `tsc --noEmit` & `7/7` tests.
- **2026-12-27 (Iteration 9):** Completed Step 1.4B on `feat/PG-6-billing-ledger-ops-apis`: built pure financial math engine (`domain/billing.ts` + 5 unit tests), idempotent split-payment & invoice/electricity/exit APIs (`routes/billing.ts`), and complaints/notices/staff RBAC APIs (`routes/operations.ts`). Verified `12/12` tests passing in 9ms.
- **2026-12-27 (Iteration 10):** Completed Step 1.4C (Phase 1 finished!) on `feat/PG-7-media-r2-fcm-push`: added RBAC-protected private Cloudflare R2 media upload/streaming (`routes/media.ts` — Owner-only KYC guard), edge-native FCM HTTP v1 push sender (`services/fcm.ts`), and `POST /api/v1/auth/fcm-token`. Ready for Phase 2 (Android Core Modules).
- **2026-12-27 (Iteration 11):** Phase 1 merged cleanly to `main` (`3049335`). Completed Step 2.1 on `feat/PG-8-core-domain-models`: built pure JVM `:core:model` domain models, `resolveEffectiveRent`, and 1:1 offline `BillingCalculator` + JUnit tests (`BUILD SUCCESSFUL in 5s`). Added `:core:model:test` to CI.
- **2026-12-27 (Iteration 12):** Completed Step 2.2 on `feat/PG-9-room-offline-database`: implemented Room SSOT database (`13` entities including `sync_outbox`), reactive `Flow` DAOs, atomic offline payment `@Transaction`, domain mappers, and exported Room schema `v1.json`. Added `android.disallowKotlinSourceSets=false` for AGP 9.5.3 + KSP compatibility (`BUILD SUCCESSFUL in 8s`).
- **2026-12-27 (Iteration 13):** Completed Step 2.3 on `feat/PG-10-network-and-sync-engine`: built `:core:network` (Retrofit + OkHttp + Kotlinx Serialization + `AuthInterceptor` + idempotent replay endpoints) and `:core:sync` (`OutboxSyncEngine`, `OutboxSyncWorker`, `WorkManagerSyncCoordinator`). Verified `BUILD SUCCESSFUL in 4s`.
- **2026-12-27 (Iteration 14):** Completed Step 2.4 (Phase 2 finished!) on `feat/PG-11-pdf-receipts-and-di`: built offline A4 `StayLynfPdfGenerator` (Rent Receipts & Exit Settlements), wired `OwnerApplication` & `TenantApplication` dependency containers + `FileProvider` for 1-tap WhatsApp PDF sharing. Verified full monorepo build (`BUILD SUCCESSFUL in 13s`). Ready for Phase 3 (Figma-matched StayLynf Manager UI).
- **2026-12-27 (Iteration 15):** Completed Step 3.1 on `feat/PG-12-owner-nav-auth-onboarding`: inspected Figma frames `1:3` & `1:58` via Figma MCP, built `ManagerLoginScreen`, `PropertySetupScreen` + `PropertySetupViewModel` (persists PG + starter Floor/RoomTypes to Room offline DB), native VectorDrawables (`ic_staylynf_logo`, `ic_google_g`), and `OwnerNavHost` 4-tab shell (`BUILD SUCCESSFUL`).
- **2026-12-27 (Iteration 16):** Completed Step 3.2 on `feat/PG-13-owner-warden-dashboards`: inspected Figma frames `1:133` & `1:283`, implemented role-aware `OwnerDashboardScreen` & `OwnerDashboardViewModel` wired into `OwnerNavHost` Home tab (`BUILD SUCCESSFUL in 3s`, zero warnings).
- **2026-12-27 (Iteration 17):** Completed Step 3.3 on `feat/PG-14-rooms-beds-tenant-onboarding`: inspected Figma frames `1:430`, `1:567`, `1:679`, `1:770`, implemented `RoomsScreen`, `RoomDetailScreen`, `AddTenantScreen` + Invite Code WhatsApp/Copy sheet, and `RoomsViewModel` wired into `OwnerNavHost` (`BUILD SUCCESSFUL in 2s`).
- **2026-12-27 (Iteration 18):** Completed Step 3.4 on `feat/PG-15-rent-ledger-electricity-exit`: inspected Figma frames `1:817`, `1:965`, `1:1058`, `1:1133`, `1:1225`, implemented `RentLedgerScreen`, `InvoiceDetailScreen` + offline `RecordPaymentSheet`, `ElectricityBillingScreen`, `ExitSettlementScreen`, and `PdfShareHelper` (`BUILD SUCCESSFUL in 4s`, zero warnings).
- **2026-12-28 (Iteration 19):** Completed Step 3.5 (**Phase 3 — StayLynf Manager `:app-owner` 100% Complete!**) on `feat/PG-16-issues-notices-staff-settings`: inspected Figma frames `1:1311` & `1:1433`, implemented `IssuesAndNoticesScreen` (Open/In Progress/Resolved complaint workflow + Broadcast Notices composer) and `StaffSettingsScreen` (Warden RBAC permission toggles, Property & Rules summary, live Offline Sync Queue inspector wired to `SyncOutboxDao` + WorkManager), and wired both into `OwnerNavHost` (`BUILD SUCCESSFUL in 1s`, zero warnings). Ready for Phase 4 (`:app-tenant`).
- **2026-12-28 (Iteration 20):** Completed Step 3.6A (`feat/PG-17-cloudflare-live-deploy`): pivoted to making `:app-owner` 100% production-real before Phase 4. Connected Firebase project `staylynf`, created APAC Cloudflare D1 database `staylynf-db`, ran 14-table SQL migration remotely, made R2 optional for ₹0/no-card deploy, deployed `https://staylynf-api.staylynf-api.workers.dev` live (21ms startup), and updated Android app API base URLs.
- **2026-12-28 (Iteration 21):** Completed Step 3.6B (`feat/PG-18-firebase-auth-and-session`): verified live Cloudflare Worker TLS (`200 OK` on `/health`, `401` on `/auth/me`), built `StayLynfAuthManager` (Firebase Phone OTP + AndroidX Credential Manager Google Sign-In + live RS256 Bearer JWT), `ManagerAuthViewModel` (60s resend timer + `/api/v1/auth/me` + `/api/v1/properties` bootstrap), inline 6-digit OTP UI in `ManagerLoginScreen`, persistent login across app restarts, and real Sign Out (`BUILD SUCCESSFUL in 5s`).
- **2026-12-28 (Iteration 22):** Completed Steps 3.6C & 3.6D (**Phase 3.6 — Production-Real `:app-owner` 100% Complete!**) on `feat/PG-19-room-ssot-and-cloud-sync`: built `OwnerSyncRepository` for bidirectional Room ↔ Cloudflare D1 sync (pull properties/floors/rooms/beds/invoices + push/outbox every mutation), removed ALL hardcoded/sample data from Dashboard, Rooms, Rent Ledger, Issues & Notices, and Staff Settings, added clean empty states across every screen, and verified full build (`BUILD SUCCESSFUL in 8s`, zero warnings). Ready for Phase 4 (`:app-tenant`).
- **2026-12-28 (Iteration 23):** Completed `PG-20` (`feat/PG-20-owner-hardening-camera-states`): fixed Logout to wipe local Room tables (`database.clearAllTables()`) and Login bootstrap to clear stale cache + surface real server/network errors with Retry; added shared `StayLynfLoadingBanner`, `StayLynfErrorBanner`, and privacy-first `rememberStayLynfPhotoCapture` (`TakePicture` via `FileProvider` + `PickVisualMedia` + downsampled `CapturedPhotoThumbnail`); wired real Camera/Gallery KYC capture in `AddTenantScreen` and Sub-Meter photo capture in `ElectricityBillingScreen`; removed all remaining hardcoded data from `ElectricityBillingScreen` & `ExitSettlementScreen` (`BUILD SUCCESSFUL in 7s`).
- **2026-12-28 (Iteration 24):** Completed Phase 4.1 (`feat/PG-21-tenant-auth-join-nav`): inspected Figma `1:1744`, wired `StayLynfAuthManager` + `TenantSyncRepository` + conditional `google-services` plugin into `:app-tenant`, implemented privacy-first `ResidentJoinPgScreen` (Google Sign-In + 6-digit invite code boxes + Loading/Error+Retry) and 4-tab `TenantNavHost` (`BUILD SUCCESSFUL in 5s`).
- **2026-12-28 (Iteration 25):** Completed Phase 4.2 (`feat/PG-22-tenant-home-bills-upi`): inspected Figma `1:1797`, `1:1888`, `1:1977`, built `ResidentHomeViewModel`, `ResidentHomeScreen`, `ResidentBillsScreen` (offline A4 PDF share), and `PayRentUpiBottomSheet` (real `upi://pay` deep link + UTR + Camera/Gallery screenshot proof) with zero hardcoded data (`BUILD SUCCESSFUL in 2s`).
- **2026-12-28 (Iteration 26):** Completed Phase 4.3 (**Phase 4 — StayLynf Resident `:app-tenant` 100% Complete!**) on `feat/PG-23-tenant-issues-mypg`: built `ResidentIssuesScreen` (raise issue with real Camera/Gallery capture + 3-step live timeline) and `ResidentMyPgScreen` (1-tap Wi-Fi copy, House Rules, live Move-Out Deposit Refund Estimator via `BillingCalculator`, real Sign Out clearing Room DB). Verified full monorepo (`:app-owner` + `:app-tenant` + `:core:model:test` `BUILD SUCCESSFUL in 4s`) + backend (`tsc` + `12/12` Vitest tests).
- **2026-12-28 (Iteration 27):** Completed deep overnight audit & bugfixes (`fix/PG-24-audit-api-contracts-and-pdf-fixes`): fixed 5 critical production bugs — (1) `createProperty` now pulls canonical server-seeded Floor IDs from D1 so `addRoom` never 404s, (2) `verifyTenantUpiPayment` fixed to `POST` with `{"action":"APPROVE"|"REJECT"}`, (3) `ElectricityBillingScreen` outbox fixed to `POST /rooms/:roomId/meter-readings` with `occupantDays`, (4) `TenantSyncRepository.submitUpiPaymentProof` fixed to tenant-scoped `POST /tenancies/my-invoices/:invoiceId/upi-proof`, (5) removed final hardcoded `"GreenView Residency"` / `"27 Dec 2026"` strings from owner PDF receipts (`BUILD SUCCESSFUL in 3s`).
- **2026-12-28 (Iteration 28):** Ran full authenticated E2E MobileCraft test on Pixel 10a (`emulator-5554`), logged 26 issues in `docs/E2E_BUG_REPORT.md`, and fixed all 24 code-level bugs across `PG-25` (canonical client UUIDs & invite code across D1/Room, live Cloudflare Worker redeploy, `GetSignInWithGoogleOption` fallback, clean Firebase error mapping, Logout unsynced-data confirmation guard) and `PG-26` (KYC photo persistence, Exit Settlement outbox sync + `tenancyId` routing, real electricity `daysStayed` + local invoice updates, full Tenancies/Complaints/Notices/`my-stay` pulls, real PG Profile/Billing editors + CSV export + Warden invite, month switcher, real bed due balances, `AddRoom` validation, Invite Sheet `Done` button, Indian currency formatting). Verified `BUILD SUCCESSFUL in 5s` + `12/12` backend tests.
- **2026-12-29 (Iteration 29 — Cross-App E2E & Phase 5 Complete):** Ran live Manager ↔ Resident cross-app E2E test on `emulator-5554` (`PG-27`), fixed ISO-8601 timestamp deserialization (`EpochMillisSerializer`), Resident complaint endpoint (`/api/v1/tenancies/my-complaints`), duplicate `Base Rent` line item cleanup, and `tenantName`/`roomNumber` enrichment; verified live UPI proof → Owner approval → Resident Paid and Resident complaint → Owner Resolved (`0` crashes). Completed Phase 5 (`PG-28`): enabled R8 minification & resource shrinking with verified `proguard-rules.pro` + env-var release signing for both apps, added Dockerized `Jenkinsfile` + `ci/Dockerfile.android`, and wrote `docs/PLAY_STORE_RELEASE_CHECKLIST.md`.
