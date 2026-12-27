---
name: "StayLynf Global Design System"
description: "Clean, trustworthy Material 3 fintech-meets-hospitality design system for StayLynf, an Indian PG & Co-Living mobile management platform."
---

## Overview

StayLynf embodies a **fintech-meets-hospitality** aesthetic tailored for Indian PG and co-living operators and residents. Inspired by modern Indian consumer fintech (Jupiter, Cred-light) and Airbnb clarity, the interface replaces cluttered enterprise tables with calm, scannable cards, crisp typographic hierarchy, and unmistakable financial status cues.

- **Target Platform:** Android mobile application (Material 3, `390x844` primary viewport).
- **Tone & Personality:** Trustworthy, beginner-friendly, calm, and transparent—built for quick daily rent tracking, room occupancy checks, and resident onboarding without cognitive overload.
- **Iconography:** Use **Material Symbols Outlined** across all navigation, action buttons, and status indicators.

## Colors

The palette uses a **Light Mode primary** foundation built on soft warm off-white grounds and pure white cards separated by crisp `1px` borders. **Deep Teal-Indigo** (`#0F766E`) anchors primary actions and active navigation states, while high-legibility **Semantic Status Pills** communicate payment, occupancy, and sync states at a glance.

- **Background & Surface:** Soft warm off-white (`#F7F8FA`) canvas with pure white (`#FFFFFF`) card surfaces and `#E6E9EF` hairline borders.
- **Primary Brand:** Deep Teal-Indigo (`#0F766E`) for primary buttons, active tabs, and key highlights, paired with Soft Mint-Teal (`#E6F4F1`) for active containers and subtle icon/badge tints.
- **Typography Ink:** Deep Slate (`#0F172A`) for primary headings and Rupee figures; Muted Slate (`#64748B`) for secondary labels, metadata, and helper copy.
- **Semantic Status Pills:** Always pair pill background tints with their matching high-contrast ink and an icon or label—never rely on color alone.
  - **Paid / Vacant / Resolved:** Emerald (`#15803D`) on `#DCFCE7` pill
  - **Partial / On Notice / Pending Approval:** Amber (`#B45309`) on `#FEF3C7` pill
  - **Overdue / Urgent / Error:** Rose Red (`#BE123C`) on `#FFE4E6` pill
  - **Offline / Syncing:** Indigo Blue (`#1D4ED8`) on `#DBEAFE` pill

```yaml
colors:
  brand-teal: "#0F766E"
  mint-teal: "#E6F4F1"
  card-border: "#E6E9EF"
  status-paid: "#15803D"
  status-paid-bg: "#DCFCE7"
  status-partial: "#B45309"
  status-partial-bg: "#FEF3C7"
  status-overdue: "#BE123C"
  status-overdue-bg: "#FFE4E6"
  status-syncing: "#1D4ED8"
  status-syncing-bg: "#DBEAFE"
  light:
    background: "#F7F8FA"
    on-background: "#0F172A"
    surface: "#FFFFFF"
    on-surface: "#0F172A"
    surface-variant: "#F1F5F9"
    on-surface-variant: "#627188"
    primary: "#0F766E"
    on-primary: "#FFFFFF"
    primary-container: "#E6F4F1"
    on-primary-container: "#00201D"
    secondary: "#466460"
    on-secondary: "#FFFFFF"
    secondary-container: "#C8E9E4"
    on-secondary-container: "#173532"
    outline: "#E6E9EF"
    outline-variant: "#CBD5E1"
    error: "#BE123C"
    on-error: "#FFFFFF"
    error-container: "#FFE4E6"
    on-error-container: "#410002"
```

## Typography

StayLynf pairs **Plus Jakarta Sans** for crisp, approachable headings and navigation labels with **Inter** for highly legible body copy, metadata, and financial figures. All Indian Rupee (`₹`) amounts and numeric metrics use **tabular numerals** (`tnum`) so columns, rent totals, and ledger rows align cleanly.

```yaml
typography:
  display-lg:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 36px
    fontWeight: 700
    lineHeight: 42px
    letterSpacing: -0.5px
    fontFeature: '"tnum" 1'
  display-lg-mobile:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 28px
    fontWeight: 700
    lineHeight: 34px
    letterSpacing: -0.4px
    fontFeature: '"tnum" 1'
  headline-lg:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 24px
    fontWeight: 700
    lineHeight: 30px
    letterSpacing: -0.3px
  headline-md:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 20px
    fontWeight: 700
    lineHeight: 26px
    letterSpacing: -0.2px
  title-lg:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 18px
    fontWeight: 600
    lineHeight: 24px
    letterSpacing: -0.1px
  title-md:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 16px
    fontWeight: 600
    lineHeight: 22px
    letterSpacing: 0px
  body-lg:
    fontFamily: "Inter"
    fontSize: 16px
    fontWeight: 400
    lineHeight: 24px
    letterSpacing: 0px
  body-md:
    fontFamily: "Inter"
    fontSize: 14px
    fontWeight: 400
    lineHeight: 20px
    letterSpacing: 0px
  body-sm:
    fontFamily: "Inter"
    fontSize: 12px
    fontWeight: 400
    lineHeight: 16px
    letterSpacing: 0.1px
  label-lg:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 14px
    fontWeight: 600
    lineHeight: 20px
    letterSpacing: 0.1px
  label-md:
    fontFamily: "Inter"
    fontSize: 12px
    fontWeight: 600
    lineHeight: 16px
    letterSpacing: 0.2px
  label-sm:
    fontFamily: "Inter"
    fontSize: 12px
    fontWeight: 600
    lineHeight: 14px
    letterSpacing: 0.3px
  numeric-lg:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 24px
    fontWeight: 700
    lineHeight: 30px
    letterSpacing: -0.3px
    fontFeature: '"tnum" 1'
  numeric-md:
    fontFamily: "Inter"
    fontSize: 16px
    fontWeight: 600
    lineHeight: 22px
    letterSpacing: 0px
    fontFeature: '"tnum" 1'
```

## Layout & Spacing

Designed for a **390x844 mobile viewport** using a fluid single-column layout on an **8px base spacing grid** (with a `4px` micro-step). Generous breathing room keeps financial summaries and tenant lists effortless to scan on the go.

- **Page Margins:** `16px` horizontal screen padding on mobile.
- **Card & Section Rhythm:** `16px` internal card padding (`card-pad`), `12px` vertical gap between list cards, and `24px` between major screen sections.
- **Touch Targets:** Every interactive control—buttons, list rows, filter chips, and bottom navigation items—must maintain a minimum **48dp (`48px`) touch target height**.
- **Navigation Shell:** Clear icon + label **4-item bottom navigation bar** anchored at the bottom with safe-area padding, highlighting the active destination in Deep Teal-Indigo (`#0F766E`) with a Soft Mint-Teal (`#E6F4F1`) indicator pill.

```yaml
spacing:
  xs: 4px
  sm: 8px
  md: 12px
  lg: 16px
  xl: 24px
  2xl: 32px
  page-margin: 16px
  card-pad: 16px
  touch-min: 48px
```

## Elevation & Depth

StayLynf uses **crisp low-contrast outlines paired with very soft elevation** rather than heavy drop shadows.

- **Cards & Containers:** Pure white (`#FFFFFF`) surface with a `1px solid #E6E9EF` border and a subtle ambient shadow (`0 1px 3px rgba(15, 23, 42, 0.04)`).
- **Floating & Bottom Navigation:** Pure white (`#FFFFFF`) surface with a `1px` top border (`#E6E9EF`) and a soft upward lift (`0 -2px 10px rgba(15, 23, 42, 0.04)`).
- **Avoid:** Heavy dark shadows, glassmorphism blurs over dense text, or nested bordered boxes inside cards.

## Shapes

A friendly, modern Material 3 geometry with consistent corner radii across all containers and controls:

- **Cards & Bottom Sheets:** `16px` (`16dp`) rounded corners (`rounded-lg`).
- **Buttons, Inputs & Search Bars:** `12px` (`12dp`) rounded corners (`rounded-md`).
- **Status Badges & Filter Chips:** Full pill shape (`9999px`, `rounded-full`).

```yaml
rounded:
  sm: 8px
  DEFAULT: 12px
  md: 12px
  lg: 16px
  xl: 24px
  full: 9999px
```

## Motion & Micro-interaction

Motion is crisp, tactile, and respectful of user attention:

- **Tap & State Feedback:** Instant `120ms` ease-out transitions on buttons, chips, and list rows.
- **Sheets & Drawers:** Bottom sheets and modals enter smoothly over `240ms` with a Material 3 decelerating curve (`cubic-bezier(0.2, 0, 0, 1)`) and exit in `160ms`.
- **Restraint:** Honor `prefers-reduced-motion`; animate only `transform` and `opacity` without decorative loops.

```yaml
motion:
  state-change:
    duration: 120ms
    delay: 0ms
    timingFunction: ease-out
  surface-enter:
    duration: 240ms
    delay: 0ms
    timingFunction: cubic-bezier(0.2, 0, 0, 1)
  surface-exit:
    duration: 160ms
    delay: 0ms
    timingFunction: cubic-bezier(0.3, 0, 1, 1)
```

## Voice & Content Strategy

- **Tone:** Warm, clear, and action-oriented—written for busy PG owners, wardens, and residents in India.
- **Capitalisation:** Sentence case for headings, buttons, and labels (e.g., `"Collect rent"`, `"Send reminder"`, `"Room 204 · Bed B"`).
- **Currency & Numbers:** Always format Indian Rupees with the `₹` symbol and Indian comma grouping where applicable (e.g., `₹8,500`, `₹1,24,000`), rendered with tabular numerals.
- **Action Labels:** Use concise verb-first labels (`"Add tenant"`, `"Mark paid"`, `"View ledger"`) rather than generic `"Submit"` or `"OK"`.

## Components

Component implementations live as individual HTML sticker sheet files in
`components/`. Each file contains the canonical, styled HTML components with
`<!-- COMPONENT: name -->` comment markers. Read each file before use.

- **Badge** → `@components/badge.html` — `badge-numeric`, `badge-dot`
- **Button** → `@components/button.html` — `button-primary`, `button-icon`, `button-with-icon`
- **Card** → `@components/card.html` — `card-elevated`, `card-action`, `card-interactive`, `card-interactive-2`
- **Input Field** → `@components/input-field.html` — `input-field-text`, `input-field-icon`
- **Typography** → `@components/typography.html` — `typography-display`, `typography-body`, `typography-label`
