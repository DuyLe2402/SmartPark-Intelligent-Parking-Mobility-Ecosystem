-- V009: Control Center Audit Hardening, Telemetry Truthfulness, Settlement Idempotency & Constraints
-- Traces to SRS V4.2: V.3.2, V.3.5, V.3.6, BE-02, BE-03, BE-05, BE-09, BE-12, BE-13

-- 1. Safe onboarding flag (no hardcoded default password reuse)
ALTER TABLE users
    ADD COLUMN IF NOT EXISTS must_change_password BOOLEAN NOT NULL DEFAULT FALSE;

-- 2. Prevent duplicate lot provisioning at the same name & address under concurrency
CREATE UNIQUE INDEX IF NOT EXISTS uq_lots_name_address_lower
    ON lots (LOWER(name), LOWER(address));

-- 3. Separate campaign title from partner sponsor name on promotions
ALTER TABLE promotions
    ADD COLUMN IF NOT EXISTS title VARCHAR(150);

UPDATE promotions
SET title = COALESCE(title, partner_name, code)
WHERE title IS NULL;

-- 4. Honest device telemetry & command tracking (never fabricate latency or fake ACTIVE on PING)
ALTER TABLE devices
    ADD COLUMN IF NOT EXISTS last_latency_ms INTEGER CHECK (last_latency_ms IS NULL OR last_latency_ms >= 0),
    ADD COLUMN IF NOT EXISTS last_heartbeat_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS pending_command VARCHAR(30),
    ADD COLUMN IF NOT EXISTS pending_command_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS telemetry_mode VARCHAR(30) NOT NULL DEFAULT 'NO_HARDWARE_TELEMETRY'
        CHECK (telemetry_mode IN ('LIVE_HEARTBEAT', 'NO_HARDWARE_TELEMETRY', 'SANDBOX_SIMULATED'));

-- 5. Prevent duplicate OPEN operation incidents for the same device
CREATE UNIQUE INDEX IF NOT EXISTS uq_operation_incidents_open_device
    ON operation_incidents (device_id)
    WHERE device_id IS NOT NULL AND status = 'OPEN';

-- 6. Settlement idempotency & fast lookup per lot/status
ALTER TABLE settlements
    ADD COLUMN IF NOT EXISTS idempotency_key VARCHAR(120);

CREATE UNIQUE INDEX IF NOT EXISTS uq_settlements_idempotency_key
    ON settlements (idempotency_key)
    WHERE idempotency_key IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_settlements_lot_status
    ON settlements (lot_id, status, created_at);
