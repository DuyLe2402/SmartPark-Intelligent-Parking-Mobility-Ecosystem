-- V001: Identity, RBAC Grants, Lots, Capabilities & System Settings
-- Traces to SRS V4.2: V.1, V.3.1, V.3.2, BE-02, BE-03, BE-04, BE-12

CREATE EXTENSION IF NOT EXISTS pgcrypto;

CREATE TABLE users (
    id                   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    email                VARCHAR(254) UNIQUE,
    phone                VARCHAR(20) NOT NULL UNIQUE,
    smart_id             VARCHAR(15) NOT NULL UNIQUE,
    full_name            VARCHAR(150) NOT NULL,
    password_hash        TEXT NOT NULL,
    status               VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
                         CHECK (status IN ('ACTIVE', 'LOCKED', 'SUSPENDED', 'DELETED')),
    phone_verified       BOOLEAN NOT NULL DEFAULT FALSE,
    two_fa_enabled       BOOLEAN NOT NULL DEFAULT FALSE,
    two_fa_secret_hash   TEXT,
    pay_pin_hash         TEXT,
    pay_pin_failed_count INTEGER NOT NULL DEFAULT 0 CHECK (pay_pin_failed_count >= 0),
    pay_pin_locked_until TIMESTAMPTZ,
    failed_login_count   INTEGER NOT NULL DEFAULT 0 CHECK (failed_login_count >= 0),
    locked_until         TIMESTAMPTZ,
    default_vehicle_id   UUID
);

CREATE TABLE lots (
    id                   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    name                 VARCHAR(150) NOT NULL,
    address              TEXT NOT NULL,
    latitude             NUMERIC(9,6) NOT NULL,
    longitude            NUMERIC(9,6) NOT NULL,
    opening_hours        JSONB NOT NULL DEFAULT '{}'::jsonb,
    status               VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
                         CHECK (status IN ('PENDING', 'ACTIVE', 'SUSPENDED', 'CLOSED')),
    cash_rounding_step   INTEGER NOT NULL DEFAULT 1000 CHECK (cash_rounding_step >= 1),
    commission_rate      NUMERIC(5,2) NOT NULL DEFAULT 10.00 CHECK (commission_rate >= 0 AND commission_rate <= 100),
    bank_info            JSONB NOT NULL DEFAULT '{}'::jsonb,
    amenities            JSONB NOT NULL DEFAULT '[]'::jsonb,
    avg_rating           NUMERIC(2,1) CHECK (avg_rating IS NULL OR (avg_rating >= 1.0 AND avg_rating <= 5.0)),
    image_retention_days INTEGER NOT NULL DEFAULT 30 CHECK (image_retention_days >= 1),
    exit_grace_minutes   INTEGER NOT NULL DEFAULT 15 CHECK (exit_grace_minutes >= 0),
    hotline              VARCHAR(20),
    lot_type             VARCHAR(30) NOT NULL DEFAULT 'COMMERCIAL'
                         CHECK (lot_type IN ('HOUSEHOLD', 'MINI_APARTMENT', 'RESIDENTIAL', 'OFFICE', 'COMMERCIAL', 'PUBLIC')),
    environment          VARCHAR(20) NOT NULL DEFAULT 'INDOOR'
                         CHECK (environment IN ('INDOOR', 'OUTDOOR')),
    operating_mode       VARCHAR(20) NOT NULL DEFAULT 'MANUAL'
                         CHECK (operating_mode IN ('MANUAL', 'SEMI_AUTOMATED', 'AUTOMATED')),
    ui_preset            VARCHAR(20) NOT NULL DEFAULT 'STANDARD'
                         CHECK (ui_preset IN ('LITE', 'STANDARD', 'ADVANCED')),
    config_version       BIGINT NOT NULL DEFAULT 0 CHECK (config_version >= 0)
);

CREATE TABLE user_roles (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    user_id    UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    lot_id     UUID REFERENCES lots(id) ON DELETE RESTRICT,
    role       VARCHAR(30) NOT NULL
               CHECK (role IN ('DRIVER', 'GUEST', 'GUARD', 'MANAGER', 'OWNER', 'SYS_SUPPORT', 'SYS_ACCOUNTANT', 'SYS_ADMIN')),
    status     VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
               CHECK (status IN ('ACTIVE', 'REVOKED', 'SUSPENDED')),
    CONSTRAINT chk_user_roles_lot_scope CHECK (
        (role IN ('OWNER', 'MANAGER', 'GUARD') AND lot_id IS NOT NULL)
        OR (role IN ('DRIVER', 'GUEST', 'SYS_SUPPORT', 'SYS_ACCOUNTANT', 'SYS_ADMIN') AND lot_id IS NULL)
    )
);

CREATE UNIQUE INDEX uq_user_roles_platform ON user_roles (user_id, role) WHERE lot_id IS NULL;
CREATE UNIQUE INDEX uq_user_roles_lot ON user_roles (user_id, role, lot_id) WHERE lot_id IS NOT NULL;
CREATE INDEX idx_user_roles_user_status ON user_roles (user_id, status);
CREATE INDEX idx_user_roles_lot_status ON user_roles (lot_id, status) WHERE lot_id IS NOT NULL;

CREATE TABLE permission_grants (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    role           VARCHAR(30) NOT NULL,
    permission_key VARCHAR(100) NOT NULL,
    scope          VARCHAR(30) NOT NULL CHECK (scope IN ('PLATFORM', 'LOT', 'SELF')),
    version        BIGINT NOT NULL DEFAULT 1 CHECK (version >= 1),
    effective_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_permission_grants UNIQUE (role, permission_key, scope, version)
);

CREATE TABLE auth_sessions (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    user_id            UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    family_id          UUID NOT NULL,
    portal             VARCHAR(20) NOT NULL CHECK (portal IN ('CONTROL', 'PARTNER', 'GO')),
    refresh_token_hash TEXT NOT NULL UNIQUE,
    device_label       TEXT NOT NULL,
    expires_at         TIMESTAMPTZ NOT NULL,
    rotated_at         TIMESTAMPTZ,
    revoked_at         TIMESTAMPTZ
);

CREATE INDEX idx_auth_sessions_user ON auth_sessions (user_id, revoked_at);
CREATE INDEX idx_auth_sessions_family ON auth_sessions (family_id);

CREATE TABLE otp_codes (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    user_id     UUID REFERENCES users(id) ON DELETE RESTRICT,
    destination VARCHAR(254) NOT NULL,
    purpose     VARCHAR(30) NOT NULL,
    code_hash   TEXT NOT NULL,
    expires_at  TIMESTAMPTZ NOT NULL,
    used_at     TIMESTAMPTZ,
    attempts    INTEGER NOT NULL DEFAULT 0 CHECK (attempts >= 0)
);

CREATE TABLE system_settings (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    key          VARCHAR(100) NOT NULL,
    version      INTEGER NOT NULL CHECK (version >= 1),
    value        JSONB NOT NULL,
    effective_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    changed_by   UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT uq_system_settings_key_version UNIQUE (key, version)
);

CREATE TABLE consents (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    user_id     UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    policy_id   UUID NOT NULL REFERENCES system_settings(id) ON DELETE RESTRICT,
    version     INTEGER NOT NULL CHECK (version >= 1),
    accepted_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    revoked_at  TIMESTAMPTZ
);

CREATE TABLE family_groups (
    id                    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    owner_user_id         UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    name                  VARCHAR(100) NOT NULL,
    shared_wallet_enabled BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE TABLE family_members (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    group_id      UUID NOT NULL REFERENCES family_groups(id) ON DELETE RESTRICT,
    user_id       UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    monthly_limit BIGINT NOT NULL DEFAULT 0 CHECK (monthly_limit >= 0),
    status        VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    CONSTRAINT uq_family_members_group_user UNIQUE (group_id, user_id)
);

CREATE TABLE lot_capabilities (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    lot_id     UUID NOT NULL REFERENCES lots(id) ON DELETE RESTRICT,
    capability VARCHAR(40) NOT NULL CHECK (capability IN (
        'MANUAL_ENTRY', 'QR_SCAN', 'PHOTO_CAPTURE', 'RESIDENT_MANAGEMENT',
        'MONTHLY_PASS', 'GUEST_PARKING', 'CASH_PAYMENT', 'WALLET_PAYMENT',
        'RESERVATION', 'SHIFT_MANAGEMENT', 'MULTI_GATE', 'ALPR', 'AUTO_BARRIER'
    )),
    enabled    BOOLEAN NOT NULL DEFAULT TRUE,
    version    BIGINT NOT NULL DEFAULT 0 CHECK (version >= 0),
    CONSTRAINT uq_lot_capabilities UNIQUE (lot_id, capability)
);

CREATE TABLE lot_availability_versions (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    lot_id             UUID NOT NULL REFERENCES lots(id) ON DELETE RESTRICT,
    version            BIGINT NOT NULL CHECK (version >= 1),
    opening_hours_json JSONB NOT NULL,
    accept_entry       BOOLEAN NOT NULL DEFAULT TRUE,
    accept_reservation BOOLEAN NOT NULL DEFAULT TRUE,
    reason             TEXT NOT NULL,
    effective_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_lot_availability_version UNIQUE (lot_id, version)
);
