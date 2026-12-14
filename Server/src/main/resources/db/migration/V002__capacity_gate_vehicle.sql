-- V002: Capacity, Gates, Vehicles, Devices, Images & Lot Governance
-- Traces to SRS V4.2: V.3.2, V.3.4, BR-V3-01, BE-02, BE-05, BE-12
-- Explicitly capacity-based: NO zone/bay/slot tables.

CREATE TABLE vehicles (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    owner_user_id    UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    plate_normalized VARCHAR(20) NOT NULL UNIQUE,
    vehicle_type     VARCHAR(20) NOT NULL
                     CHECK (vehicle_type IN ('MOTORBIKE', 'CAR', 'BICYCLE', 'EBIKE', 'TRUCK')),
    is_verified      BOOLEAN NOT NULL DEFAULT FALSE,
    theft_locked     BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_at       TIMESTAMPTZ
);

CREATE INDEX idx_vehicles_owner ON vehicles (owner_user_id) WHERE deleted_at IS NULL;

ALTER TABLE users
    ADD CONSTRAINT fk_users_default_vehicle
    FOREIGN KEY (default_vehicle_id) REFERENCES vehicles(id) ON DELETE RESTRICT;

CREATE TABLE vehicle_shares (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    vehicle_id          UUID NOT NULL REFERENCES vehicles(id) ON DELETE RESTRICT,
    shared_with_user_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    expires_at          TIMESTAMPTZ,
    revoked_at          TIMESTAMPTZ
);

CREATE TABLE lot_capacities (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    lot_id            UUID NOT NULL REFERENCES lots(id) ON DELETE RESTRICT,
    vehicle_type      VARCHAR(20) NOT NULL
                      CHECK (vehicle_type IN ('MOTORBIKE', 'CAR', 'BICYCLE', 'EBIKE', 'TRUCK')),
    capacity          INTEGER NOT NULL CHECK (capacity >= 0),
    reservation_quota INTEGER NOT NULL DEFAULT 0 CHECK (reservation_quota >= 0 AND reservation_quota <= capacity),
    version           BIGINT NOT NULL DEFAULT 0 CHECK (version >= 0),
    CONSTRAINT uq_lot_capacities_lot_type UNIQUE (lot_id, vehicle_type)
);

CREATE TABLE capacity_adjustments (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    lot_id       UUID NOT NULL REFERENCES lots(id) ON DELETE RESTRICT,
    vehicle_type VARCHAR(20) NOT NULL,
    old_capacity INTEGER NOT NULL CHECK (old_capacity >= 0),
    new_capacity INTEGER NOT NULL CHECK (new_capacity >= 0),
    reason       TEXT NOT NULL,
    actor_id     UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    effective_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE gates (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    lot_id     UUID NOT NULL REFERENCES lots(id) ON DELETE RESTRICT,
    code       VARCHAR(30) NOT NULL,
    direction  VARCHAR(10) NOT NULL CHECK (direction IN ('ENTRY', 'EXIT', 'BOTH')),
    status     VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'INACTIVE', 'MAINTENANCE')),
    CONSTRAINT uq_gates_lot_code UNIQUE (lot_id, code),
    CONSTRAINT uq_gates_lot_id UNIQUE (lot_id, id)
);

CREATE TABLE devices (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    lot_id          UUID NOT NULL REFERENCES lots(id) ON DELETE RESTRICT,
    gate_id         UUID REFERENCES gates(id) ON DELETE RESTRICT,
    name            VARCHAR(100) NOT NULL,
    connection_type VARCHAR(20) NOT NULL,
    stream_url      TEXT,
    api_key_hash    TEXT NOT NULL UNIQUE,
    status          VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    last_seen_at    TIMESTAMPTZ
);

CREATE INDEX idx_devices_lot_status ON devices (lot_id, status);

CREATE TABLE images (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    lot_id      UUID REFERENCES lots(id) ON DELETE RESTRICT,
    session_id  UUID,
    device_id   UUID REFERENCES devices(id) ON DELETE RESTRICT,
    captured_by UUID REFERENCES users(id) ON DELETE RESTRICT,
    source      VARCHAR(20) NOT NULL,
    storage_key TEXT NOT NULL UNIQUE,
    captured_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    delete_after TIMESTAMPTZ NOT NULL,
    deleted_at  TIMESTAMPTZ
);

CREATE TABLE recognitions (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    image_id        UUID NOT NULL REFERENCES images(id) ON DELETE RESTRICT,
    raw_plate       VARCHAR(30),
    confirmed_plate VARCHAR(20),
    confidence      NUMERIC(5,4) NOT NULL CHECK (confidence >= 0 AND confidence <= 1),
    confirmed_by    UUID REFERENCES users(id) ON DELETE RESTRICT,
    status          VARCHAR(20) NOT NULL
);

CREATE TABLE plate_lists (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    lot_id           UUID NOT NULL REFERENCES lots(id) ON DELETE RESTRICT,
    plate_normalized VARCHAR(20) NOT NULL,
    list_type        VARCHAR(20) NOT NULL CHECK (list_type IN ('BLOCK', 'PRIORITY')),
    valid_from       TIMESTAMPTZ NOT NULL DEFAULT now(),
    valid_until      TIMESTAMPTZ,
    reason           TEXT NOT NULL
);

CREATE INDEX idx_plate_lists_lot_plate ON plate_lists (lot_id, plate_normalized);

CREATE TABLE vehicle_verifications (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    vehicle_id  UUID NOT NULL REFERENCES vehicles(id) ON DELETE RESTRICT,
    image_id    UUID NOT NULL REFERENCES images(id) ON DELETE RESTRICT,
    status      VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    reviewed_by UUID REFERENCES users(id) ON DELETE RESTRICT,
    reviewed_at TIMESTAMPTZ,
    reason      TEXT
);

CREATE TABLE lot_applications (
    id                    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    applicant_user_id     UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    lot_name              VARCHAR(150) NOT NULL,
    address               TEXT NOT NULL,
    business_license_path TEXT NOT NULL,
    bank_info             JSONB NOT NULL DEFAULT '{}'::jsonb,
    status                VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    reviewed_by           UUID REFERENCES users(id) ON DELETE RESTRICT,
    reason                TEXT,
    approved_lot_id       UUID REFERENCES lots(id) ON DELETE RESTRICT
);
