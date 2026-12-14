-- V003: Parking Sessions, Capacity Holds, Reservations, Gate Passages & Exceptions
-- Traces to SRS V4.2: V.3.3, BR-V3-01..04, BE-02, BE-05, BE-06, BE-12

CREATE TABLE reservations (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    lot_id        UUID NOT NULL REFERENCES lots(id) ON DELETE RESTRICT,
    user_id       UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    vehicle_id    UUID NOT NULL REFERENCES vehicles(id) ON DELETE RESTRICT,
    arrival_at    TIMESTAMPTZ NOT NULL,
    hold_until    TIMESTAMPTZ NOT NULL,
    status        VARCHAR(20) NOT NULL DEFAULT 'CONFIRMED'
                  CHECK (status IN ('PENDING', 'CONFIRMED', 'CHECKED_IN', 'CANCELLED', 'EXPIRED', 'NO_SHOW')),
    cancel_reason TEXT,
    vehicle_type  VARCHAR(20) NOT NULL
                  CHECK (vehicle_type IN ('MOTORBIKE', 'CAR', 'BICYCLE', 'EBIKE', 'TRUCK')),
    CONSTRAINT chk_reservations_window CHECK (hold_until > arrival_at)
);

CREATE INDEX idx_reservations_lot_status ON reservations (lot_id, status, hold_until);

CREATE TABLE parking_sessions (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    lot_id             UUID NOT NULL REFERENCES lots(id) ON DELETE RESTRICT,
    user_id            UUID REFERENCES users(id) ON DELETE RESTRICT,
    vehicle_id         UUID REFERENCES vehicles(id) ON DELETE RESTRICT,
    plate_normalized   VARCHAR(20) NOT NULL,
    entry_gate_id      UUID NOT NULL,
    exit_gate_id       UUID,
    tariff_id          UUID NOT NULL,
    combo_id           UUID,
    reservation_id     UUID REFERENCES reservations(id) ON DELETE RESTRICT,
    status             VARCHAR(25) NOT NULL DEFAULT 'ACTIVE'
                       CHECK (status IN ('ACTIVE', 'AWAITING_PAYMENT', 'PAID', 'COMPLETED', 'EXCEPTION', 'CANCELLED')),
    entry_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    exit_at            TIMESTAMPTZ,
    paid_at            TIMESTAMPTZ,
    parking_note       TEXT,
    parking_image_id   UUID REFERENCES images(id) ON DELETE RESTRICT,
    base_fee           BIGINT NOT NULL DEFAULT 0 CHECK (base_fee >= 0),
    addon_fee          BIGINT NOT NULL DEFAULT 0 CHECK (addon_fee >= 0),
    discount_amount    BIGINT NOT NULL DEFAULT 0 CHECK (discount_amount >= 0),
    total_fee          BIGINT NOT NULL DEFAULT 0 CHECK (total_fee >= 0),
    guest_token_hash   TEXT UNIQUE,
    offline_token_hash TEXT UNIQUE,
    vehicle_type       VARCHAR(20) NOT NULL
                       CHECK (vehicle_type IN ('MOTORBIKE', 'CAR', 'BICYCLE', 'EBIKE', 'TRUCK')),
    CONSTRAINT fk_sessions_entry_gate_same_lot FOREIGN KEY (lot_id, entry_gate_id) REFERENCES gates(lot_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_sessions_exit_gate_same_lot FOREIGN KEY (lot_id, exit_gate_id) REFERENCES gates(lot_id, id) ON DELETE RESTRICT
);

-- SRS V.3 / BE-12: Only one open session per normalized plate across the entire network
CREATE UNIQUE INDEX uq_parking_sessions_active_plate
    ON parking_sessions (plate_normalized)
    WHERE status IN ('ACTIVE', 'AWAITING_PAYMENT', 'PAID', 'EXCEPTION');

CREATE INDEX idx_parking_sessions_lot_status_created ON parking_sessions (lot_id, status, created_at);
CREATE INDEX idx_parking_sessions_lot_plate ON parking_sessions (lot_id, plate_normalized);
CREATE INDEX idx_parking_sessions_lot_entry_at ON parking_sessions (lot_id, entry_at);

ALTER TABLE images
    ADD CONSTRAINT fk_images_session
    FOREIGN KEY (session_id) REFERENCES parking_sessions(id) ON DELETE RESTRICT;

CREATE TABLE capacity_holds (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    lot_id           UUID NOT NULL REFERENCES lots(id) ON DELETE RESTRICT,
    vehicle_type     VARCHAR(20) NOT NULL
                     CHECK (vehicle_type IN ('MOTORBIKE', 'CAR', 'BICYCLE', 'EBIKE', 'TRUCK')),
    reservation_id   UUID REFERENCES reservations(id) ON DELETE RESTRICT,
    entry_request_id UUID,
    status           VARCHAR(20) NOT NULL DEFAULT 'HELD'
                     CHECK (status IN ('HELD', 'CONSUMED', 'RELEASED', 'EXPIRED')),
    expires_at       TIMESTAMPTZ NOT NULL,
    consumed_at      TIMESTAMPTZ
);

CREATE UNIQUE INDEX uq_capacity_holds_active_reservation
    ON capacity_holds (reservation_id)
    WHERE reservation_id IS NOT NULL AND status = 'HELD';

CREATE UNIQUE INDEX uq_capacity_holds_active_entry_request
    ON capacity_holds (entry_request_id)
    WHERE entry_request_id IS NOT NULL AND status = 'HELD';

CREATE INDEX idx_capacity_holds_lot_type_status ON capacity_holds (lot_id, vehicle_type, status);
CREATE INDEX idx_capacity_holds_status_expires ON capacity_holds (status, expires_at);

CREATE TABLE gate_passages (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    lot_id           UUID NOT NULL REFERENCES lots(id) ON DELETE RESTRICT,
    gate_id          UUID NOT NULL,
    session_id       UUID REFERENCES parking_sessions(id) ON DELETE RESTRICT,
    event_key        VARCHAR(100) NOT NULL UNIQUE,
    direction        VARCHAR(10) NOT NULL CHECK (direction IN ('ENTRY', 'EXIT')),
    status           VARCHAR(20) NOT NULL
                     CHECK (status IN ('PREPARED', 'CONFIRMED', 'RECONCILE_PENDING', 'CANCELLED', 'EXPIRED')),
    occurred_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    acknowledged_at  TIMESTAMPTZ,
    plate_normalized VARCHAR(20) NOT NULL,
    vehicle_type     VARCHAR(20) NOT NULL,
    actor_id         UUID REFERENCES users(id) ON DELETE RESTRICT,
    device_id        UUID REFERENCES devices(id) ON DELETE RESTRICT,
    CONSTRAINT fk_gate_passages_gate_same_lot FOREIGN KEY (lot_id, gate_id) REFERENCES gates(lot_id, id) ON DELETE RESTRICT
);

CREATE INDEX idx_gate_passages_lot_created ON gate_passages (lot_id, created_at);

CREATE TABLE session_events (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    session_id  UUID NOT NULL REFERENCES parking_sessions(id) ON DELETE RESTRICT,
    event_type  VARCHAR(40) NOT NULL,
    from_status VARCHAR(25),
    to_status   VARCHAR(25),
    actor_id    UUID REFERENCES users(id) ON DELETE RESTRICT,
    device_id   UUID REFERENCES devices(id) ON DELETE RESTRICT,
    event_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    payload     JSONB NOT NULL DEFAULT '{}'::jsonb,
    source      VARCHAR(20) NOT NULL CHECK (source IN ('MANUAL', 'QR', 'ALPR')),
    event_key   VARCHAR(100) UNIQUE
);

CREATE TABLE session_exceptions (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    session_id  UUID REFERENCES parking_sessions(id) ON DELETE RESTRICT,
    lot_id      UUID NOT NULL REFERENCES lots(id) ON DELETE RESTRICT,
    gate_id     UUID NOT NULL,
    reason_code VARCHAR(40) NOT NULL,
    status      VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    resolved_by UUID REFERENCES users(id) ON DELETE RESTRICT,
    resolution  TEXT,
    resolved_at TIMESTAMPTZ,
    CONSTRAINT fk_session_exceptions_gate_same_lot FOREIGN KEY (lot_id, gate_id) REFERENCES gates(lot_id, id) ON DELETE RESTRICT
);

CREATE TABLE barrier_commands (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    gate_id     UUID NOT NULL REFERENCES gates(id) ON DELETE RESTRICT,
    session_id  UUID REFERENCES parking_sessions(id) ON DELETE RESTRICT,
    device_id   UUID NOT NULL REFERENCES devices(id) ON DELETE RESTRICT,
    command     VARCHAR(10) NOT NULL CHECK (command IN ('OPEN', 'CLOSE')),
    status      VARCHAR(20) NOT NULL,
    request_key UUID NOT NULL UNIQUE,
    issued_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    ack_at      TIMESTAMPTZ,
    reason      TEXT
);

CREATE TABLE delegations (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    session_id UUID NOT NULL REFERENCES parking_sessions(id) ON DELETE RESTRICT,
    grantor_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    grantee_id UUID REFERENCES users(id) ON DELETE RESTRICT,
    token_hash TEXT NOT NULL UNIQUE,
    expires_at TIMESTAMPTZ NOT NULL,
    used_at    TIMESTAMPTZ,
    revoked_at TIMESTAMPTZ
);

CREATE TABLE lot_reviews (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    lot_id     UUID NOT NULL REFERENCES lots(id) ON DELETE RESTRICT,
    session_id UUID NOT NULL UNIQUE REFERENCES parking_sessions(id) ON DELETE RESTRICT,
    user_id    UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    rating     INTEGER NOT NULL CHECK (rating BETWEEN 1 AND 5),
    comment    TEXT
);
