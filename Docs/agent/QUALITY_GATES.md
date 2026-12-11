# SmartPark — Mandatory Quality Gates & Self-Correction Runbook

## 1. Conflict Resolution Precedence
1. Original **SmartPark SRS V4.2** (`SmartPark_SRS_V4.2_Hop_nhat.docx` — text, tables, diagrams).
2. Explicit **Product Owner Approved Decisions** (`Docs/agent/DECISIONS.md`).
3. **Design Baseline V22** (Stitch `17636248692935966533`, `Design/baseline/`, verified `Design/repaired/`).
4. **SmartPark Project Skills** (`.agents/skills/smartpark-00..15`).
5. **External Reviewed Skills** (`obra/superpowers`, `vercel-labs/agent-skills`).

## 2. Mandatory Automated Quality Gates

### Gate A — Design Acceptance Gate (Current Stage)
- All 144 SRS V4.2 view codes mapped to verified design evidence (no missing mandatory view).
- 181 FR traced in `Docs/audit/traceability.csv` with 0 `FAIL`, 0 `BLOCKED`, 0 `NOT_RUN`; backend-only guarantees marked `NOT_APPLICABLE_TO_PROTOTYPE`.
- Playwright responsive/a11y/offline/journey regression passes with 0 horizontal overflow, 0 console/page errors, 0 broken links.
- Human owner approval required for official acceptance and remote Stitch synchronization.

### Gate B — Frontend Implementation PR Gate (Applies Once Frontend Starts)
Every frontend PR (`Client/apps/go`, `Client/apps/partner`, `Client/apps/control`, `Client/packages/*`) must pass ALL checks with actual command output:
1. **Lint:** `eslint` = 0 errors (no `eslint-disable` to hide defects).
2. **Typecheck:** `tsc --noEmit` = 0 errors (`strict: true`, no `any`, no `@ts-ignore`, no unsafe casts).
3. **Production Build:** `next build` succeeds for every affected app.
4. **Unit & Component Tests:** 100% pass on domain invariants (`available = capacity - present - held`, `PAID !== EXITED`, validation, RBAC UX guards).
5. **Playwright E2E, Responsive & Accessibility:**
   - Mobile (`360/390/430`) & Desktop (`1024/1280/1440/1920`): 0 horizontal overflow, 0 console errors, 0 uncaught page errors, `>=44px` mobile touch targets, valid labels & accessible names.
   - Positive, negative & boundary cases tested; all mocks explicitly labelled.
6. **Security & Diff Hygiene:** 0 credentials/keys/cookies/signed URLs; no force push; no auto-merge to `main`; no production deploy.

## 3. Mandatory 13-Step Self-Correction Workflow
1. Read relevant SRS V4.2 requirement & acceptance criteria.
2. Load only relevant skills (progressive disclosure — max 1–3 skills per task).
3. Inspect existing code & `Docs/agent/STATE.md`.
4. Implement the smallest correct change.
5. Run lint, typecheck, build, and automated tests.
6. Inspect actual failure outputs/logs/screenshots.
7. Perform root-cause analysis (`systematic-debugging`).
8. Fix the root cause.
9. Rerun affected tests.
10. Run regression checks.
11. Review `git diff` (scope, security, quality).
12. Update `Docs/agent/STATE.md` (and `Docs/audit/*` when applicable).
13. Commit verified changes on a review branch.

**Circuit Breaker:** After **3 unsuccessful attempts** on the same root cause, STOP, document the blocker with evidence in `Docs/agent/STATE.md` / `Docs/audit/defects.csv`, and continue independent tasks.
