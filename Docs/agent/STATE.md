# Persistent project state

Version: 2.0 | 2026-12-15
UTC Updated: 2026-12-16T06:46:00Z
Status: FULL_BACKEND_73_OF_73_AND_ALL_3_PORTALS_VERIFIED_LIVE
Stage: Resolved all 3 remaining AuthService security defects (FR-M1-04 no user enumeration on suspended accounts, FR-M1-06 5-attempt 2FA lockout + audit, BE-03 PESSIMISTIC_WRITE FOR UPDATE concurrent refresh race protection); FULL Backend suite 73/73 PASS (0 failures, 0 errors, 0 skipped) + Control/Partner/Go all live verified
Branch: feat/backend-base-v4.2 (latest pushed commit 36f7607; local commit 2dd14a1; dedicated Control DTO refactoring uncommitted awaiting user approval)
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

5. Frontend S15, G01, G02 Full Upgrade (`Client/apps/control` & `Client/apps/partner`):
   - Upgraded `Control /postpaid` (`S15`): KPI summary, search & status filter tabs, CSV export with audit, right detail panel with custom VND limit adjustment + mandatory reason + non-debt-erasing warning (`BE-10`), lock/unlock credit, and repayment/audit history.
   - Upgraded `Partner /gate/simulator` (`G01`): lot & lane selector, entry/exit toggle, SmartPass QR & ALPR sharp/blurry simulation, 2-step atomic entry (hold -> confirm) & 2-step exit (`PAID != COMPLETED`), optional `AUTO_BARRIER` toggle, live `CapacityBar`, offline queue & real-time event log.
   - Upgraded `Partner /gate/display` (`G02`): high-contrast landscape kiosk with 4 states (Auto-Pay, VietQR, Monthly Pass, Gate Exception), live remaining capacity, and strict `FR-M4-09` privacy compliance (zero personal info displayed).
   - Quality Gates PASS: `tsc --noEmit` 0 errors | `next lint` 0 errors | `next build` Control `17/17` & Partner `15/15` | Playwright E2E Control `14 routes x 56 vp + 6/6 E2E PASS` & Partner `12 routes x 60 vp + 5/5 E2E PASS` (`0 failures`).

6. Feature F00A Completed 100% (4/4 tasks DONE — `T001`, `T002`, `UI-01`, `V31-01`):
   - Policy Baseline (`Docs/agent/DECISIONS.md`): Recorded explicit PO-authorized `[SANDBOX_DEMO]` defaults for `D01..D04`, `D-V3-01/03/04`, `D-V4-01..05`, `D-V41-03/04` (marked sandbox-only, never production financial sign-off).
   - Backend `V31-01` (`S49`/`A42`/`BE-04`):
     - Added `LotCapabilityGovernanceService`, `ControlLotGovernanceController` (`GET`/`PATCH /api/v1/super-admin/lots/{lotId}/capabilities`), Partner capability endpoints in `PartnerWorkspaceController` (`GET`/`PATCH /api/v1/partner/lots/{lotId}/capabilities`), atomic conditional `LotRepository.updateConfigAtomically(...)`, `LotCapabilityEntity` mutators, and Vietnamese validation DTOs in `PartnerWorkspaceDtos`.
     - Enforces `ETag`/`If-Match` optimistic locking (`409 VERSION_CONFLICT`), strict portal/role RBAC & `lot_id` isolation (`IT41-02`: `GUARD` -> `403`, `MANAGER` read-only, Partner `OWNER` cannot change `lotType`, Control `SYS_SUPPORT` read-only, `SYS_ACCOUNTANT` -> `403`, `SYS_ADMIN` full governance), canonical 13-capability allowlist (`422 VALIDATION_ERROR`), append-only `audit_logs` with before/after & mandatory reason, and non-destructive capability toggles leaving active `parking_sessions` intact.
   - Frontend `V31-01` (`A42` & `S49`):
     - Upgraded `Client/apps/partner/src/app/settings/page.tsx` (`A42`) and `Client/apps/partner/src/components/PartnerContext.tsx`: 13 capability toggles, mode/UI preset selector, config version tracking, `OWNER`-only guard, mandatory reason, non-destructive safety banner, and change history.
     - Upgraded `Client/apps/control/src/app/lots/page.tsx` (`S49`): interactive lot model/mode/preset/13-capability governance panel with `SYS_ADMIN`-only mutations, `SYS_SUPPORT` read-only, `SYS_ACCOUNTANT` blocked, live `appendAuditLog("S49", ...)`, preserving `E2E-CTL-02` sessions table.
   - Verification Evidence (2026-12-15):
     - Backend unit tests (`mvn test -o "-Dtest=*UnitTest,DomainInvariantsTest"`): **34/34 PASS** (0 failures, 0 errors).
     - Backend PostgreSQL integration tests (`mvn test -o "-Dtest=LotCapabilityGovernanceIntegrationTest,SmartParkBackendBaseIntegrationTest"`): **7/7 PASS** (`LotCapabilityGovernanceIntegrationTest` 2/2 + `SmartParkBackendBaseIntegrationTest` 5/5).
     - Frontend quality gates: Partner `tsc 0 | lint 0 | build 15/15 | Playwright 12 routes x 60 vp + 5/5 E2E PASS`; Control `tsc 0 | lint 0 | build 17/17 | Playwright 14 routes x 56 vp + 6/6 E2E PASS`.
   - Plan Workbook Status: Validated updated workbook (`V31-01` = `Hoàn thành` 100%, `F00A` = `Hoàn thành` 4/4 = 100%, `Tính năng hoàn thành = 1`, Week 1 = `13/24 = 54.17%`, Overall = `13/71 = 18.31%`) built at scratch `SmartPark_Ke_hoach_V4.1_updated.xlsx` (all 25 XML/rels valid), pending overwrite into `SmartPark_Ke_hoach_V4.1_Giu_form_cu.xlsx` once Microsoft Excel closes the open file (`WinError 32`).

7. Dual Skills Ecosystem Integration (`Superpowers` + `Matt Pocock Skills` on Google Antigravity IDE):
   - **Superpowers (`obra/superpowers`):** Installed via official Antigravity Marketplace plugin (`antigravity-plugins-partners/plugin/superpowers`, 15 skills at `C:\Users\BaDuy\.gemini\config\plugins\superpowers\skills\`). Removed the 6 duplicate local copies from `.agents/skills/` (`receiving-code-review`, `requesting-code-review`, `systematic-debugging`, `test-driven-development`, `verification-before-completion`, `writing-plans`).
   - **Matt Pocock Skills (`mattpocock/skills` commit `665a2d04a818b88e57e5f535f958794134857c25`):** Installed 12 verified, conflict-free skills verbatim into `.agents/skills/` (`grill-me`, `grilling`, `to-questionnaire`, `writing-for-agents`, `wayfinder`, `research`, `to-spec`, `to-tickets`, `domain-modeling`, `codebase-design`, `improve-codebase-architecture`, `retro`). Excluded 27 overlapping/unselected/in-progress/misc skills.
   - **Total Active Unique Skills:** 46 (`31` workspace skills in `.agents/skills/` + `15` Superpowers plugin skills), `0` duplicates, `0` business code files modified.
   - **Governance Updated:** `AGENTS.md`, `Docs/agent/QUALITY_GATES.md` (8 Gates + 7 verification states), and `Docs/agent/SKILL_MANIFEST.json`.

8. Full-Stack Backend ↔ Frontend Live Integration & Rich Dev Dataset (`Server/` + `Client/`):
   - **Rich Dev Seed (`DevSeedRunner.java`):** Expanded to 14 synthetic users across all 8 SRS roles, 6 lots covering all 6 `lot_type` values, 6×13 capabilities, 12 gates, 10 tariffs, 10 vehicles, 14 parking sessions (`ACTIVE`/`AWAITING_PAYMENT`/`PAID`/`COMPLETED`/`EXCEPTION`), 3 confirmed reservations + 3 `HELD` capacity holds, 6 wallets (`ACTIVE`/`OVERDUE`/`SUSPENDED`), 14 append-only `wallet_transactions`, and 8+ `audit_logs`.
   - **New Live Backend APIs (`Server/`):**
     - Public: `GET /api/v1/public/lots` (`PublicLotsController`).
     - Control: `GET /super-admin/lots`, `/sessions`, `/postpaid`, `PATCH /super-admin/postpaid/{userId}` (`BE-10` non-debt-erasing + audit), `GET /super-admin/audit-logs`, `/customers` (`ControlOperationsController` & `ControlOperationsService`).
     - Partner: `GET /partner/lots`, `GET /partner/lots/{lotId}/sessions`, `POST .../entry`, `POST .../pay` (Step 1), `POST .../exit` (Step 2 `PAID !== EXITED`) (`PartnerParkingController` & `PartnerParkingService`).
     - Go: `GET /me/dashboard`, `POST /me/wallet/topup`, `POST /me/sessions/{id}/pay`, `POST /me/reservations` (`GoCustomerController` & `GoCustomerService`).
   - **Frontend Integration (`@smartpark/ui` + 3 Apps):**
     - Added shared typed API client `Client/packages/ui/src/api-client.ts` and same-origin Next.js server proxies `app/api/backend/[...path]/route.ts` in `control`, `partner`, and `go` (zero CORS issues, zero console errors when backend offline in isolated E2E).
     - Wired `RoleContext`, `Control /`, `/lots` (`S49` live `If-Match`/`ETag`), `/postpaid` (`S15`), `PartnerContext`, `Partner /settings` (`A42` live `If-Match`/`ETag`), `GoContext`, `Go /discover`, and `Go /booking`.
   - **Verification Evidence (2026-12-15):**
     - Backend unit tests: **34/34 PASS** (`0` failures, `0` errors).
     - Frontend quality gates: `tsc --noEmit` 0 | `next lint` 0 | `next build` PASS (`Control 17/17`, `Partner 15/15`, `Go 13/13`) | Playwright E2E PASS (`Control`, `Partner`, `Go` — exit code 0).
     - Live full-stack smoke test via frontend proxies (`:3001/:3002/:3003 -> :8080 -> PG14 :5432`): Control `6 lots / 14 sessions / 6 postpaid / 18 audit logs`, Partner `3 lots / 5 sessions / ETag="3"`, Go `6 public lots / Nguyễn Minh An / 450.000đ / 2 vehicles / 3 sessions / 4 txns`.

   - **Live Full-Stack CRUD Expansion (7 thêm nhóm ghi/sửa thật vào PostgreSQL):**
     - **Control:** `GET/PATCH /super-admin/partners` (duyệt/tạm ngưng/kích hoạt đối tác), `GET/PATCH /super-admin/kyc-vehicles` (duyệt/từ chối KYC xe), `GET/POST /super-admin/settings/maintenance` (bật/tắt chế độ bảo trì `system_settings` versioned) — nối thật vào `/partners`, `/customers`, `/settings`.
     - **Partner:** `GET/POST /partner/lots/{lotId}/residents` + `POST .../billing/{id}/collect`, `GET/POST/PATCH /services`, `GET/POST/PATCH /staff` (`PartnerCrudController` & `PartnerCrudService`) — nối thật vào `/residents`, `/services`, `/staff`.
     - **Go:** `POST /me/vehicles`, `PATCH /me/vehicles/{id}/theft-lock`, `DELETE /me/vehicles/{id}` — nối thật vào `/profile`.
     - **DevSeedRunner:** Thêm `5 pass_plans`, `4 residential_units`, `4 resident_profiles`, `4 resident_vehicle_links`, `4 monthly_passes`, `4 resident_billing_items`, `system_settings` (`PLATFORM_MAINTENANCE`), 1 bãi `PENDING` & 2 xe KYC `PENDING`.
     - **Verification (2026-12-15):** Backend `34/34` unit tests PASS; Frontend `tsc` 0 | `lint` 0 | `next build` PASS cả 3 app; Playwright E2E **36 routes × 146 viewport + 16/16 E2E PASS (0 failures)**; Live smoke probe qua proxy `:3001/:3002/:3003 -> :8080 -> PG14` PASS cả 7 nhóm CRUD.

9. Sticky Sidebars, Pure-Live Client Cleanup & Postman API Test Suite (2026-12-15):
   - **Sticky Desktop Sidebars:** Updated `ControlShell.tsx` and `PartnerShell.tsx` `<aside>` from `min-h-screen` to `sticky top-0 hidden h-screen w-[280px] shrink-0 flex-col overflow-hidden` so desktop navigation stays pinned while scrolling main content (verified `CONTROL_STICKY_SIDEBAR=True`, `PARTNER_STICKY_SIDEBAR=True`).
   - **Removed All Old Hardcoded Client Datasets (0 legacy patterns remaining):**
     - Control: removed `INITIAL_PARTNERS`, `INITIAL_LOTS`, `INITIAL_SESSIONS`, `INITIAL_POSTPAID_ACCOUNTS`, `INITIAL_AUDIT_LOGS`, `KEY_LOTS`, `INITIAL_KYC`, `INITIAL_HISTORY`, `buildInitialGovernance`, and old `SP-849201` across `mock-data.ts`, `RoleContext.tsx`, `page.tsx`, `finance`, `partners`, `customers`, `postpaid`, `lots`, `support`.
     - Partner: removed `INITIAL_LOTS` (`LOT-CG01`/`LOT-AP01`), `INITIAL_SESSIONS` (`SES-901..903`), `INITIAL_ROOMS`, `INITIAL_SERVICES`, `INITIAL_STAFF`, `INITIAL_GOVERNANCE_BY_LOT`, `INITIAL_HISTORY`, and old `SP-849201` across `PartnerContext.tsx`, `residents`, `services`, `staff`, `settings`, `finance`, `gate/simulator`, `gate/display`.
     - Go: removed `INITIAL_TX`, fake balances (`345000`/`25000`), `LOCAL-V1`, `FALLBACK_LOTS`, hardcoded booking options, and `SP-849201`/`#SES-901` across `GoContext.tsx`, `GoShell.tsx`, `page.tsx`, `discover`, `booking`, `smartpass`, `payment`, `offline-voucher`, `profile`.
     - Regex scan verified `CLEAN: 0 old mock patterns found`.
   - **Postman Test Suite (`Docs/postman/`):**
     - `Docs/postman/SmartPark_V4.2_Full_API.postman_collection.json`: Postman v2.1.0, 6 folders, 54 requests covering Health/Public, Auth (all 3 portals + auto-saving JWTs), Control, Partner, Go, and Negative RBAC/If-Match/401 tests with automatic collection variable chaining (`controlToken`, `partnerOwnerToken`, `goToken`, `ETag`, created IDs).
     - `Docs/postman/SmartPark_Local_Dev.postman_environment.json`: 15 local dev environment variables (`http://localhost:8080`, dev accounts, seeded UUIDs).
   - **Verification Evidence (2026-12-15):**
     - `tsc --noEmit` (0 errors) + `next lint` (0 errors) + `next build` PASS on all 3 apps (`control 17/17`, `partner 15/15`, `go 13/13`).
     - Live HTTP probe: `200` on `:8080/actuator/health`, `:3001/lots`, `:3002/settings`, `:3003/discover`, `:3003/api/backend/api/v1/public/lots` (`LIVE_PUBLIC_LOTS_COUNT=6`).
     - Note: Isolated sandbox Playwright E2E scripts (without live `:8080`) are expected to render empty states now that client-side mock fallbacks were removed by user request.

10. Independent Split-Pane Desktop Layout Fix (2026-12-15):

- Root cause: `html, body { overflow-x: hidden; }` in `globals.css` disabled `position: sticky` in Chrome/Edge, and both columns shared document scroll.
- Fix: Switched `overflow-x: hidden` -> `overflow-x: clip` in Control/Partner `globals.css`; locked desktop shell to `xl:h-screen xl:overflow-hidden` (`ControlShell.tsx`) and `lg:h-screen lg:overflow-hidden` (`PartnerShell.tsx`) with `<aside>` (`h-full overflow-hidden`, internal `<nav className="min-h-0 flex-1 overflow-y-auto">`) completely independent from right `<main className="min-h-0 flex-1 ... overflow-y-auto">`.
- Verified: `tsc --noEmit` 0 | `next lint` 0 | `next build` PASS (`control 17/17`, `partner 15/15`), live `:3001` & `:3002` restarted and probed (`CONTROL_SPLIT_SHELL=True`, `PARTNER_SPLIT_SHELL=True`).

 1. SmartPark Control Full 13-Center Implementation + Independent Backend Audit & Refactoring (2026-12-15):

- **Audit Report:** `Docs/audit/control-backend-audit-v4.2.md` (before/after P0/P1/P2 findings, evidence, and remaining infra limitations).
- **Database Migration (`V009__control_audit_hardening.sql`):** Added `users.must_change_password`, `uq_lots_name_address_lower`, `promotions.title`, truthful `devices` telemetry/pending-command columns, `uq_operation_incidents_open_device`, and `settlements.idempotency_key` + indexes.
- **Refactored God Service -> 12 Domain Application Services (`com.smartpark.modules.control.application`):**
     `PartnerManagementService`, `CapacityManagementService`, `CustomerManagementService`, `ControlStaffService`, `FinanceSettlementService`, `PaymentConfigurationService`, `PostpaidManagementService`, `SupportDisputeService`, `MarketingLoyaltyService`, `DeviceMonitoringService`, `SecuritySessionService`, `PlatformPolicyService` (+ `ControlCredentialSupport`), removing legacy `ControlCenterService.java` and fixing `AuthSessionVerifierImpl` to reject `SUSPENDED` users immediately.
- **Control UI Upgraded across all 13 Business Centers (`Client/apps/control`):** Live global search & live alert bell in `ControlShell.tsx`; full live CRUD synced to hardened Backend DTOs across `/partners`, `/lots`, `/customers`, `/staff`, `/finance`, `/payments`, `/postpaid`, `/support`, `/marketing`, `/monitoring`, `/security`, `/settings`.
- **Verification Evidence (2026-12-15):**
  - Backend Unit Tests (`*UnitTest,DomainInvariantsTest`): **39/39 PASS** (0 failures, 0 errors).
  - Backend Real PostgreSQL 14 Integration Tests (`ControlCenterAuditIntegrationTest` 8/8, `DatabaseSchemaIntegrityIntegrationTest` 4/4, `LotCapabilityGovernanceIntegrationTest` 2/2, `SmartParkBackendBaseIntegrationTest` 5/5): **19/19 PASS** (0 failures, 0 errors).
  - Frontend Control Quality Gates: `tsc --noEmit` 0 | `next lint` 0 | `next build` PASS (`17/17`).
- **Known Remaining Non-Production / Infra Items (not claimed Production Ready):** No physical ALPR/barrier hardware telemetry (`NO_HARDWARE_TELEMETRY`); no real bank reconciliation API or SMTP/SMS delivery for random temporary onboarding passwords (`BLOCKED_INFRA_SMTP_SMS`). (All 3 `AuthService.java` security defects `FR-M1-04`, `FR-M1-06`, `BE-03` have now been resolved and verified 73/73 PASS on 2026-12-16.)

 1. Package-by-Feature Refactoring of `modules/control/` (12 Domain Vertical Slices + `shared/`, 2026-12-15):

- Replaced the monolithic `ControlCenterController` and flat `api/` + `application/` folders with 12 self-contained feature packages under `Server/src/main/java/com/smartpark/modules/control/`:
     `partner/`, `capacity/`, `customer/`, `staff/`, `finance/`, `payment/`, `postpaid/`, `support/`, `marketing/`, `monitoring/`, `security/`, `policy/` + `shared/` (`ControlCredentialSupport`, `ControlHttpHeaderSupport`).
- Each feature folder contains its own thin REST Controller, Domain Application Service, and standalone DTO records separated cleanly into `dto/request/`, `dto/response/` (plus `dto/common/` in `payment/` for shared gateway/denomination configs) — **12 Controllers + 12 Services + 39 standalone DTO records + 2 shared utilities**.
- Preserved 100% of all 26 `/api/v1/super-admin/**` routes, HTTP methods, `If-Match`/`ETag`/`Idempotency-Key` headers, and JSON contracts (`0` breaking changes with `Client/packages/ui/src/api-client.ts`).
- Verification Evidence (2026-12-15): `mvn clean test` (133 main + 16 test files) Unit Tests **39/39 PASS**; Real PostgreSQL 14 Integration Tests **19/19 PASS** (**58/58 PASS**, `0` failures, `0` errors).
  - Added complete manual Postman test guide: `Docs/postman/POSTMAN_BACKEND_TEST_GUIDE.md` covering all 72 live Backend endpoints across Health/Public, Auth, Control (13 centers), Partner, Go, plus 16 negative RBAC/idempotency/concurrency/validation test cases.
  - Fixed Control auth token expiry & real login flow (`RoleContext.tsx`, `login/page.tsx`, `api/backend/[...path]/route.ts`, `packages/ui/src/api-client.ts`): forwarded `Cookie`/`Set-Cookie` through Next.js proxy, added silent `401` refresh/re-auth retry + 8-minute keep-alive before 600s JWT TTL, wired `/login` directly to real `POST /api/v1/auth/login`, verified `tsc 0 | lint 0 | next build 17/17 PASS`.

- Created 12 dedicated DTO files under `Server/src/main/java/com/smartpark/modules/control/api/dto/` (`PartnerManagementDtos`, `CapacityManagementDtos`, `CustomerManagementDtos`, `ControlStaffDtos`, `FinanceSettlementDtos`, `PaymentConfigurationDtos`, `PostpaidManagementDtos`, `SupportDisputeDtos`, `MarketingLoyaltyDtos`, `DeviceMonitoringDtos`, `SecuritySessionDtos`, `PlatformPolicyDtos`).
- Removed all inner DTO `record`s from the 12 domain services in `com.smartpark.modules.control.application` (`0` remaining inner DTOs).
- Moved `ControlCenterController.java` from `com.smartpark.modules.partner.api` to `com.smartpark.modules.control.api`, keeping all `/api/v1/super-admin/**` routes and JSON contracts 100% backward-compatible.
- Updated `ControlDomainServicesUnitTest.java` to use the dedicated DTO classes.
- Verification Evidence (2026-12-15): `mvn clean test` Unit Tests **39/39 PASS**; Real PostgreSQL 14 Integration Tests **19/19 PASS** (**58/58 PASS**, `0` failures, `0` errors).

 1. SmartPark Partner (Bãi xe) Full Audit, Package-by-Feature Refactoring & Live Full-Stack Upgrade (2026-12-16):

- **Two-Factor Gate Exit Security (`V010__gate_qr_security_and_ticket_code.sql`, `FR-M1-08`, `FR-M3-04`, `FR-M3-05`):**
  - Added `POST /api/v1/me/smartpass-qr` (60s single-use anti-replay SHA-256 hashed SmartPass QR in `smartpass_qr_tokens`) + `ticket_qr_code` issued on `recordEntry` for guest vehicles.
  - Enforced strict 2-factor exit checks in `PartnerParkingService.markSessionPaid` & `confirmSessionExit`: blocks `vehicles.theft_locked = TRUE` (`403`), enforces `exitPlate == entryPlate` (`422`), enforces valid single-use SmartPass QR / guest ticket QR (anti-replay `409`) or audited `manualOverrideReason` (>=10 chars).
  - Wired live 60s SmartPass QR in `Client/apps/go/src/app/smartpass/page.tsx` and 2-factor Gate Exit Console (Plate + QR + Theft-Lock banner + override) in `Client/apps/partner/src/app/operations/page.tsx`.
  - Verified: Backend **63/63 PASS** (39 Unit + 24 Real PG14 Integration incl. `PartnerModuleIntegrationTest` 5/5); Frontend Partner `15/15` & Go `13/13` `tsc` + `next build` PASS.

- **Backend Package-by-Feature (`Server/src/main/java/com/smartpark/modules/partner/`):**
  - Replaced `PartnerCrudController`/`PartnerCrudService` with 6 clean feature modules (each with thin Controller, Service, and `dto/request` + `dto/response`): `resident/`, `serviceplan/`, `staff/`, `finance/`, `device/`, `support/`.
  - Fixed P0/P1 defects: removed hardcoded `"SmartPark@2026"` staff password (now 16-char `SecureRandom` + `must_change_password=TRUE`), revoked active `PARTNER` sessions on staff suspend, dynamic `YearMonth` resident billing period + advisory lock, per-vehicle-type `FOR UPDATE` capacity lock & `lots.status = 'ACTIVE'` guard & `FOR UPDATE` 2-step exit in `PartnerParkingService`.
  - Implemented 3 new live DB features: Partner Finance & Idempotent Assisted Top-Up (`GET /finance`, `POST /finance/assisted-topup` with shift binding + wallet lock + append-only `wallet_transactions`), Truthful Partner Devices (`GET /devices`, `POST /devices/{id}/action`), and Cross-Portal Partner Support (`GET/POST /support` escalated to Control Disputes).
- **Frontend SmartPark Partner (`Client/apps/partner/` — port 3002):**
  - Fixed 10-minute JWT expiry via `authedFetch` silent `401` refresh/re-auth + 8-minute keep-alive in `PartnerContext.tsx`, cookie `Path=/api/backend/api/v1/auth` rewrite in proxy `route.ts`, and real `POST /api/v1/auth/login` in `login/page.tsx`.
  - Replaced all remaining hardcoded mock data in `/finance`, `/devices`, and `/support` with 100% live PostgreSQL data & mutations.
- **Verification Evidence (2026-12-16):**
  - Backend Unit Tests: **39/39 PASS**; Real PostgreSQL 14 Integration Tests: **23/23 PASS** (`PartnerModuleIntegrationTest` 4/4 + `ControlCenterAuditIntegrationTest` 8/8 + `DatabaseSchemaIntegrityIntegrationTest` 4/4 + `LotCapabilityGovernanceIntegrationTest` 2/2 + `SmartParkBackendBaseIntegrationTest` 5/5) → **62/62 PASS**.
  - Frontend Partner Quality Gates: `tsc --noEmit` **0** | `next lint` **0** | `next build` **15/15 PASS**.
- Updated `Docs/postman/POSTMAN_BACKEND_TEST_GUIDE.md` with all 6 new Partner endpoints.
- **Per-Lot Role Isolation Hardening (`Client/apps/partner` — `PartnerContext.tsx`, `PartnerShell.tsx`, `login/page.tsx`):**
  - Removed simulated topbar role-switcher `<select>` and hardcoded `PARTNER_PROFILES`; displayed real authenticated user name, `smartId`, and read-only per-lot role badge (`grants.find(g => g.lotId === selectedLotId)?.role`).
  - Fixed session refresh (`POST /api/v1/auth/refresh` via HttpOnly cookie) so logging in as any Alpha/Beta user persists that exact user instead of defaulting back to `owner.alpha`; wired real `POST /api/v1/auth/logout`.
  - Added Alpha-cluster (`owner.alpha`, `manager.alpha`, `guard.alpha`) and Beta-cluster (`owner.beta`, `guard.beta`) accounts to `/login` for direct cross-lot isolation testing.
  - Verified: Partner `tsc --noEmit` 0 | `next lint` 0 | `next build` **15/15 PASS**; live probe on `:3002/api/backend/`: `owner.alpha` (3 Alpha lots, `CROSS_BETA=403`), `owner.beta` (3 Beta lots, `CROSS_ALPHA=403`, `REFRESH_USER=Lê Thị Mai`), `guard.beta` (1 lot `Chung cư Mini An Phát`, `CROSS_ALPHA=403`, `GUARD_CREATE_STAFF=403`).

 1. SmartPark Go (Ứng dụng Tài xế) Full Audit, Standalone DTOs & 100% Live Upgrade (2026-12-16):
    - **Backend (`Server/src/main/java/com/smartpark/modules/wallet/`):**
      - Extracted 13 standalone request/response DTOs into `modules/wallet/dto/request/` (6) and `modules/wallet/dto/response/` (7) + added `@Valid` on `GoCustomerController`.
      - Hardened `GoCustomerService`: `Idempotency-Key` + server-calculated `bonus_balance` on `POST /api/v1/me/wallet/topup`, `Idempotency-Key` on `POST /api/v1/me/sessions/{id}/pay`, per-vehicle-type `FOR UPDATE` capacity lock + active-lot check + duplicate confirmed reservation guard (`409`) on `POST /api/v1/me/reservations`.
      - Added 3 persistent live endpoints: `PATCH /api/v1/me/wallet/auto-pay`, `PATCH /api/v1/me/sessions/{id}/note`, and `DELETE /api/v1/me/reservations/{id}` (releases `capacity_holds` -> `RELEASED`).
      - Added `GoModuleIntegrationTest.java` (real PG14, 2/2 PASS).
    - **Frontend (`Client/apps/go/` — port 3003):**
      - Upgraded `GoContext.tsx` with `authedFetch` (silent 401 refresh + 8-min keep-alive), real HttpOnly cookie restoration, `loginWithCredentials`, `logoutGo`, and 100% awaited live mutations.
      - Upgraded `/login` (real auth + 4 dev driver accounts), `/wallet` (persistent Auto-Pay + live Postpaid credit card), `/topup`, `/payment`, `/smartpass` (persistent Find My Car note), `/booking` (vehicle selector + live reservation list & cancel), `/offline-voucher` (live session-derived state, removed fake state buttons), and `/profile` (real account info + real logout, removed hardcoded family/room badges).
    - **Verification Evidence (2026-12-16):**
      - Backend: **39/39 Unit Tests PASS** + `GoModuleIntegrationTest` **2/2 PASS** + `PartnerModuleIntegrationTest` **5/5 PASS** (cumulative **65/65 PASS** across all suites).
      - Frontend Go Quality Gates: `tsc --noEmit` **0** | `next lint` **0** | `next build` **13/13 PASS**.
      - Live probe via `:3003/api/backend/`: `GO_LIVE_VERIFIED | USER=Vũ Thị Lan | AUTOPAY=True | CREDIT_LIMIT=1000000 | QR=SP-QR-65046731 | PUBLIC_LOTS=6`.
 2. AuthService Security Hardening (`FR-M1-04`, `FR-M1-06`, `BE-03`, 2026-12-16):
    - `AuthService.java`: Verified password BEFORE checking `user.getStatus()` so wrong passwords on `SUSPENDED` accounts return `401 INVALID_CREDENTIALS` (no user enumeration); counted invalid Control `totpCode` attempts toward the 5-attempt lockout (`429 ACCOUNT_LOCKED`) with `AUTH_LOGIN_FAILED` audit records.
    - `AuthSessionRepository.java`: Added `@Lock(LockModeType.PESSIMISTIC_WRITE)` (`SELECT ... FOR UPDATE`) to `findByRefreshTokenHash`, preventing concurrent `/api/v1/auth/refresh` race conditions (strictly `[200, 401]` + family revocation).
    - **Full Backend Verification Evidence:** `mvn test -o` (all 18 test classes — Unit + Real PG14 Integration) → **73/73 PASS** (`0` failures, `0` errors, `0` skipped).

Next action:

- Ask user in Vietnamese via clickable buttons whether to commit locally, commit & push to `origin/main`, or keep uncommitted.
- Fix the 4 verified auth/security defects (`T012` / `BE-00`) in `AuthService.java`, `AuthSessionRepository.java`, and `AuthSessionVerifierImpl.java`, then continue Week 1–2 backend modules (`T006` CI, `T020` lot CRUD/capacity, `BE-05..BE-11`).
