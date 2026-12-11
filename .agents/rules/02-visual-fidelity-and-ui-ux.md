---
description: Visual fidelity to Stitch Version 22 (SmartPark Sunny Mobility), responsive layouts, and UI/UX accessibility rules.
trigger: model_decision
---

# Visual Fidelity (Stitch V22) & UI/UX Consistency

## Stitch Version 22 & Design System Fidelity
- Follow `Design/baseline/DESIGN.md` (*SmartPark Sunny Mobility — Design System*) and verified Stitch V22 prototypes (`Design/baseline/` & `Design/repaired/`).
- Canonical tokens:
  - Primary Navy `#142D50` (hover `#1E3F6E`), Brand Yellow `#FFD43B`, Action Blue `#2563EB` (hover `#1D4ED8`), Surface Background `#F5F7FA`, Surface `#FFFFFF`, Text Main `#0F172A`, Text Secondary `#64748B`, Success `#15803D`, Warning `#D97706`, Error `#DC2626`.
  - Typography: `Be Vietnam Pro` (UI/Vietnamese) and `JetBrains Mono` (plates, SmartID, currency with `tabular-nums`).
  - Icons: `lucide-react` / Lucide set.
- Do not redesign approved Stitch V22 interfaces unnecessarily. Preserve original Stitch screens; never delete or regenerate without explicit approval.

## Responsive & Accessibility Standards
- Mandatory viewport matrix:
  - Mobile (`Go`, `Partner Mobile`): `360x800`, `390x844`, `430x932`.
  - Desktop (`Control`, `Partner Desktop`, `Gate`): `1024x768`, `1280x800`, `1440x900`, `1920x1080`.
- Zero horizontal overflow (`scrollWidth <= clientWidth`) at all required viewports.
- Touch targets on mobile: minimum `44x44px` (`48px` preferred for primary actions).
- Every form control must have a programmatic label (`<label for>`, wrapping `<label>`, or `aria-label`/`aria-labelledby`); every icon-only button/link must have an accessible name.
- Every data-driven screen must handle **loading**, **empty**, **error**, and **offline** states cleanly in Vietnamese.
- Support senior-friendly accessibility (e.g. large-text toggle on `GO / U00`, high-contrast status badges combining color + clear text).
