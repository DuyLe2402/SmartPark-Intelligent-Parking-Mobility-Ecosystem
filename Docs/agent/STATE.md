# Persistent project state
Version: 1.6 | 2026-12-14
UTC Updated: 2026-12-14T17:40:00Z
Status: BACKEND_TEST_CHECK_COMPLETED_WITH_FINDINGS
Stage: backend foundation (Server/ on feat/backend-base-v4.2, untracked) verified against SRS V4.2
Branch: feat/backend-base-v4.2 (branched from feat/frontend-partner-go-v4.2 2d96be5)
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

4. Backend Foundation Test Check & Error Handling (`Server/` on `feat/backend-base-v4.2`):
   - Scope implemented: Flyway `V001..V008`, `identity` (`/api/v1/auth/*`, `/api/v1/me/profile`, `/api/v1/super-admin/system-overview`), `partner` (`/api/v1/partner/lots/{lotId}/workspace`, `/capacity`), `parking` (`ParkingOccupancyQueryAdapter`), `audit` (`AuditService`). Modules `residential`, `pricing`, `wallet`, `settlement` and remaining `V.6` APIs are not yet implemented.
   - Error Handling & Vietnamese Messages (`SRS V.6 / V.8`): Added canonical Vietnamese default messages to all 22 `ErrorCode` entries, expanded `GlobalExceptionHandler` (missing param/header, type mismatch, unreadable JSON, `405`, `415`, `404`, concurrency/integrity `409`, DB/dependency `503`, `401`/`403`/`500` without internal leaks), and Vietnamese `@Size` messages in `AuthDtos`.
   - Blocker adjusted in `V001__identity_grants_lot.sql`: replaced PG15-only `UNIQUE NULLS NOT DISTINCT` with PG14+ partial unique indexes (`uq_user_roles_platform`, `uq_user_roles_lot`).
   - Added 6 unit test suites + 1 extended integration test suite (`BackendSecurityAndContractIntegrationTest.java`):
     - Unit test & `mvn validate` run (`mvn.cmd validate test -o "-Dtest=*UnitTest,DomainInvariantsTest"`): **33/33 PASS** (`CommonApiAndHandlerUnitTest` 3, `CommonConfigUnitTest` 4, `DomainEdgeCasesUnitTest` 5, `DomainInvariantsTest` 5, `JwtAndFilterUnitTest` 3, `SecurityAndAuthorizationUnitTest` 5, `AuditServiceUnitTest` 1, `IdentityUnitTest` 5, `PartnerAndParkingUnitTest` 2).
     - Full integration run (`27` tests before final `ErrorCode`/`GlobalExceptionHandler` unit additions): **23 PASS, 4 FAIL** in `BackendSecurityAndContractIntegrationTest` confirming 4 open defects in original Java code (user enumeration `403` before password check on suspended account [`FR-M1-04`], Control 2FA wrong `totpCode` missing 5-attempt lockout [`FR-M1-06`], concurrent `/auth/refresh` race `[200, 200]` [`BE-03`], and suspended user JWT not invalidated in `AuthSessionVerifierImpl` [`BE-03`]).

Next action:
- Fix the 4 verified auth/security defects in `AuthService.java`, `AuthSessionRepository.java`, and `AuthSessionVerifierImpl.java`, rerun full `mvn test` until all unit + integration tests pass, then implement remaining SRS V4.2 backend modules (`BE-05..BE-11`, `V.6` APIs, Redis, and `IT41-01..IT41-08`).
