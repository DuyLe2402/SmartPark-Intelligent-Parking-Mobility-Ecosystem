---
description: Security & RBAC boundaries, Git discipline, token optimization, and persistent project memory rules.
trigger: always_on
---

# Security, Git Discipline, Token Optimization & Project Memory

## Security & RBAC
- Never expose, print, or commit API keys, tokens, cookies, `.env` secrets, signed URLs, or real personal data. Use synthetic data only.
- Client-side RBAC (`DRIVER`, `GUEST`, `GUARD`, `MANAGER`, `OWNER`, `SYS_SUPPORT`, `SYS_ACCOUNTANT`, `SYS_ADMIN`) is **UX-only**; never claim backend authorization, ledger integrity, QR anti-replay, or concurrency locking from frontend/static code.
- Mark backend-only requirements `NOT_APPLICABLE_TO_PROTOTYPE` (or `BACKEND_REQUIRED`) with rationale and future integration tests.

## Git Discipline
- Always work on dedicated review branches (`review/*`, `chore/*`, `feat/*`, `fix/*`).
- Never force push (`git push --force`), never rewrite shared history, never auto-merge into `main`, never deploy to production.
- Keep commits small, meaningful, and tied to verifiable test evidence.

## Token Optimization
- **Progressive Skill Loading:** Load only the 1–3 skills directly relevant to the current task; never read all 25 skills on every turn.
- **Extract Once, Reuse:** Reuse indexed SRS artifacts (`Docs/audit/source-manifest.json`, `traceability.csv`, `screen-inventory.csv`) and `Docs/agent/STATE.md` instead of re-parsing the full DOCX repeatedly.
- **Deterministic Scripts:** Use scripts under `scripts/` for repetitive viewport, link, and schema checks instead of manual per-file inspection.
- **Failure-Focused Analysis:** Inspect and report failing tests and root causes rather than repeatedly summarizing unchanged passing tests.

## Persistent Project Memory
- Read `Docs/agent/STATE.md` at session start and update it before ending every session with: UTC timestamp, branch/commits, source hashes, changed files, test commands and counts, unresolved defects/blockers, and exact next action.
- Record approved policy/architecture decisions in `Docs/agent/DECISIONS.md` only with explicit authorization.
