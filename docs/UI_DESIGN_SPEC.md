# StayLynf — Complete UI/UX Design Specification (Google Stitch Ready)

This document is the **single source of truth for the final UI design** of both apps:
1. **StayLynf Manager** (`:app-owner` — PG Owners & Caretakers/Wardens)
2. **StayLynf Resident** (`:app-tenant` — Tenants)

> **How to use this with Google Stitch:**
> 1. Always start your Stitch project/session with the **Global Design System Prompt** (Section 1) so every screen shares the exact same visual language, colors, typography, and component style.
> 2. Paste each screen's **Stitch Prompt** one by one (or in small flow batches).
> 3. Keep the generated screens exported/saved (screenshots + HTML/CSS or Figma export) so we can map them 1:1 into `:core:designsystem` and Jetpack Compose.

---

## 1. Global Design System & UX Principles (Paste First in Stitch)

### UX Principles (Why This Beats Existing PG Apps)
- **Beginner-Friendly for Caretakers & Owners:** Big 48dp+ touch targets, clear icon + text labels (never icon-only mystery buttons), max 2–3 taps to record rent or meter readings, plain Indian English labels (`₹`, `UPI`, `Cash`, `Room 101`, `Bed A`).
- **Trustworthy Fintech Clarity:** Every rupee figure uses clean tabular numbers (`₹8,500`), crystal-clear status pills (`Paid`, `Partial`, `Overdue`, `Pending Approval`), and instant visual hierarchy.
- **Offline Confidence:** Subtle, non-intrusive sync indicator in the top bar or banner when offline (`Offline — 2 updates saved locally, will sync automatically`) so caretakers never panic in basement corridors.
- **Zero Clutter:** Whitespace, soft 16dp rounded cards, 4 clean bottom tabs per app, bottom sheets for quick entry forms instead of endless nested pages.

### Copy-Paste Global Style Prompt for Stitch
```text
Design a modern, clean, beginner-friendly Android mobile app UI (Material 3, 390x844 mobile viewport) for "StayLynf", an Indian PG & Co-Living management platform.

Visual Style & Design System:
- Aesthetic: Clean, trustworthy fintech-meets-hospitality SaaS (inspired by modern Indian consumer fintech like Jupiter/Cred-light/Airbnb clarity, NOT cluttered enterprise tables).
- Color Palette (Light Mode primary):
  - Background: Soft warm off-white (#F7F8FA)
  - Card Surface: Pure white (#FFFFFF) with subtle 1px border (#E6E9EF) and very soft elevation
  - Primary Brand Color: Deep Teal-Indigo (#0F766E) for primary buttons, active tabs, and highlights
  - Primary Container / Tint: Soft Mint-Teal (#E6F4F1)
  - Text Primary: Deep Slate (#0F172A), Text Secondary: Muted Slate (#64748B)
  - Semantic Status Colors:
    - Paid / Vacant / Resolved: Emerald (#15803D on #DCFCE7 pill)
    - Partial / On Notice / Pending Approval: Amber (#B45309 on #FEF3C7 pill)
    - Overdue / Urgent / Error: Rose Red (#BE123C on #FFE4E6 pill)
    - Offline / Syncing: Indigo Blue (#1D4ED8 on #DBEAFE pill)
- Typography: Plus Jakarta Sans or Inter, bold clear headers, tabular numerals for all Indian Rupee (₹) amounts (e.g., ₹8,500).
- Components: 16dp rounded cards, 12dp rounded buttons and inputs, pill-shaped status badges, large 48dp+ touch targets, clean Material Symbols outlined icons, clear icon+label 4-item bottom navigation bar.
```

---

## 2. Navigation Map (Simple & Beginner-Friendly)

### App 1: StayLynf Manager (`:app-owner`)
- **Bottom Navigation Bar (4 Tabs):**
  1. **Home** (Dashboard KPIs, Pending UPI Approvals, Quick Actions)
  2. **Rooms** (Visual Floor & Bed Map → Room Detail → Tenant Profile / Assign Bed)
  3. **Rent** (Monthly Ledger, Split Cash/UPI Payments, Electricity Sub-Meter, Exit Settlement)
  4. **Issues** (Maintenance Complaints Board + Property Notices toggle at top)
- **Top Bar:** Property Switcher dropdown (left) + Sync Status dot + Staff/Settings gear icon (right).
- **Warden/Caretaker Mode (RBAC):** Same clean app, but the **Home** tab hides total revenue ₹ figures (shows Occupancy, Open Issues, Today's Meter/Check-in tasks instead), and **Settings** hides Staff & Bank/UPI settings.

### App 2: StayLynf Resident (`:app-tenant`)
- **Bottom Navigation Bar (4 Tabs):**
  1. **Home** (Current Due Card + 1-Tap Pay UPI, Latest Notice, Active Complaint)
  2. **Bills** (Monthly Invoices, Electricity Split Proof, PDF Receipts)
  3. **Issues** (Raise Complaint + Live Resolution Timeline)
  4. **My PG** (Notices, Wi-Fi & House Rules, Owner/Warden Contact, Move-Out Estimator, Profile)

---

## 3. StayLynf Manager (`:app-owner`) — Detailed Screens & Stitch Prompts

### M1. Login & Role Welcome Screen
- **Purpose:** Clean, frictionless entry via Phone Number OTP or Google Sign-In.
- **Cases Covered:** New Owner vs. Returning Owner/Warden (role auto-detected after login).
- **Stitch Prompt:**
```text
[Use StayLynf Global Design System]
Design the Login screen for "StayLynf Manager" (PG & Hostel Management App for Owners & Wardens).
Layout:
- Top clean branding header with minimal teal house-ledger logo icon, title "StayLynf Manager", subtitle "Manage rooms, rent, electricity & tenants — even offline."
- Center white card with:
  - Phone number input field with "+91" prefix and clear placeholder "Enter 10-digit mobile number"
  - Primary full-width teal button "Send OTP"
  - Divider "or continue with"
  - Secondary outlined button with Google icon "Continue with Google"
- Bottom subtle trust badges row: "Works Offline" • "100% Free Ledger" • "No Hidden Fees"
- Clean, calm spacing, beginner-friendly typography.
```

### M2. Property Setup / Onboarding Screen (First-Time Owner)
- **Purpose:** Set up first PG in under 60 seconds (name, address, UPI ID for tenant payments, default electricity rate per unit, monthly billing day).
- **Cases Covered:** First-time empty state; also reused for "Add Another Property".
- **Stitch Prompt:**
```text
[Use StayLynf Global Design System]
Design the "Set Up Your PG" onboarding screen for StayLynf Manager.
Layout:
- Top app bar with back arrow and step indicator "Step 1 of 2".
- Title: "Tell us about your PG / Hostel"
- Clean form card with clear labels:
  - PG / Property Name (e.g., "GreenView Residency")
  - City & Locality (e.g., "HSR Layout, Bengaluru")
  - Owner UPI ID for Rent Collection (e.g., "greenview@okaxis") with helper text "Tenants can pay you directly via GPay/PhonePe with 0% commission"
  - Two side-by-side inputs: "Electricity Rate (₹/unit)" (e.g., ₹9.50) and "Rent Due Day" (e.g., "5th of month")
  - Toggle switch: "Enable Room Sub-Meter Electricity Billing" (ON by default)
- Sticky bottom primary teal button: "Save & Add Rooms →"
```

### M3. Owner Home Dashboard (Tab 1 — Main Hub)
- **Purpose:** Instant pulse of the entire PG in 3 seconds + 1-tap access to frequent actions.
- **Cases Covered:** Active PG with collected/pending rent, pending tenant UPI approvals, offline sync pill, quick actions. *(Also design a clean Warden variant where the ₹ collection card is replaced by "Today's Tasks: 3 Open Issues • 2 Meter Readings Due").*
- **Stitch Prompt:**
```text
[Use StayLynf Global Design System]
Design the Owner Home Dashboard screen for StayLynf Manager.
Layout:
- Top App Bar: Left property switcher dropdown "GreenView Residency ▾", right compact green "Synced" pill (or blue "Offline • 2 pending" pill) and Settings gear icon.
- Hero Financial Summary Card (deep teal gradient card with crisp white text):
  - Header: "December 2026 Collection" + subtle pill "78% Collected"
  - Large tabular amount: "₹1,42,500" collected out of "₹1,82,000"
  - Clean horizontal progress bar
  - Bottom 2 mini stats inside card: "Pending: ₹39,500 (5 tenants)" and "Occupancy: 28/32 Beds (87%)"
- Urgent Action Strip (amber-tinted card if >0):
  - "3 UPI Payments Waiting for Approval" with right chevron "Review →"
- Quick Actions 2x2 Grid (large beginner-friendly white cards with soft teal icon circles):
  1. "Record Payment" (Cash / UPI)
  2. "Meter Reading" (Split Electricity)
  3. "Add Tenant" (Assign Bed)
  4. "Post Notice" (Broadcast)
- "Recent Activity" list (3 clean rows showing: "Rohan Sharma • Paid ₹8,500 (UPI)", "Room 204 • Electricity split ₹1,420", "Complaint #18 • Wi-Fi issue in Room 102").
- Bottom Navigation Bar with 4 tabs: Home (active), Rooms, Rent, Issues.
```

### M4. Rooms & Beds Visual Floor Map (Tab 2)
- **Purpose:** Visual overview of every floor, room, and bed status without spreadsheets.
- **Cases Covered:** Occupied, Vacant, On Notice (vacating soon), AC/Non-AC tags, Empty state ("No rooms yet — Tap + to add").
- **Stitch Prompt:**
```text
[Use StayLynf Global Design System]
Design the "Rooms & Beds" screen for StayLynf Manager.
Layout:
- Top Bar: Title "Rooms & Beds", right "+ Add Room" pill button.
- Horizontal Floor Selector Chips: "All (12)", "Floor 1" (active teal), "Floor 2", "Floor 3".
- Filter Pills row: "All Beds", "Vacant (4)" (green dot), "On Notice (2)" (amber dot).
- 2-Column Grid of Visual Room Cards:
  - Each Room Card shows:
    - Top row: Bold "Room 101" + small tag "AC • 2-Sharing"
    - Middle: Visual Bed Status Icons (e.g., 2 bed icons — filled slate = Occupied, green outline = Vacant, amber = On Notice)
    - Bottom: "₹9,500/bed" and "1 Vacant" green badge (or "Full" muted badge)
- Floating Action Button "+ Add Tenant" at bottom right.
- Bottom Navigation Bar with "Rooms" tab active.
```

### M5. Room Detail & Bed Allocation Screen
- **Purpose:** Manage tenants inside a room, view sub-meter status, or assign a vacant bed.
- **Cases Covered:** Occupied bed card (shows tenant name, rent status pill, phone/WhatsApp button, "Initiate Exit" menu) + Vacant bed card ("+ Assign Tenant").
- **Stitch Prompt:**
```text
[Use StayLynf Global Design System]
Design the "Room 101 Detail" screen for StayLynf Manager.
Layout:
- Top Bar: Back arrow, "Room 101 • Floor 1", subtitle "AC • 3-Sharing • Sub-Meter Active", overflow menu icon.
- Compact Sub-Meter Summary Card: "Last Reading: 1,420 kWh (Dec 1)" + right outlined button "Log Reading".
- Section Title: "Beds (2 Occupied, 1 Vacant)"
- Bed Cards List:
  - Card 1 (Occupied): "Bed A" badge, Tenant avatar + "Aarav Mehta", Move-in "12 Aug 2026", Rent "₹9,500/mo", Green "Paid" pill, Call & WhatsApp quick icon buttons, "View Profile / Exit" link.
  - Card 2 (On Notice): "Bed B" badge, "Vikram Joshi", Amber "Vacating 31 Dec" pill, Red "₹4,500 Due" pill, right button "Settle Exit →".
  - Card 3 (Vacant): Dashed teal border card with "Bed C • Vacant" and prominent teal button "+ Assign New Tenant".
```

### M6. Add Tenant & 6-Digit Invite Code Sheet/Screen
- **Purpose:** Fast tenant onboarding with rent, deposit, move-in date, optional KYC photo, and instant 6-digit Tenant Invite Code generation.
- **Cases Covered:** Form entry → Success modal showing large 6-digit invite code (`SL-482910`) with "Share on WhatsApp" & "Copy Code" buttons.
- **Stitch Prompt:**
```text
[Use StayLynf Global Design System]
Design a two-part flow (or main screen + confirmation bottom sheet) for "Add Tenant to Room 101 - Bed C" in StayLynf Manager.
Main Form:
- Top Bar: Back arrow, "Add Tenant • Room 101 (Bed C)".
- Inputs: Full Name, Mobile Number (+91), Move-in Date picker, Monthly Rent (pre-filled ₹9,500), Security Deposit (₹9,500), Notice Period (30 days dropdown).
- Optional "Tenant KYC Document" upload box: Dashed card with camera icon "Capture / Upload Aadhaar or ID (Stored securely)" + subtitle "Optional — only visible to Owner".
- Sticky bottom button: "Save Tenant & Generate Invite Code".
Success Bottom Sheet Overlay (or companion card):
- Green checkmark, title "Tenant Added!", large monospace box showing 6-digit code "482 910", subtitle "Share this code with Aarav so they can join StayLynf Resident and view bills & receipts."
- Primary green WhatsApp button "Share Invite on WhatsApp" + Secondary "Copy Code" button.
```

### M7. Rent & Payment Ledger Screen (Tab 3)
- **Purpose:** Monthly collection control center — see everyone's rent status, filter overdue/partial, jump to electricity billing.
- **Cases Covered:** Paid, Partial (e.g., Cash paid, UPI remaining), Overdue, Pending UPI Verification, Pending Offline Sync badge.
- **Stitch Prompt:**
```text
[Use StayLynf Global Design System]
Design the "Rent Ledger" screen for StayLynf Manager.
Layout:
- Top Bar: Month selector pill "◀ December 2026 ▶" on left, right button "⚡ Meter Split" (outlined pill).
- Compact Summary Strip: 3 mini stat chips — "Collected ₹1.42L" (green), "Pending ₹39.5K" (red), "UPI Review (3)" (amber).
- Search bar ("Search tenant or room...") + Horizontal Filter Chips: "All (28)", "Overdue (5)", "Partial (3)", "UPI Review (3)", "Paid (17)".
- Clean List of Tenant Invoice Cards:
  - Row 1 (UPI Review): "Rohan Sharma • Rm 201", Total "₹10,120" (Rent ₹9,500 + Elec ₹620), Amber pill "Approve UPI Proof", right button "Review".
  - Row 2 (Partial + Offline Sync): "Kabir Verma • Rm 104", "Paid ₹5,000 / ₹9,500", Amber "Partial" pill + small blue cloud-off icon "Saved Offline", right "+ Pay" button.
  - Row 3 (Overdue): "Siddharth Nair • Rm 302", "₹9,850 Due", Rose "6d Overdue" pill, right "Remind" & "+ Pay" actions.
  - Row 4 (Paid): "Aarav Mehta • Rm 101", "₹9,500", Emerald "Paid" pill, right PDF receipt icon.
- Bottom Navigation Bar with "Rent" tab active.
```

### M8. Invoice Detail, Split-Payment (Cash + UPI) & UPI Proof Approval Bottom Sheet
- **Purpose:** Solve the #1 Play Store ledger complaint: clean partial/split Cash + UPI recording and tenant UPI screenshot verification + 1-tap PDF receipt.
- **Cases Covered:** Itemized Rent + Electricity + Add-ons, multi-tender payment history, Approve/Reject tenant UPI screenshot, Share PDF Receipt.
- **Stitch Prompt:**
```text
[Use StayLynf Global Design System]
Design the "Invoice & Record Payment" screen (with bottom sheet) for StayLynf Manager.
Layout:
- Top Bar: Back arrow, "Kabir Verma • Room 104", right "Share PDF Receipt" icon button.
- Itemized Bill Breakdown Card ("December 2026 Invoice"):
  - Base Rent: ₹9,500
  - Room 104 Electricity (185 units × ₹9.50 ÷ 2 tenants, 31 days): ₹878
  - Laundry Add-on: ₹300
  - Divider → Bold Total: "₹10,678" | Paid: "₹5,000" (green) | Remaining Due: "₹5,678" (rose)
- Payment History Section (Split Tender Proof):
  - Entry 1: "₹5,000 • Cash" • Dec 5 • "Recorded by Warden" • Blue "Pending Sync" chip
  - Entry 2 (Tenant Uploaded Proof): "₹5,678 • UPI (Ref: 434219881)" • Thumbnail of UPI screenshot + two clear buttons: "Approve" (green) and "Reject" (red outline)
- Bottom Primary Button: "+ Record Cash / UPI Payment" (opens clean modal with Amount input, Payment Mode segmented control [Cash | UPI | Bank], Note, and Save button).
```

### M9. Room Sub-Meter Electricity Entry & Proration Preview
- **Purpose:** Fast floor-by-floor meter logging with instant live split preview so owners trust the math.
- **Cases Covered:** Previous reading locked/shown, current reading input, live units calculation, automatic proration preview across room occupants (e.g., Tenant A stayed 31 days, Tenant B joined mid-month and stayed 15 days).
- **Stitch Prompt:**
```text
[Use StayLynf Global Design System]
Design the "Sub-Meter Electricity Billing" screen for StayLynf Manager.
Layout:
- Top Bar: Back arrow, "Electricity Readings", subtitle "Rate: ₹9.50 / unit • Dec 2026".
- Floor filter pills: "Floor 1", "Floor 2", "Floor 3".
- Room Meter Entry Card (Expanded for Room 101):
  - Header: "Room 101 (AC • 2 Tenants)" + Camera icon button "Snap Meter Photo".
  - Side-by-side numeric fields: "Previous: 1,420" (read-only muted) and "Current Reading: 1,610" (active teal border input).
  - Live Calculation Banner (soft mint-teal background): "190 units × ₹9.50 = ₹1,805 total"
  - Auto-Prorated Split Preview inside card:
    - "Aarav Mehta (31 days): ₹1,216"
    - "Vikram Joshi (15 days): ₹589"
  - Right button: "Apply to Dec Bills ✓"
- Collapsed cards below for "Room 102 • Pending Entry" and "Room 103 • Done ✓ (₹1,140)".
```

### M10. Automated Exit & Security Deposit Settlement Screen
- **Purpose:** Eliminate manual calculator fights when a tenant leaves — auto-calculates final refund/due and generates a downloadable PDF settlement sheet.
- **Cases Covered:** Prorated final month rent, final sub-meter reading, optional damage/cleaning deductions, security deposit offset, net refund (or payable) highlight.
- **Stitch Prompt:**
```text
[Use StayLynf Global Design System]
Design the "Exit & Deposit Settlement" screen for StayLynf Manager.
Layout:
- Top Bar: Back arrow, "Exit Settlement • Vikram Joshi", subtitle "Room 101 - Bed B".
- Key Dates Row: "Move-In: 10 Jan 2026" | "Notice Given: 01 Dec" | "Move-Out Date: 20 Dec 2026" (editable date chip).
- Transparent Settlement Calculator Card:
  - Security Deposit Held: "+ ₹9,500" (green)
  - Minus Prorated Rent (20/31 days): "- ₹6,129"
  - Minus Final Electricity Share (92 units): "- ₹874"
  - Minus Pending Previous Dues: "- ₹0"
  - Editable Deduction Row: "Room Cleaning / Damages" with numeric input "- ₹500" + "+ Add Deduction" link
  - Bold Divider → Highlighted Net Result Box (soft emerald): "Net Refund to Tenant: ₹1,997"
- Bottom Dual Action Bar: Outlined "Preview PDF" + Primary Teal "Finalize Settlement & Vacate Bed".
```

### M11. Complaints Board & Notices Screen (Tab 4)
- **Purpose:** Track tenant maintenance tickets with photo proof, assign to warden, update status; top segmented toggle switches cleanly to Property Notices.
- **Cases Covered:** Open / In-Progress / Resolved filters, photo attachment preview, 1-tap status progression, Broadcast Notice composer.
- **Stitch Prompt:**
```text
[Use StayLynf Global Design System]
Design the "Issues & Notices" screen for StayLynf Manager.
Layout:
- Top Bar: Segmented toggle control [Complaints (4) | Notices].
- Filter Chips: "All", "Open (2)" (rose dot), "In Progress (2)" (amber dot), "Resolved".
- Complaint Cards List:
  - Card 1: Category badge "Wi-Fi / Internet" + Rose "Open" pill + timestamp "2h ago". Title: "Router on Floor 2 keeps disconnecting", Subtitle: "Room 203 • Rohan Sharma". Thumbnail of attached photo on right. Bottom action row: "Assign to Warden" outlined pill + "Mark In Progress" teal pill.
  - Card 2: Category badge "Plumbing" + Amber "In Progress" pill. Title: "Bathroom tap leaking continuously", Subtitle: "Room 104 • Assigned to Suresh (Warden)". Bottom action: "Mark Resolved ✓".
- Floating Action Button "+ Post Notice" (when on Notices segment).
- Bottom Navigation Bar with "Issues" tab active.
```

### M12. Staff / Caretaker RBAC & Settings Screen
- **Purpose:** Invite wardens with strict role permissions + inspect offline sync queue.
- **Cases Covered:** Owner-only staff permissions preview, offline sync status & manual "Sync Now" button.
- **Stitch Prompt:**
```text
[Use StayLynf Global Design System]
Design the "Staff & Settings" screen for StayLynf Manager.
Layout:
- Top Bar: Back arrow, "PG Settings & Staff".
- Offline Sync Health Card (soft blue-tinted card): "Sync Status: All Caught Up (Last synced 1 min ago)" with "Sync Now" text button.
- "Staff & Caretakers (RBAC)" Section with "+ Invite Warden" button:
  - Staff Card: "Suresh Kumar • Caretaker/Warden" + Phone "+91 98765 43210"
  - Clear visual permission checklist pills:
    - "✓ View Rooms & Beds" (green)
    - "✓ Log Meter Readings" (green)
    - "✓ Resolve Complaints" (green)
    - "✕ Hide Total Revenue & Bank Details" (muted lock icon)
- "Property Settings" List Card: "PG Profile & UPI ID", "Default Electricity Rate & Billing Day", "Export Monthly Ledger (CSV)", "Log Out".
```

---

## 4. StayLynf Resident (`:app-tenant`) — Detailed Screens & Stitch Prompts

### T1. Resident Login & 6-Digit Invite Code Join Screen
- **Purpose:** Zero-friction onboarding — no creepy permissions, join your exact room & bed in 10 seconds.
- **Stitch Prompt:**
```text
[Use StayLynf Global Design System]
Design the "Join Your PG" screen for "StayLynf Resident" (Tenant App).
Layout:
- Clean centered layout with welcoming house-key illustration icon.
- Title: "Welcome to StayLynf Resident"
- Subtitle: "Enter the 6-digit invite code shared by your PG owner to view your rent, electricity split & receipts."
- Large 6-box OTP-style input for Invite Code (e.g., "4 8 2 9 1 0").
- Preview Card (shown once code is typed): Soft mint-teal card showing "GreenView Residency • HSR Layout", "Room 101 • Bed C • ₹9,500/month".
- Primary full-width teal button: "Confirm & Join PG"
- Bottom privacy reassurance note with shield icon: "Privacy First: We never ask for Contacts, SMS, or Background Location."
```

### T2. Resident Home Dashboard (Tab 1)
- **Purpose:** Crystal-clear view of what the tenant owes, 1-tap UPI payment, latest notice, and active complaint status.
- **Stitch Prompt:**
```text
[Use StayLynf Global Design System]
Design the Home Dashboard for "StayLynf Resident" (Tenant App).
Layout:
- Top Bar: Greeting "Hi, Aarav" + subtle pill "GreenView Residency • Rm 101 (Bed A)" + Notification bell icon.
- Hero Current Bill Card (clean white card with bold teal top accent):
  - Header: "December 2026 Bill" + Amber "Due in 3 days" pill
  - Large tabular amount: "₹10,378"
  - Compact breakdown line: "Rent ₹9,500 + Electricity ₹878" + "View Math →" link
  - Prominent full-width teal CTA button: "Pay via UPI (GPay / PhonePe / Paytm)"
  - Secondary subtle link below: "Already paid? Upload UPI Proof"
- Latest PG Notice Banner (soft warm card with megaphone icon): "Water tank cleaning tomorrow 10 AM – 12 PM • Posted 3h ago"
- Active Maintenance Ticket Card: "Bathroom tap leaking" with clean 3-step horizontal progress bar (Open ●━━ In Progress ●━━ Resolved ○) and "Updated 1h ago".
- Bottom Navigation Bar with 4 tabs: Home (active), Bills, Issues, My PG.
```

### T3. Bills, Transparent Electricity Math & PDF Receipts (Tab 2)
- **Purpose:** Build 100% trust between tenant and owner by showing exact sub-meter calculation and instant PDF receipts.
- **Stitch Prompt:**
```text
[Use StayLynf Global Design System]
Design the "Bills & Receipts" screen for StayLynf Resident.
Layout:
- Top Bar: Title "Bills & Receipts".
- Expanded Current Month Bill Card ("December 2026"):
  - Status pill: "Pending Verification" (amber) or "Due" (rose).
  - Itemized rows:
    - Monthly Rent: ₹9,500
    - Electricity Split: ₹878 (expandable sub-text: "Room 101: 1,420 → 1,610 = 190 units × ₹9.50, split fairly across 2 occupants") + small "View Meter Photo" link
  - Total: "₹10,378"
  - Action button: "Pay Now via UPI"
- "Past Receipts" List:
  - Row 1: "November 2026" • "₹10,120" • Emerald "Paid" pill • Right "PDF" download icon button
  - Row 2: "October 2026" • "₹9,980" • Emerald "Paid" pill • Right "PDF" download icon button
- Bottom Navigation Bar with "Bills" tab active.
```

### T4. Pay via UPI & Upload Proof Bottom Sheet
- **Purpose:** Smooth 2-step UPI flow without expensive payment gateway fees (0% commission!).
- **Stitch Prompt:**
```text
[Use StayLynf Global Design System]
Design the "Pay Rent via UPI" bottom sheet for StayLynf Resident.
Layout:
- Drag handle, Title "Pay ₹10,378 to GreenView Residency", subtitle "UPI ID: greenview@okaxis (0% convenience fee)".
- Step 1 Card: "1. Open your UPI app" — 3 clean app shortcut chips (GPay, PhonePe, Paytm) + primary teal button "Open UPI App to Pay ₹10,378".
- Step 2 Card: "2. Confirm Payment for Owner" —
  - Input field: "UPI Transaction / UTR Reference (optional)"
  - Upload box: "Attach Payment Screenshot" (camera/gallery icon)
- Primary button: "Submit Proof to Owner" (sets status to "Waiting for Owner Approval").
```

### T5. Raise Complaint & Ticket Timeline (Tab 3)
- **Purpose:** Easy issue reporting with category chips, photo proof, and transparent status tracking.
- **Stitch Prompt:**
```text
[Use StayLynf Global Design System]
Design the "Maintenance & Issues" screen for StayLynf Resident (with Raise Issue bottom sheet preview).
Layout:
- Top Bar: Title "Maintenance & Issues", right teal pill button "+ Raise Issue".
- List of Tenant's Tickets:
  - Ticket Card 1 (Active): Category chip "Plumbing", Amber "In Progress" pill, Title "Bathroom tap leaking", Photo thumbnail, Visual timeline stepper:
    - ✓ Reported (Dec 24, 9:15 AM)
    - ● Assigned to Suresh (Warden) (Dec 24, 10:30 AM)
    - ○ Resolved
  - Ticket Card 2 (Resolved): Category chip "Wi-Fi", Emerald "Resolved" pill, Title "Slow Wi-Fi on Floor 1", "Resolved in 4 hours".
- Bottom Navigation Bar with "Issues" tab active.
```

### T6. My PG Info, Notices & Move-Out Deposit Estimator (Tab 4)
- **Purpose:** Everything a resident needs in one place — Wi-Fi password, house rules, emergency contacts, notices, and transparent move-out deposit estimator.
- **Stitch Prompt:**
```text
[Use StayLynf Global Design System]
Design the "My PG & Profile" screen for StayLynf Resident.
Layout:
- Top Bar: Title "My PG".
- PG Info Card: "GreenView Residency • Room 101 (Bed A)"
  - Quick Info Chips: "Wi-Fi: GreenView_2F (Tap to copy password)", "Rent: ₹9,500/mo", "Deposit Held: ₹9,500".
  - Quick Contact Row: "Call Owner", "Call Warden", "House Rules".
- "Notices" Preview Card (latest 2 announcements with "View All").
- "Planning to Move Out?" Card (clean outlined card):
  - Subtitle: "Give 30-day notice and preview your estimated security deposit refund."
  - Button: "Estimate Deposit Refund / Give Notice →"
- Bottom Account Links: "Notification Settings", "Privacy & Permissions", "Log Out".
- Bottom Navigation Bar with "My PG" tab active.
```

---

## 5. Edge Cases & Visual States to Keep Consistent
When reviewing your Stitch outputs, verify these states are visually clear:
1. **Empty States:** Friendly icon + 1-line guidance + single primary CTA (e.g., *"No rooms added yet — Add your first floor & rooms"*).
2. **Offline / Pending Sync State:** Non-blocking blue status pill (`Offline • 2 saved locally`) in Top Bar + tiny cloud-off icon on unsynced rows.
3. **Warden Restricted View:** Identical layout to Owner Home, but financial revenue totals are hidden.
4. **Long Names & Large ₹ Amounts:** All amounts formatted in Indian numbering (`₹1,42,500`) with `maxLines = 1` and clean truncation on tenant names.
