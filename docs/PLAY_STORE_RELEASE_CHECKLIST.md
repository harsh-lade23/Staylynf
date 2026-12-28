# StayLynf — Play Store Production Release Checklist

This guide covers taking both **StayLynf Manager** (`com.nuvi.staylynf.owner`) and **StayLynf Resident** (`com.nuvi.staylynf.tenant`) from verified debug/R8 builds to Google Play Store launch.

---

## 1. Generate Production Upload Keystore (One-Time, Keep Offline!)

Never commit `.jks` or `.keystore` files to Git (already blocked by `.gitignore`).

```bash
keytool -genkey -v \
  -keystore ~/staylynf-upload.jks \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -alias staylynf-upload
```

Extract your release SHA-1 & SHA-256 fingerprints:

```bash
keytool -list -v -keystore ~/staylynf-upload.jks -alias staylynf-upload
```

Register **both** release SHA-1 and SHA-256 in **Firebase Console → `staylynf` → Project Settings → Your apps** for:
- `com.nuvi.staylynf.owner`
- `com.nuvi.staylynf.tenant`

*(After enabling Play App Signing in Google Play Console, also copy Google's App Signing SHA-1 & SHA-256 into Firebase so Google Sign-In and Phone Auth work for Play Store installs!)*

---

## 2. Build Signed Release `.aab` Bundles (R8 Minified + Resource Shrunk)

Export signing environment variables in your shell (or configure Jenkins credentials `staylynf-release-keystore` etc.):

```bash
export STAYLYNF_KEYSTORE_PATH="$HOME/staylynf-upload.jks"
export STAYLYNF_KEYSTORE_PASSWORD="<your-store-password>"
export STAYLYNF_KEY_ALIAS="staylynf-upload"
export STAYLYNF_KEY_PASSWORD="<your-key-password>"

./gradlew :app-owner:bundleRelease :app-tenant:bundleRelease
```

Outputs:
- `app-owner/build/outputs/bundle/release/app-owner-release.aab`
- `app-tenant/build/outputs/bundle/release/app-tenant-release.aab`
- R8 deobfuscation mappings (upload to Play Console for readable crash reports):
  - `app-owner/build/outputs/mapping/release/mapping.txt`
  - `app-tenant/build/outputs/mapping/release/mapping.txt`

---

## 3. Google Play Data Safety & Privacy Policy

StayLynf is intentionally **privacy-first** (a major selling point for both tenants and Play Store review):
- **Permissions NOT requested:** `READ_CONTACTS`, `READ_SMS`, `ACCESS_BACKGROUND_LOCATION`, `READ_EXTERNAL_STORAGE`.
- **Camera & Photo Picker:** Only invoked on explicit user tap via Android `TakePicture` + system `PickVisualMedia` (no broad gallery permission).
- **Data collected:** Name, phone/email (Firebase Auth), PG rent/electricity/complaint records stored in Cloudflare D1 (APAC).
- **Account deletion:** Provide an in-app/web deletion request link in Play Console Data Safety form.

---

## 4. Personal Developer Account — 12 Testers × 14 Days Closed Testing

Google Play requires personal developer accounts to complete **Closed Testing** with at least **12 opted-in testers for 14 consecutive days** before granting Production access:
1. Create two apps in Google Play Console: **StayLynf Manager** and **StayLynf Resident**.
2. Upload the signed `.aab` files to the **Closed Testing** track.
3. Add 12+ testers (friends, colleagues, or QA community) via Google Group / email list and share the opt-in link.
4. Keep the closed test active for 14 full days, collect feedback, and push at least one polish update if needed.
5. Apply for **Production Access** → roll out to 100%.

---

## 5. Store Listing Assets Needed

For each app (`Manager` and `Resident`):
- **App Icon:** 512 × 512 px PNG (32-bit, no alpha transparency issues)
- **Feature Graphic:** 1024 × 500 px PNG/JPEG
- **Phone Screenshots:** Minimum 4–6 screenshots (1080 × 2400 px) showcasing:
  - *Manager:* Dashboard Collection Card, Room & Bed Occupancy Grid, Rent Ledger + UPI Approval, Prorated Electricity Split, A4 PDF Receipt.
  - *Resident:* 6-Digit Invite Join, Home Bill & UPI Pay, Itemized Electricity Math + PDF Receipt, Maintenance 3-Step Tracker, Move-Out Deposit Refund Estimator.
