---
description: SmartPark architecture constraints, SRS V4.2 compliance, requirement traceability, and skill conflict resolution precedence.
trigger: always_on
---

# Architecture, SRS Compliance & Conflict Resolution

## Precedence Hierarchy (Conflict Resolution)
When instructions conflict, strictly apply this descending order:
1. Original **SmartPark SRS V4.2** (`SmartPark_SRS_V4.2_Hop_nhat.docx` — text, tables, diagrams).
2. Explicit **Product Owner approved decisions** documented in `Docs/agent/DECISIONS.md`.
3. **Design Baseline V22** (Stitch project `17636248692935966533`, immutable `Design/baseline/`, verified local repairs `Design/repaired/`).
4. **SmartPark project-specific skills** (`.agents/skills/smartpark-00..15`).
5. **External community skills** (`obra/superpowers`, `vercel-labs/agent-skills`).

Never overwrite SmartPark domain rules with generic external skill guidance.

## Architecture & Technology Constraints
- Frontend monorepo (when implementation starts after gate approval): `Client/apps/go`, `Client/apps/partner`, `Client/apps/control`, plus shared packages (`Client/packages/*`); Next.js App Router, strict TypeScript, Tailwind CSS, Lucide icons, pnpm/Turborepo.
- Backend (future phase): Spring Boot Java 21 modular monolith, PostgreSQL, Redis, Flyway, Docker Compose/Nginx on single VPS. No speculative microservices.
- Capacity-based parking (`available = capacity - present - held`), never individual bay allocation; optional hardware; manual and automated operating modes.
- Separate role, lot type (`HOUSEHOLD`, `MINI_APARTMENT`, `RESIDENTIAL`, `OFFICE`, `COMMERCIAL`, `PUBLIC`), operating mode, and capabilities.
- Excel plan (`SmartPark_Ke_hoach_V4.1_Giu_form_cu.xlsx`) guides sequencing only, never business rules.

## SRS Traceability
- Every feature, route, component, and test must trace to exact SRS V4.2 IDs (`FR-*`, `UC*`, view codes `S01–S50`, `A00–A49`, `G01–G02`, `U00–U41`).
- Never invent business requirements or hard-code unresolved financial policies (mark sandbox defaults from SRS VII.2 explicitly, e.g. `D01`).
- Never treat chat summaries as SRS evidence.
