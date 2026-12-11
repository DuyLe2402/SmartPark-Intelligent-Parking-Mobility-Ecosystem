# Persistent project state
Version: 1.5 | 2026-12-11
UTC Updated: 2026-12-11T07:26:00Z
Status: READY_FOR_REVIEW (All 3 Frontend Portals implemented & verified: Control, Partner, Go)
Stage: frontend implementation complete (MVP UI matching Stitch V22 Sunny Mobility; awaiting PR review & Backend phase)
Branch: feat/frontend-partner-go-v4.2 (branched from feat/frontend-control-v4.2 79c9c66)
Baseline main: c3f75c8f3e6c4efb2e8adaaf1a4ab3b2155fe668
Prior review branches:
- review/design-acceptance-v4.2 (9296876)
- chore/agent-skill-bootstrapping (e95d8b6)
- feat/frontend-control-v4.2 (79c9c66)

Sources:
- SmartPark_SRS_V4.2_Hop_nhat.docx (SHA-256: 5201A2ECDE6DF1C9A63D9AAB7996E172B9610A2896C4595B19857634D263F839)
- SmartPark_Ke_hoach_V4.1_Giu_form_cu.xlsx (SHA-256: 1D5F427F8F353C6E073268BC613B4B7EA1AF515B24DFA71A919238ABEBD4CC30)
- Stitch V22 Design Baseline: 17636248692935966533 (Design/baseline/ & Design/repaired/)

Completed across all 3 Frontend Portals (Client/ pnpm monorepo + @smartpark/ui):
1. SmartPark Control (Client/apps/control — port 3001, Shell A Desktop + 13 nav sections + /login):
   - Aligned 1:1 with Stitch V22 (real logo, 280px Primary Navy sidebar with search & account footer, topbar search + role selector + bell badge, Export Daily Report modal, 4 KPIs, filterable Network Capacity table, Login 2FA + Forgot Password dialog; zero technical SRS tags on UI).
   - Quality Gates: tsc 0 | lint 0 | next build 17/17 | Playwright E2E (node scripts/test-control-e2e.js): 14 routes x 56 viewport checks + 6/6 E2E/RBAC cases PASS (Docs/audit/control-e2e-results.json).
2. SmartPark Partner (Client/apps/partner — port 3002, Shell C Desktop + Shell D Mobile Bottom Nav + G01/G02):
   - 12 routes: /, /operations, /residents, /finance, /services, /staff, /settings, /devices, /support, /login, /gate/simulator, /gate/display.
   - Enforces Desktop Full vs Desktop Lite mode, duplicate active plate guard, capacity = 0 guard, strict 2-step PAID !== EXITED gate exit, evidence capture, assisted top-up, offline emergency queue, and G01/G02 Gate views; zero technical SRS tags on UI.
   - Quality Gates: tsc 0 | lint 0 | next build 15/15 | Playwright E2E (node scripts/test-partner-e2e.js): 12 routes x 60 viewport checks (390 + 1024/1280/1440/1920) + 5/5 E2E cases PASS (Docs/audit/partner-e2e-results.json).
3. SmartPark Go (Client/apps/go — port 3003, Shell E Mobile-first max-w-430px):
   - 10 routes: /, /discover, /smartpass, /offline-voucher, /wallet, /topup, /payment, /booking, /profile, /login.
   - Enforces senior-friendly A+ large text toggle (>=44x44px), Active/Idle session switch, SmartPass QR refresh + Find My Car note, 4-state Offline Exit Voucher, Wallet Auto-Pay + Napthe.vn-style quick top-up, and Session Payment with explicit PAID !== EXITED notice; zero technical SRS tags on UI.
   - Quality Gates: tsc 0 | lint 0 | next build 13/13 | Playwright E2E (node scripts/test-go-e2e.js): 10 routes x 30 viewport checks (360/390/430) + 5/5 E2E cases PASS (Docs/audit/go-e2e-results.json).

Next action:
- Human owner reviews all 3 live portals (Control :3001, Partner :3002, Go :3003) and PR on feat/frontend-partner-go-v4.2; upon approval, proceed to Backend phase (Spring Boot Java 21 modular monolith, PostgreSQL, Redis, Flyway) and live API integration.
