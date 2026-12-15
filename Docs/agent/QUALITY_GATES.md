# SmartPark V4.2 — Mandatory Quality Gates & Self-Correction Runbook

## 1. Conflict Resolution Precedence
1. Direct explicit user instruction in the current session (within safety/security bounds).
2. Original **SmartPark SRS V4.2** (`SmartPark_SRS_V4.2_Hop_nhat.docx` — text, tables, diagrams) & PO-approved decisions (`Docs/agent/DECISIONS.md`).
3. Security, repository hygiene, and **Design Baseline V22** (Stitch `17636248692935966533`, `Design/baseline/`, verified `Design/repaired/`).
4. **SmartPark Project Skills** (`.agents/skills/smartpark-00..15`).
5. **Phase-Owned External Skills:** Matt Pocock (`.agents/skills/`) → Superpowers (Antigravity Plugin) → Vercel (`.agents/skills/`).

## 2. SmartPark V4.2 Eight-Gate Lifecycle
Every feature or bugfix progresses through these 8 gates (proportional to task size; small SRS-clear tasks may streamline Gates 2–3 without skipping Gates 4–8):

- **GATE 1 — Requirement Confirmed:** SRS V4.2 IDs (`FR-*`, `UC*`, view codes) or user requirements are explicitly confirmed; no unresolved policy guessed.
- **GATE 2 — Specification & Acceptance Criteria Clear:** Expected behavior, boundaries, negative cases, and acceptance criteria are unambiguous.
- **GATE 3 — Implementation Plan Approved (Complex Tasks):** Single implementation plan reviewed/approved before multi-module edits.
- **GATE 4 — Code Implemented In-Scope:** Changes stay strictly within task scope; `git diff` reviewed for out-of-scope edits, build artifacts, secrets, and coding standards.
- **GATE 5 — Tests Executed with Evidence:** Relevant build, unit, integration, and UI/E2E checks actually run in the current revision with command outputs logged.
- **GATE 6 — Diff Review & Regression Checked:** `git diff` audited for scope/security/lint/type hygiene and regression suites executed across affected modules.
- **GATE 7 — Human Acceptance:** Product Owner / developer reviews evidence, residual risks, and explicitly accepts the delivery.
- **GATE 8 — Git Commit (Authorized Only):** Commit/push executed strictly when explicitly approved by the user; never force push or auto-merge to `main`.

## 3. Strict Verification Status Ladder (Evidence Required)
Never collapse statuses or claim a higher status without fresh evidence from the current revision:

| Status | Meaning | Mandatory Evidence Required | Cannot Claim If |
|---|---|---|---|
| **1. `Code Written`** | Source code/docs edited on disk | Exact file list + `git diff --stat` | Files not saved or scope mixed without disclosure |
| **2. `Build Passed`** | Clean compile, typecheck, lint & production bundle | `tsc --noEmit` (0 errors), `eslint` (0 errors, no `eslint-disable`), `next build` PASS, and/or `mvn test-compile` PASS | Any compile/type/lint error or suppressed rule |
| **3. `Unit Tests Passed`** | Isolated domain/service/component logic verified | Exact test command + pass/fail/skip counts (`0` failures, `0` errors, no weakened assertions) | Any unit failure, skipped assertion, or stale pre-edit run |
| **4. `Integration Tests Passed`** | Real DB/Flyway/HTTP/Security/Concurrency contracts verified | Real PostgreSQL / Spring Boot MockMvc / API contract run with `0` failures in scope (and any pre-existing failing suites explicitly disclosed!) | Only mocks ran, or integration suite has unpatched failures |
| **5. `UI Verified`** | Real browser rendering, responsive viewports, a11y & interactive flows verified | Playwright E2E + viewport matrix (`360/390/430`, `1024/1280/1440/1920`) with `0` overflow, `0` console/page errors, and interactive assertions covering the changed UI (distinguish `UI Verified (Mock)` vs `UI Verified (Full-Stack)`) | Only `next build` ran without browser verification, or new UI controls lack interactive verification |
| **6. `Regression Tested`** | Existing journeys, security/RBAC & unaffected modules still pass | Full regression commands across affected Backend + Frontend suites + clean `git diff` & secret scan (`0` out-of-scope defects) | Regression suites were skipped or have unresolved failures |
| **7. `Accepted`** | Officially accepted for commit/merge/release | All applicable Gates 1–6 PASS + risk register reviewed + **explicit Human Acceptance** | Human has not explicitly approved |

## 4. Technical Gate Checklists

### Gate A — Design Acceptance Gate
- All 144 SRS V4.2 view codes mapped to verified design evidence (no missing mandatory view).
- 181 FR traced in `Docs/audit/traceability.csv` with `0 FAIL`, `0 BLOCKED`, `0 NOT_RUN`; backend-only guarantees marked `NOT_APPLICABLE_TO_PROTOTYPE`.
- Playwright responsive/a11y/offline/journey regression passes with `0` horizontal overflow, `0` console/page errors, `0` broken links.

### Gate B — Frontend Implementation Gate (`Client/apps/{go,partner,control}`, `Client/packages/*`)
1. **Lint:** `eslint` = 0 errors (no `eslint-disable` to hide defects).
2. **Typecheck:** `tsc --noEmit` = 0 errors (`strict: true`, no `any`, no `@ts-ignore`, no unsafe casts).
3. **Production Build:** `next build` succeeds cleanly for every modified app.
4. **Unit & Component Tests:** 100% pass on domain invariants (`available = capacity - present - held`, `PAID !== EXITED`, validation, RBAC UX guards).
5. **Playwright E2E, Responsive & A11y:** Mobile (`360/390/430`) & Desktop (`1024/1280/1440/1920`), `0` overflow, `0` console/page errors, `>=44px` mobile touch targets, accessible labels; positive/negative/boundary flows verified; mocks explicitly distinguished from live API.
6. **Security & Diff Hygiene:** `0` credentials/keys/cookies/signed URLs; no tracked cache/lock files (`*.tsbuildinfo`, `~$*.xlsx`).

### Gate C — Backend Implementation Gate (`Server/`)
1. **Build & Schema:** `mvn test-compile` passes; Flyway migrations apply cleanly on real PostgreSQL and Hibernate `ddl-auto=validate` passes.
2. **Unit Tests:** All `*UnitTest` and domain invariant tests pass (`0` failures, `0` errors).
3. **Integration & Contract Tests:** Real PostgreSQL + MockMvc tests verify RBAC, `lot_id` tenant isolation, `If-Match`/`ETag` optimistic locking, `Idempotency-Key`, append-only audit/ledger triggers, and Vietnamese error codes (`SRS V.6 / V.8`).
4. **Concurrency & Security:** No user enumeration, no race conditions on token rotation/capacity/wallet, no leaked stack traces or SQL internals.

## 5. Mandatory 13-Step Self-Correction Workflow
1. Read relevant SRS V4.2 requirement & acceptance criteria.
2. Load only relevant skills (progressive disclosure).
3. Inspect existing code & `Docs/agent/STATE.md`.
4. Implement the smallest correct change.
5. Run lint, typecheck, build, and automated tests.
6. Inspect actual failure outputs/logs/screenshots.
7. Perform root-cause analysis (`systematic-debugging`).
8. Fix the root cause.
9. Rerun affected tests.
10. Run regression checks.
11. Review `git diff` (scope, out-of-scope files, security, quality).
12. Update `Docs/agent/STATE.md` (and `Docs/audit/*` when applicable).
13. Commit verified changes on a review branch **only when authorized**.

**Circuit Breaker:** After **3 unsuccessful attempts** on the same root cause, STOP, document the blocker with evidence in `Docs/agent/STATE.md` / `Docs/audit/defects.csv`, and continue independent tasks.
