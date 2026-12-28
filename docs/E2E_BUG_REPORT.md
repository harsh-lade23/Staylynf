# StayLynf — E2E Testing Bug, Mistake & Flow-Gap Report

**Date:** 2026-12-28  
**Test Environment:** Pixel 10a Android Emulator (`emulator-5554`, `sdk_gphone16k_arm64`) via **MobileCraft MCP** + Full Code/API Contract E2E Audit  
**Builds Tested:** `com.nuvi.staylynf.owner` (`app-owner-debug.apk`) & `com.nuvi.staylynf.tenant` (`app-tenant-debug.apk`) against live Cloudflare Worker (`https://staylynf-api.staylynf-api.workers.dev`)  
**Crash Check (`android_crashes`):** **0 crashes / 0 ANRs** in both StayLynf apps.  
**Status:** **24 of 26 bugs FIXED & verified** across `PG-25` (live Cloudflare Worker redeployed) and `PG-26` (`BUILD SUCCESSFUL in 5s`). Remaining 2 items are Firebase Console actions (`BUG-01` Enable Phone Auth + `BUG-05` drop `app-tenant/google-services.json`).

---

## Executive Summary

| Severity | Count | Description |
| :--- | :---: | :--- |
| **P0 — Blocker / Data Corruption** | **6** | Blocks login/Play reviewers or causes guaranteed cloud sync 404 / silent data loss |
| **P1 — Broken Feature / Missing Sync** | **10** | Wrong status badge, silent fake room fallback, discarded KYC, missing sync, or stubbed settings |
| **P2 — UX / Flow Gap / Edge Case** | **10** | Misleading offline pill, missing formatting commas, dead buttons, or navigation mismatches |
| **Total Issues Logged** | **26** | Verified live via MobileCraft on Pixel 10a + full code/API audit |

---

## P0 — Blockers & Critical Sync Mismatches (Fix First)

### BUG-01: Phone OTP Sign-In Fails — Provider Disabled in Firebase Console
- **Where:** Live MobileCraft test on `ManagerLoginScreen` (`9876543210` → `Send OTP`)
- **Observed:** Firebase immediately returns: *"This operation is not allowed. This may be because the given sign-in provider is disabled for this Firebase project. Enable it in the Firebase console, under the Sign-in method tab of the Auth section."*
- **Impact:** Phone OTP login is 100% broken even for Firebase Test Phone Numbers.
- **How to Fix:** Enable **Phone** sign-in provider in Firebase Console (`staylynf` project) and add test phone number `+91 9876543210` → `123456`.

### BUG-02: Google Sign-In Fails on Fresh Emulators / Devices Without a Signed-In Google Account (Play Store Review Blocker)
- **Where:** `core/auth/StayLynfAuthManager.kt` (`signInWithGoogle`) — observed live on Pixel 10a emulator (`emulator-5554`).
- **Observed:** Tapping **Continue with Google** throws `NoCredentialException` → *"No Google account found on this device. Add one in Android Settings."*
- **Why:** `StayLynfAuthManager` only uses `GetGoogleIdOption` (which requires an already-signed-in Google account on the device) and has no fallback to `GetSignInWithGoogleOption` (which lets the user sign in / add a Google account in-flow). Also, Play Store reviewers test on fresh emulators without Google accounts or SIMs.
- **How to Fix:** Fall back to `GetSignInWithGoogleOption` on `NoCredentialException`, AND ensure Firebase Phone Test Number works so Play Console review instructions have a guaranteed login path.

### BUG-03: 6-Digit Tenant Invite Code Mismatch Between UI, Room DB, and Cloudflare D1
- **Where:** `app-owner/.../rooms/RoomsViewModel.kt` (`onboardTenant`), `app-owner/.../data/OwnerSyncRepository.kt` (`onboardTenant`), and `backend/src/routes/tenancies.ts` (`POST /properties/:propertyId/tenancies`).
- **Observed:** Three **different** random 6-digit invite codes are generated independently:
  1. `RoomsViewModel.onboardTenant()` generates random code #1 and returns it to `AddTenantScreen` (shown to the owner to share on WhatsApp).
  2. `OwnerSyncRepository.onboardTenant()` generates random code #2 and stores it in local Room `TenancyEntity`.
  3. Cloudflare Worker `POST /tenancies` generates random code #3 and stores it in D1.
- **Impact:** When a tenant enters the code shared by the owner into *StayLynf Resident*, Cloudflare D1 returns **`404 Invalid or expired invite code`** every single time!
- **How to Fix:** Accept optional client-generated `inviteCode` (and `id`) in `backend/src/routes/tenancies.ts`, OR execute `POST /tenancies` online first and display the exact returned code (using one single generated code across ViewModel, Room, and Backend).

### BUG-04: Local Room UUIDs vs. Server-Generated D1 UUIDs Cause Downstream 404 Sync Failures
- **Where:** `OwnerSyncRepository.kt` (`addRoom`, `onboardTenant`) vs. `backend/src/routes/rooms.ts`, `tenancies.ts`, `billing.ts`.
- **Observed:** When `addRoom` creates a room + beds in Room DB with local UUIDs, the outbox replays `POST /rooms`, which generates **brand-new server UUIDs** for `roomId` and `beds[]`. Then when the owner onboards a tenant into the local `bedId`, the outbox sends `POST /tenancies` with the local `bedId` → D1 returns **`404 Bed not found`**. Same issue happens for `invoiceId` when recording a payment against a locally generated invoice!
- **How to Fix:** Support client-supplied UUIDs (`id`, `beds: [{id, bedLabel}]`, `tenancyId`, `invoiceId`) in backend create schemas (standard offline-first UUID pattern), OR perform online-first creation when connected and store canonical server IDs in Room.

### BUG-05: Missing `google-services.json` in `:app-tenant` Blocks Resident Auth
- **Where:** `Staylynf/app-tenant/google-services.json` (intentionally skipped overnight; verified live on Pixel 10a emulator → cleanly shows `"Firebase is not configured."`).
- **How to Fix:** Register `com.nuvi.staylynf.tenant` in Firebase Console (`staylynf` project) with debug SHA-1/SHA-256 and place `google-services.json` in `app-tenant/`.

---

## P1 — Broken Features, Discarded Data & Missing Sync

### BUG-06: Captured Tenant KYC Photo Is Discarded on Save
- **Where:** `app-owner/.../rooms/AddTenantScreen.kt` & `OwnerNavHost.kt` & `RoomsViewModel.kt`.
- **Observed:** `AddTenantScreen` captures/picks `kycPhotoUri` and displays the preview thumbnail, **but `onSaveTenant(...)` does not pass `kycPhotoUri`**, so it is never saved into `TenancyEntity.kycR2Key` or uploaded.
- **How to Fix:** Pass `kycPhotoUri?.toString()` through `onSaveTenant` → `RoomsViewModel` → `OwnerSyncRepository` → `TenancyEntity.kycR2Key`.

### BUG-07: Exit Settlement Does Not Sync to Cloudflare D1 & Matches Tenant by Name
- **Where:** `app-owner/.../ledger/ExitSettlementScreen.kt` & `OwnerNavHost.kt`.
- **Observed:**
  1. `"Finalize & Vacate"` updates local Room `TenancyEntity` and `BedEntity`, **but never enqueues `POST /api/v1/properties/:propertyId/tenancies/:tenancyId/settle-exit`** into `sync_outbox`.
  2. Navigation route passes raw `tenantName` and `roomAndBed` (not URL-encoded; breaks if names have special characters or if two tenants share the same name) instead of `tenancyId`.
- **How to Fix:** Pass `tenancyId` in the nav route, load the exact tenancy + pending dues from Room, and enqueue `settle-exit` in `sync_outbox`.

### BUG-08: Electricity Reading Doesn't Update Local Invoices & Hardcodes `daysStayed = 30`
- **Where:** `app-owner/.../ledger/ElectricityBillingScreen.kt`.
- **Observed:**
  1. Saving a sub-meter reading inserts `MeterReadingEntity` and enqueues outbox, **but never adds the `ELECTRICITY` `InvoiceItemEntity` or updates `InvoiceEntity.totalAmount`** locally — so Rent Ledger doesn't show the electricity charge until the next cloud pull.
  2. Every active occupant is hardcoded to `daysStayed = 30` instead of calculating actual days stayed in the billing month from `tenancy.moveInDate`.
- **How to Fix:** Compute real days stayed from `moveInDate` vs current month, and upsert `InvoiceItemEntity` + recalculate `InvoiceEntity` locally in Room inside the same save action.

### BUG-09: `OwnerSyncRepository.pullAllForActiveProperty()` Never Pulls Tenancies, Complaints, or Notices
- **Where:** `app-owner/.../data/OwnerSyncRepository.kt`.
- **Observed:** Only pulls `properties`, `floors`, `rooms/beds`, and `invoices`. Never calls `GET /tenancies`, `GET /complaints`, or `GET /notices`.
- **Impact:** Logging in on a second device (or after reinstalling/clearing cache) will show empty Complaints, empty Notices, and missing tenant phone/deposit/move-in details!
- **How to Fix:** Add `getTenancies`, `getComplaints`, and `getNotices` to `StayLynfApiService` and pull them in `pullAllForActiveProperty()`.

### BUG-10: `TenantSyncRepository` Never Pulls `my-stay`, Complaints, or Notices
- **Where:** `app-tenant/.../data/TenantSyncRepository.kt`.
- **Observed:** Only pulls `GET /api/v1/tenancies/my-invoices`. Never calls `GET /api/v1/tenancies/my-stay` (so updated Wi-Fi password, house rules, or owner UPI ID never sync to the resident!) and never pulls resident `complaints` or `notices`.
- **How to Fix:** Add `getMyStay()`, `getMyComplaints()`, and `getMyNotices()` endpoints in `StayLynfApiService` and pull them in `TenantSyncRepository.pullResidentData()`.

### BUG-11: Settings Actions in `StaffSettingsScreen` Are Snackbar Stubs
- **Where:** `app-owner/.../operations/StaffSettingsScreen.kt` (lines 277, 284, 291, 335).
- **Observed:** Four visible actions only display a Snackbar and perform **no real operation**:
  - **PG Profile & UPI ID** → just shows `"PG Profile: ..."` (no edit dialog / `PATCH /properties/:id`).
  - **Default Electricity Rate & Billing Day** → just shows `"Billing: ..."` (no edit dialog).
  - **Export Monthly Ledger (CSV)** → claims `"Monthly CSV export generated"` without actually generating or sharing a CSV file!
  - **+ Invite Warden → Send Invite** → claims `"Warden RBAC invite queued"` without writing to Room or enqueuing `POST /properties/:id/staff`!
- **How to Fix:** Implement real edit dialogs (`PATCH /properties/:id`), real CSV export via `FileProvider`, and real `POST /properties/:id/staff` invite flow (with staff list pulled from Room/API).

### BUG-12: `AddRoom` New Floors Are Never Synced to Cloudflare D1
- **Where:** `app-owner/.../data/OwnerSyncRepository.kt` (`addRoom`).
- **Observed:** If the owner types a new floor name (e.g., `"Floor 2"`), `addRoom` creates a local `FloorEntity` in Room, **but does NOT enqueue `POST /api/v1/properties/:propertyId/floors`** before enqueuing `POST /rooms`.
- **Impact:** `POST /rooms` on `"Floor 2"` will fail with `404 Floor not found in this property` in Cloudflare D1!
- **How to Fix:** Enqueue `POST /api/v1/properties/:propertyId/floors` (with client UUID) in `sync_outbox` before enqueuing `POST /rooms`.

---

## P2 — UX Mistakes, Visual Polish & Flow Gaps

### BUG-13: Raw Developer Firebase Console Message Leaked to End Users
- **Where:** `core/auth/StayLynfAuthManager.kt` (`mapFirebaseError`) — observed live on Pixel 10a emulator.
- **Observed:** Displays `"Enable it in the Firebase console, under the Sign-in method tab of the Auth section."` directly to end users.
- **How to Fix:** Map `FirebaseAuthException` error codes (`ERROR_OPERATION_NOT_ALLOWED`, `ERROR_INVALID_PHONE_NUMBER`, etc.) to clean, non-technical user messages.

### BUG-14: Validation Error Appears Below `"Send OTP"` Button Instead of Under Phone Input
- **Where:** `app-owner/.../auth/ManagerLoginScreen.kt` — observed live on Pixel 10a emulator.
- **Observed:** Clicking `Send OTP` with an empty phone number renders the red error banner *below* the `Send OTP` button instead of directly beneath the mobile number field.
- **How to Fix:** Show field-level validation directly beneath the phone input box; keep the banner below for server/Firebase errors.

### BUG-15: Resident Join Screen Allows Typing 6-Digit Code Before Sign-In With Silently Disabled CTA
- **Where:** `app-tenant/.../join/ResidentJoinPgScreen.kt` — observed live on Pixel 10a emulator.
- **Observed:** A resident can type all 6 digits (`482910`) before signing in with Google, and `Confirm & Join PG` stays silently disabled with no hint explaining *"Please sign in with Google first"*.
- **How to Fix:** Either show a clear helper hint under the disabled button or gate Step 2 visually until Step 1 (Sign-In) is complete.

### BUG-16: Dead `MoreVert` (`⋮`) Button & Missing "Put on Notice" Action on Room Detail
- **Where:** `app-owner/.../rooms/RoomDetailScreen.kt` (line 109).
- **Observed:** Top-right `⋮` menu button has `onClick = {}` (does nothing). Also, there is no UI action to mark an `OCCUPIED` tenant as `ON_NOTICE` (giving notice before exit).
- **How to Fix:** Wire `⋮` dropdown menu (`Edit Room`, `Add Bed`) and add `"Mark On Notice"` option on occupied bed cards.

### BUG-17: Month Switcher Arrows on Rent Ledger Are Non-Functional
- **Where:** `app-owner/.../ledger/RentLedgerScreen.kt` (top bar `< December 2026 >`).
- **Observed:** Left/right month arrows are static icons with no click handlers, so owners cannot browse previous months' rent history.
- **How to Fix:** Make `<` and `>` update `selectedMonthKey` in `RentLedgerViewModel` and re-query Room + pull from API.

### BUG-18: Dashboard Top-Bar PG Name Toggles Debug Warden Preview Mode
- **Where:** `app-owner/.../dashboard/OwnerDashboardScreen.kt` & `OwnerDashboardViewModel.kt`.
- **Observed:** Tapping the PG name dropdown (`onPropertySwitcherClick`) silently flips the UI between `OWNER` and `WARDEN` roles (`toggleRolePreview()`), which is a dev preview shortcut rather than a real multi-PG switcher.
- **How to Fix:** Replace with a real Property Switcher bottom sheet (allowing `+ Add Another PG`) and bind role strictly to `activeProperty.currentUserRole`.

### BUG-19: Property Setup Back Arrow Edge Case & Missing Error/Loading Feedback
- **Where:** `app-owner/.../onboarding/PropertySetupScreen.kt` & `PropertySetupViewModel.kt`.
- **Observed:**
  1. When a newly signed-in user lands on `PropertySetupScreen` (after `LOGIN` was popped off the back stack), tapping the top-left Back arrow pops nothing / leaves the user stranded with no way to Sign Out from Property Setup.
  2. `PropertySetupViewModel` doesn't surface backend creation errors if `createProperty` fails.
- **How to Fix:** Show a `"Sign Out"` action when `PropertySetupScreen` is the root onboarding step, and display `StayLynfLoadingBanner` / `StayLynfErrorBanner` during save.

---

## Live MobileCraft Test Notes (Pixel 10a — `emulator-5554`)
- **Full Authenticated E2E Walkthrough Completed (Google Account: `testingraju33@gmail.com`):**
  - Google Sign-In → Live Cloudflare `/api/v1/auth/me` → Property Setup (`Raju Heights PG`) → Dashboard (`₹0` empty state) → Rooms → Add Room → Room Detail → Add Tenant (`Kiran Patel`, KYC Camera/Gallery dialog verified) → Invite Code Sheet (`SL-181590`, Copy Code verified) → Electricity Readings (`100 kWh → ₹950` live split verified) → Rent Ledger → Invoice Detail → Record Partial Cash Payment (`₹5,000` → `Partial`, `₹4,500` remaining) → Issues tab → Home Dashboard live update (`₹5,000 / ₹9,500`, `52%`, `1/2 Beds`) → Settings → Log Out → Login.
- **Crash Check:** **0 crashes / 0 ANRs** across the entire E2E run.

---

## Additional Bugs Discovered Live During Full Authenticated MobileCraft Run

### BUG-20 (P2 — Flow Gap): `"Save & Add Rooms →"` ("Step 1 of 2") Lands on `Home` Instead of `Rooms`
- **Observed Live:** On `PropertySetupScreen`, the header says `"Step 1 of 2"` and CTA says `"Save & Add Rooms →"`, but after saving `Raju Heights PG` it navigated to the `Home` tab instead of `Rooms`.
- **How to Fix:** Navigate to `MAIN_SHELL` with initial tab = `TAB_ROOMS` (or update button copy to `"Save & Go to Dashboard"`).

### BUG-21 (P1 — Validation Bug): Tapping `"Save Room"` With Empty Room Number Silently Creates `"Room 105"`
- **Observed Live:** Opened `Add New Room`, left `Room Number` blank, tapped `Save Room` → instead of showing a validation error, the app silently created a room named `"Room 105"`! Tapping again with blank input risks a unique-index collision on `(property_id, room_number)`.
- **How to Fix:** Require non-blank room number with an inline error message before allowing `Save Room`.

### BUG-22 (P1 — Data Accuracy Bug): `RoomDetailScreen` Shows `"Paid"` Badge for Unpaid New Tenant
- **Observed Live:** Right after onboarding `Kiran Patel` (`₹9,500/mo`, **₹0 paid**), `RoomDetailScreen` displayed a green **`"Paid"`** pill on Bed A — even though Rent Ledger showed **`₹9,500 Due`**!
- **Why:** `RoomsViewModel` hardcodes `dueAmount = 0.0` on `BedUiItem`, and `RoomDetailScreen` treats `dueAmount == 0.0` as `"Paid"`.
- **How to Fix:** Join/observe current-month `InvoiceEntity` in `RoomsViewModel` so `BedUiItem.dueAmount` reflects real unpaid balance.

### BUG-23 (P1 — Confirmed Live Sync Failure + Misleading Pill): Dashboard Shows `"Offline · 2 pending"` While Online
- **Observed Live:** After adding Room 105, onboarding Kiran Patel, and recording ₹5,000 Cash on a live online emulator, Dashboard showed **`"Offline · 2 pending"`** and Settings showed **`"Sync Status: 2 Updates Pending"`** permanently!
- **Why:** Confirmed `BUG-04` live! `POST /rooms` succeeded with server UUIDs, so `POST /tenancies` & `POST /payments` failed on Cloudflare D1 with `404` (local `bedId`/`invoiceId` didn't exist on server) and got stuck as `FAILED` in `sync_outbox`. Additionally, `OwnerDashboardViewModel` sets `isOnline = pendingSyncCount == 0`, misleadingly labeling failed sync items as `"Offline"` with no tap-to-inspect error details.
- **How to Fix:** Fix `BUG-04` (canonical UUIDs), distinguish `"Offline"` vs `"Sync Error (2)"` using actual `ConnectivityManager` + outbox status, and allow tapping the pill to inspect/retry failed outbox items.

### BUG-24 (P0 — Silent Data Loss): `"Log Out"` Silently Wipes Unsynced Offline Mutations With No Warning
- **Observed Live:** Tapped `Log Out` in Settings while `"2 Updates Pending"` were still in `sync_outbox` — the app immediately ran `database.clearAllTables()` and signed out with **zero confirmation dialog**, permanently deleting unsynced offline payments/tenants!
- **How to Fix:** Show a confirmation dialog before Logout — and if `pendingSyncCount > 0`, warn explicitly (*"You have N unsynced updates that will be lost if you log out now. Sync first?"*).

### BUG-25 (P2 — Business Logic Bug): First-Month Invoice Due Date Hardcoded to `YYYY-MM-05`
- **Observed Live:** Onboarded Kiran Patel on `2026-12-28`, and his Rent Ledger card immediately showed **`"Due by 2026-12-05"`** (23 days in the past!), ignoring both the PG's configured `billingDay` and the tenant's `moveInDate`.
- **How to Fix:** Use `property.billingDay` (and if `moveInDate` is after this month's billing day, set first invoice due date to `moveInDate` or next billing cycle).

### BUG-26 (P2 — UI Polish & Accessibility): Inconsistent Currency Formatting, Missing `"Done"` Button on Invite Sheet & Unlabeled FAB
- **Observed Live:**
  1. Missing Indian comma formatting in several places: `"₹9500/mo"` (`RoomDetailScreen`), `"₹9500"` / `"₹5000"` / `"₹4500"` (`RentLedgerScreen` chips & `RecordPaymentSheet` subtitle), `"₹5000 • Cash"` (`InvoiceDetailScreen`), `"Paid ₹5000"` (`OwnerDashboardScreen`). Should consistently use `IndianCurrencyFormatter` (`₹9,500`).
  2. `"Tenant Added!"` Invite Code bottom sheet has no explicit `"Done"` button (only WhatsApp Share + Copy Code; user must press Back or swipe down).
  3. Bottom-right `+` FAB on `RoomsScreen` duplicates the top-right `+ Add Room` pill and lacks an accessibility `contentDescription`.
