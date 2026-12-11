# Decision log
Source of truth: original SRS plus explicit approved change records. The following are working architecture/UX constraints from prior project discussions; verify against SRS before use. Conflicts become open decisions.
- Proposed monorepo: Client/apps/go, partner, control; shared packages; Next.js App Router, TypeScript, pnpm/Turborepo. Server Spring Boot Java 21 modular monolith, PostgreSQL, Redis, Flyway. Docker Compose/Nginx on one VPS. No speculative microservices.
- Capacity-based parking, not individual space allocation; optional equipment; manual and automated operating modes. Separate role, lot type, operating mode and capabilities.
- Payment PAID is not vehicle EXITED. QR expiry/replay, idempotency, tenant isolation, concurrency and ledger integrity are critical.
- Working brand: Sunny Mobility, yellow #FFD43B, navy #142D50, blue #2563EB, background #F5F7FA; Be Vietnam Pro, Lucide; verify actual design system.
- Unapproved financial quotas, proration, wallet transfers and similar policies must be flagged, not invented.
Decision record format: ID, date, status, exact source, choice, alternatives, impact, approver.
