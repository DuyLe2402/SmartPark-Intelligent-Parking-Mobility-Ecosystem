-- V010: Dynamic SmartPass QR Tokens (60s single-use anti-replay) & Guest Gate Ticket QR
-- Traces to SRS V4.2: FR-M1-08, FR-M3-01, FR-M3-04, FR-M3-05, BE-06

CREATE TABLE IF NOT EXISTS smartpass_qr_tokens (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    token_hash      VARCHAR(128) NOT NULL UNIQUE,
    expires_at      TIMESTAMPTZ NOT NULL,
    used_at         TIMESTAMPTZ,
    used_session_id UUID REFERENCES parking_sessions(id) ON DELETE RESTRICT
);

CREATE INDEX IF NOT EXISTS idx_smartpass_qr_user_expires
    ON smartpass_qr_tokens (user_id, expires_at DESC);

ALTER TABLE parking_sessions
    ADD COLUMN IF NOT EXISTS ticket_qr_code VARCHAR(32) UNIQUE,
    ADD COLUMN IF NOT EXISTS exit_qr_verified_at TIMESTAMPTZ;
