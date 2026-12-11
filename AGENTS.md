# SmartPark Agent Contract

## Mandatory Startup & Precedence
1. Read `Docs/agent/STATE.md` and `Docs/agent/WORKFLOW.md` before any work.
2. Follow all workspace rules in `.agents/rules/` (`01-architecture-and-srs.md` through `05-security-git-memory-tokens.md`).
3. Use **progressive skill loading**: load only the relevant skills under `.agents/skills/` (16 SmartPark domain skills + 9 reviewed engineering skills; see `Docs/agent/SKILL_MANIFEST.json`).
4. **Conflict Resolution Order:** Original SRS V4.2 (`SmartPark_SRS_V4.2_Hop_nhat.docx`, including tables and diagrams) > Explicit PO-approved decisions (`Docs/agent/DECISIONS.md`) > Design Baseline V22 (`Design/baseline/` & verified `Design/repaired/`) > SmartPark skills (`smartpark-00..15`) > External community skills.
5. The Excel plan (`SmartPark_Ke_hoach_V4.1_Giu_form_cu.xlsx`) guides sequencing only, never business rules. Never treat chat summaries as SRS evidence.

## Mandatory 13-Step Self-Correction Workflow
Read SRS/acceptance criteria → load only relevant skills → inspect existing code → implement smallest correct change → run lint/typecheck/build/tests → inspect actual failures → find root cause → fix root cause → rerun affected tests → check regressions → review `git diff` → update `Docs/agent/STATE.md` → commit verified changes. Stop and record `BLOCKED` after 3 unsuccessful attempts on the same root cause; continue independent tasks.

## Strictly Prohibited
- Inventing business requirements or hard-coding unresolved financial policies (`D01..D13`, `D-V3-01..08`).
- Changing approved architecture or redesigning Stitch V22 interfaces without authorization.
- Deleting or regenerating original Stitch screens without explicit approval.
- Removing existing functionality, weakening tests, disabling ESLint/TypeScript, or using unsafe type assertions to hide errors.
- Exposing credentials/signed URLs, force pushing, auto-merging into `main`, or deploying to production.
- Claiming completion or pass without actual verification evidence.

## Session Handoff
Use synthetic data only. Report actual commands, results, source IDs, and evidence paths. Update `Docs/agent/STATE.md` before ending every session.
