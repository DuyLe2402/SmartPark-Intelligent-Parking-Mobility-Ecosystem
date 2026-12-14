# SmartPark Server (Backend Base)

Spring Boot 3.4 + Java 21 Modular Monolith implementing the SRS V4.2 backend foundation (`BE-01`..`BE-15`).

## Modules (`com.smartpark.modules.*`)
- `identity` — Authentication, rotating refresh tokens with family reuse detection, 2FA for Control, RBAC grants
- `partner` — Lot metadata, capacities (`available = capacity - present - held`), capabilities, workspace APIs
- `parking` — Occupancy queries, sessions, capacity holds, gate passages, reservations
- `residential` — Residential units, profiles, memberships, vehicle links, billing items
- `pricing` — Tariffs, rules, passes, combos, promotions
- `wallet` — Wallets, append-only ledger, topups, payments, credit, idempotency
- `settlement` — Commission snapshots, partner payouts, reconciliation
- `audit` — Append-only audit logs, outbox events, offline sync

## Flyway Migrations (`src/main/resources/db/migration`)
`V001__identity_grants_lot.sql` through `V008__audit_outbox_offline.sql` with Hibernate `ddl-auto: validate` and PostgreSQL append-only triggers on `wallet_transactions` and `audit_logs`.

## Local Development
1. Copy `.env.example` to `.env` (never commit `.env`).
2. Start PostgreSQL 16 + Redis 7:
   ```powershell
   docker compose up -d postgres redis
   ```
3. Run tests (uses real PostgreSQL via Embedded PostgreSQL / Testcontainers):
   ```powershell
   .\mvnw.cmd test
   ```
4. Run the server (`dev` profile with synthetic demo accounts):
   ```powershell
   .\mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=dev
   ```
5. Swagger / OpenAPI 3: `http://localhost:8080/swagger-ui.html`
   Health probe: `http://localhost:8080/actuator/health`
