# Persistent project state
Version: 2.0 | 2026-12-15
UTC Updated: 2026-12-15T14:23:00Z
Status: FULLSTACK_CONNECTED_AND_LIVE_RUNNING
Stage: Backend (:8080) + PostgreSQL 14 (:5432) + rich DevSeedRunner + 3 Frontend Portals (:3001/:3002/:3003) connected end-to-end and running live on feat/backend-base-v4.2 (uncommitted)
Branch: feat/backend-base-v4.2 (latest commit c497c59; working tree contains S15/G01/G02 + F00A/V31-01 + Excel plan updates)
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

Next action:
- Close Excel to apply the generated `SmartPark_Ke_hoach_V4.1_updated.xlsx` in-place to `SmartPark_Ke_hoach_V4.1_Giu_form_cu.xlsx`.
- Commit verified `S15/G01/G02` + `F00A/V31-01` changes on `feat/backend-base-v4.2` (note: `git push` still requires updating Windows Credential Manager for `DuyLe2402`).
- Fix the 4 verified auth/security defects (`T012` / `BE-00`) in `AuthService.java`, `AuthSessionRepository.java`, and `AuthSessionVerifierImpl.java`, then continue Week 1–2 backend modules (`T006` CI, `T020` lot CRUD/capacity, `BE-05..BE-11`).
