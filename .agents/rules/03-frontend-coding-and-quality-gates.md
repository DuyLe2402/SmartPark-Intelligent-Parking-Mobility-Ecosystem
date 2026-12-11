---
description: Frontend coding standards, TypeScript/ESLint strictness, and mandatory automated quality gates.
trigger: model_decision
---

# Frontend Coding Standards & Mandatory Quality Gates

## Coding Standards
- Strict TypeScript (`strict: true`); never use `any`, `@ts-ignore`, `@ts-expect-error`, or unsafe type assertions (`as unknown as ...`) to bypass validation.
- Never disable ESLint rules (`eslint-disable`) or TypeScript checks to hide errors.
- Share UI primitives, design tokens, and typed API/domain contracts in `Client/packages/*`; never duplicate business state machines across `go`, `partner`, and `control`.
- Keep components modular and composable (apply `vercel-composition-patterns` and `vercel-react-best-practices` where compatible with SmartPark SRS/Design Baseline).
- Enforce `PAID !== EXITED` at the domain type and state-machine level.
- Label all prototype/sandbox mocks explicitly (`[MOCK_PROTOTYPE]` / `[SANDBOX_D01]`).

## Mandatory Automated Quality Gates
Before claiming any implementation batch or PR is ready, ALL applicable gates must run and pass with actual command output recorded:
1. **Lint:** `eslint` passes with 0 errors.
2. **Typecheck:** `tsc --noEmit` passes with 0 errors across all apps and packages.
3. **Build:** production build (`next build`) succeeds cleanly for every modified app.
4. **Unit & Component Tests:** domain state transitions, capacity math, validation, and component tests pass with 0 failures.
5. **Playwright E2E / Responsive / A11y / Regression:**
   - All mapped viewports pass with 0 horizontal overflow, 0 console errors, 0 uncaught page errors.
   - Positive, negative, and boundary cases pass (invalid input, capacity = 0, duplicate active plate, permission denial UX, offline/reconnect).
   - Never weaken assertions, skip failing tests, or remove existing functionality to pass tests.
6. **Secret & Diff Review:** 0 credentials, API keys, cookies, or signed URLs in `git diff`.
