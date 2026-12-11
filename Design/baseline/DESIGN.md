---
name: "SmartPark Sunny Mobility"
description: "Unified light-mode design system for SmartPark V4.2 across Control, Partner (Desktop & Mobile), Go, and Gate interfaces."
---

## Overview

SmartPark Sunny Mobility is an approachable, high-trust, light-mode product ecosystem designed for Vietnam's urban mobility and residential parking infrastructure. It serves a wide spectrum of users—from elderly drivers and young commuters on **SmartPark Go**, to household parking attendants and commercial operators on **SmartPark Partner**, to enterprise administrators, accountants, and support specialists on **SmartPark Control**.

The visual language is **Corporate & Modern with Warm Approachability**: crisp white elevated surfaces over a cool neutral canvas (`#F5F7FA`), anchored by authoritative **Primary Navy** (`#142D50`), energized by **Brand Yellow** (`#FFD43B`) for key mobility moments (SmartPass, entry/exit highlights), and driven by **Action Blue** (`#2563EB`) for primary interactive controls.

### Do's and Don'ts

- **Do** use natural, clear Vietnamese copy across all customer-facing and operator-facing interfaces.
- **Do** use the official SmartPark master logo assets (`images/smartpark-logo-mark.png` in sidebars/topbars/auth headers and `images/smartpark-logo-full.png` for wide horizontal lockups).
- **Do** use large touch targets (≥ 48px) on mobile and extra-large gate operation buttons (56–64px) for `XE VÀO` / `XE RA`.
- **Don't** use excessive gradients, glassmorphism (`backdrop-blur`), neon glows, or decorative animations that reduce legibility.
- **Don't** replace the SmartPark logo with a generic `P` letter.
- **Don't** invent assigned parking slots or floor maps; SmartPark manages capacity (`Tổng sức chứa`, `Đang đỗ`, `Đã đặt trước`, `Còn trống`).

## Colors

The palette preserves all SmartPark Sunny Mobility brand and semantic colors verbatim, paired with WCAG AA contrast-compliant foreground (`on-*`) tokens and subtle tonal containers for badges, hover states, and banners.

```yaml
colors:
  primary: "#142D50"
  on-primary: "#FFFFFF"
  primary-navy: "#142D50"
  on-primary-navy: "#FFFFFF"
  primary-navy-hover: "#1E3F6E"
  primary-tint: "#ECF0FF"
  on-primary-tint: "#142D50"

  brand-yellow: "#FFD43B"
  on-brand-yellow: "#142D50"
  yellow-tint: "#FFF0CA"
  on-yellow-tint: "#3C2F00"

  action-blue: "#2563EB"
  on-action-blue: "#FFFFFF"
  action-blue-hover: "#1D4ED8"
  action-tint: "#EEF0FF"
  on-action-tint: "#002A78"

  surface-bg: "#F5F7FA"
  on-surface-bg: "#0F172A"
  surface: "#FFFFFF"
  on-surface: "#0F172A"
  surface-subtle: "#EFF1F4"
  on-surface-subtle: "#44474E"

  border-default: "#E2E8F0"
  border-strong: "#CBD5E1"

  text-main: "#0F172A"
  text-secondary: "#64748B"

  success: "#15803D"
  on-success: "#FFFFFF"
  success-bg: "#DCFCE7"
  on-success-bg: "#14532D"

  warning: "#D97706"
  on-warning: "#0F172A"
  warning-text: "#B45309"
  warning-bg: "#FEF3C7"
  on-warning-bg: "#78350F"

  error: "#DC2626"
  on-error: "#FFFFFF"
  error-bg: "#FEE2E2"
  on-error-bg: "#7F1D1D"
```

## Typography

**Be Vietnam Pro** is used across all headline, title, body, and label roles for crisp Vietnamese diacritic legibility at every size. **JetBrains Mono** is paired for tabular figures, license plates (`29-B1 123.45`), SmartIDs (`SP-849201`), monetary amounts, and timestamps.

Icons: Lucide

```yaml
typography:
  page-title:
    fontFamily: "Be Vietnam Pro"
    fontSize: 28px
    fontWeight: 700
    lineHeight: 36px
    letterSpacing: -0.4px
  page-title-mobile:
    fontFamily: "Be Vietnam Pro"
    fontSize: 24px
    fontWeight: 700
    lineHeight: 32px
    letterSpacing: -0.25px
  section-title:
    fontFamily: "Be Vietnam Pro"
    fontSize: 20px
    fontWeight: 600
    lineHeight: 28px
    letterSpacing: -0.2px
  card-title:
    fontFamily: "Be Vietnam Pro"
    fontSize: 16px
    fontWeight: 600
    lineHeight: 24px
    letterSpacing: 0px
  body-lg:
    fontFamily: "Be Vietnam Pro"
    fontSize: 18px
    fontWeight: 400
    lineHeight: 28px
    letterSpacing: 0px
  body-md:
    fontFamily: "Be Vietnam Pro"
    fontSize: 16px
    fontWeight: 400
    lineHeight: 24px
    letterSpacing: 0px
  body-sm:
    fontFamily: "Be Vietnam Pro"
    fontSize: 14px
    fontWeight: 400
    lineHeight: 20px
    letterSpacing: 0px
  label-lg:
    fontFamily: "Be Vietnam Pro"
    fontSize: 16px
    fontWeight: 600
    lineHeight: 24px
    letterSpacing: 0px
  label-md:
    fontFamily: "Be Vietnam Pro"
    fontSize: 14px
    fontWeight: 600
    lineHeight: 20px
    letterSpacing: 0px
  label-sm:
    fontFamily: "Be Vietnam Pro"
    fontSize: 13px
    fontWeight: 500
    lineHeight: 18px
    letterSpacing: 0px
  mono-lg:
    fontFamily: "JetBrains Mono"
    fontSize: 20px
    fontWeight: 700
    lineHeight: 28px
    letterSpacing: 0.5px
  mono-md:
    fontFamily: "JetBrains Mono"
    fontSize: 14px
    fontWeight: 500
    lineHeight: 20px
    letterSpacing: 0px
```

## Layout & Spacing

Desktop applications (**Control** and **Partner Desktop**) use a persistent `280px` left sidebar (`72px` collapsed) paired with a fluid main workspace (`1280px`–`1920px`) and `24px` page padding. Mobile applications (**Partner Mobile** and **SmartPark Go**) use a single-column fluid layout (`360px`–`430px`) with `16px` horizontal gutters and a fixed bottom navigation bar.

```yaml
spacing:
  sp-1: 4px
  sp-2: 8px
  sp-3: 12px
  sp-4: 16px
  sp-5: 20px
  sp-6: 24px
  sp-8: 32px
  sp-10: 40px
  sp-12: 48px
```

## Elevation & Depth

Hierarchy relies on clean tonal separation (`surface-bg` `#F5F7FA` canvas beneath `surface` `#FFFFFF` cards), crisp `1px` `border-default` (`#E2E8F0`) outlines, and subtle ambient shadows (`0 1px 2px rgba(15, 23, 42, 0.05)`) for elevated cards and drawers. No glassmorphism or heavy drop shadows.

## Shapes

Consistent corner radii distinguish control density from featured cards:
- Small controls (badges, small buttons, checkboxes): `8px`
- Standard controls (inputs, standard buttons, dropdowns): `12px`
- Standard cards (KPI cards, data tables, panels): `16px`
- Mobile feature cards (SmartPass, Wallet, Quick Actions): `20px`
- Large featured cards / Bottom sheets / Modals: `24px`

```yaml
rounded:
  sm: 8px
  DEFAULT: 12px
  md: 12px
  lg: 16px
  xl: 20px
  2xl: 24px
  full: 9999px
```

## Motion & Micro-interaction

Motion is crisp, purposeful, and reduced-motion friendly. Interactive state changes (hover, focus, active) resolve in `120ms`; drawers and bottom sheets enter in `220ms` with deceleration. No decorative looping animations.

```yaml
motion:
  state-change:
    duration: 120ms
    delay: 0ms
    timingFunction: ease-out
  surface-enter:
    duration: 220ms
    delay: 0ms
    timingFunction: cubic-bezier(0.2, 0, 0, 1)
  surface-exit:
    duration: 150ms
    delay: 0ms
    timingFunction: cubic-bezier(0.3, 0, 1, 1)
```

## Voice & Content Strategy

- **Tone of voice:** Clear, reassuring, and respectful—written in natural Vietnamese (`Xe vào`, `Xe ra`, `Quét mã SmartPass`, `Nạp tiền vào ví`) without unnecessary English jargon.
- **Capitalisation:** Sentence case for headings, buttons, and form labels.
- **Action labels:** Verb-first, outcome-specific (`Xác nhận xe vào`, `Thu phí & cho xe ra`, `Tạo vé tháng`).
- **Numbers & dates:** `tabular-nums` for all currency (`150.000 ₫`), capacity (`24/120`), dates (`10/12/2026 14:30`), and license plates (`29-B1 123.45`).

## Components

Component implementations live as individual HTML sticker sheet files in
`components/`. Each file contains the canonical, styled HTML components with
`<!-- COMPONENT: name -->` comment markers. Read each file before use.

- **Alert** → `@components/alert.html` — `alert-info`, `alert-warning`, `alert-error`
- **Badge** → `@components/badge.html` — `badge-numeric`, `badge-dot`, `badge-status-success`, `badge-status-warning`, `badge-status-error`
- **Bottom Nav** → `@components/bottom-nav.html` — `bottom-nav-default`
- **Button** → `@components/button.html` — `button-primary`, `button-secondary`, `button-brand`, `button-destructive`, `button-primary-disabled`, `button-icon`, `button-with-icon`
- **Card** → `@components/card.html` — `card-elevated`, `card-action`, `card-interactive`, `card-interactive-2`
- **Confirmation Dialog** → `@components/confirmation-dialog.html` — `confirmation-dialog-default`
- **Drawer** → `@components/drawer.html` — `drawer-left`
- **Input Field** → `@components/input-field.html` — `input-field-text`, `input-field-error`, `input-field-icon`
- **Mobile Sheet** → `@components/mobile-sheet.html` — `mobile-sheet-default`
- **Modal** → `@components/modal.html` — `modal-standard`
- **Sidebar** → `@components/sidebar.html` — `sidebar-default`
- **Table** → `@components/table.html` — `table-standard`
- **Tabs** → `@components/tabs.html` — `tabs-horizontal`
- **Topbar** → `@components/topbar.html` — `topbar-default`
