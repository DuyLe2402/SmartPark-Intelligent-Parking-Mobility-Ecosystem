---
description: Mandatory 13-step self-correction loop, systematic debugging, and 3-attempt blocker circuit breaker.
trigger: always_on
---

# Mandatory Self-Correction & Debugging Workflow

For every implementation or defect-repair task, follow these 13 steps in order:
1. Read the relevant SRS V4.2 requirement, acceptance criteria, and mapped Design Baseline screen.
2. Load only the specific skills needed for this task (progressive disclosure).
3. Inspect existing code, tests, and `Docs/agent/STATE.md` before modifying anything.
4. Implement the smallest, cleanest correct change.
5. Run relevant lint, typecheck, build, and automated tests.
6. Inspect actual failure outputs, stack traces, console logs, and screenshots.
7. Perform systematic root-cause analysis (do not guess or apply shotgun edits).
8. Correct the root cause in implementation.
9. Rerun affected tests to confirm the fix.
10. Check regression risks and run regression tests.
11. Review the final `git diff` for scope, quality, and secrets.
12. Update persistent project memory (`Docs/agent/STATE.md`, and `Docs/audit/*` if applicable).
13. Commit verified changes on a review branch.

## Circuit Breaker & Verification Discipline
- **3-Attempt Limit:** After **3 unsuccessful attempts** on the same root cause, STOP repeating ineffective edits, record the exact blocker and evidence in `Docs/agent/STATE.md` / `Docs/audit/defects.csv`, and continue independent tasks.
- **No Unverified Claims:** Never claim completion, fix, or pass without actual command output and evidence paths from the current run.
- **No Test Weakening:** Never delete, relax, or skip assertions to turn a red test green.
