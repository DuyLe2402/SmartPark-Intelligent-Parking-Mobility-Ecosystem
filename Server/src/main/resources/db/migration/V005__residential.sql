-- V005: Residential Units, Profiles, Memberships, Vehicle Links, Corporate Contracts & Billing Items
-- Traces to SRS V4.2: V.3.3, Danh mục bảng dân cư, BR31-01..09, BE-02, BE-07, BE-12

CREATE TABLE corporate_contracts (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    lot_id        UUID NOT NULL REFERENCES lots(id) ON DELETE RESTRICT,
    company_name  VARCHAR(150) NOT NULL,
    tax_code      VARCHAR(30),
    vehicle_limit INTEGER NOT NULL CHECK (vehicle_limit >= 0),
    monthly_fee   BIGINT NOT NULL CHECK (monthly_fee >= 0),
    start_date    DATE NOT NULL,
    end_date      DATE NOT NULL,
    status        VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    CONSTRAINT chk_corporate_contracts_dates CHECK (end_date >= start_date)
);

CREATE TABLE corporate_vehicles (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    contract_id      UUID NOT NULL REFERENCES corporate_contracts(id) ON DELETE RESTRICT,
    vehicle_id       UUID REFERENCES vehicles(id) ON DELETE RESTRICT,
    plate_normalized VARCHAR(20) NOT NULL,
    valid_from       DATE NOT NULL,
    valid_until      DATE
);

CREATE TABLE corporate_invoices (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    contract_id  UUID NOT NULL REFERENCES corporate_contracts(id) ON DELETE RESTRICT,
    period_start DATE NOT NULL,
    period_end   DATE NOT NULL,
    amount       BIGINT NOT NULL CHECK (amount >= 0),
    status       VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    paid_at      TIMESTAMPTZ,
    CONSTRAINT chk_corporate_invoices_period CHECK (period_end > period_start),
    CONSTRAINT uq_corporate_invoices_period UNIQUE (contract_id, period_start)
);

CREATE TABLE residential_units (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    lot_id        UUID NOT NULL REFERENCES lots(id) ON DELETE RESTRICT,
    code          VARCHAR(30) NOT NULL,
    vehicle_quota INTEGER NOT NULL DEFAULT 2 CHECK (vehicle_quota >= 0),
    status        VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    version       BIGINT NOT NULL DEFAULT 0 CHECK (version >= 0),
    CONSTRAINT uq_residential_units_lot_code UNIQUE (lot_id, code),
    CONSTRAINT uq_residential_units_lot_id UNIQUE (lot_id, id)
);

CREATE TABLE resident_profiles (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    lot_id            UUID NOT NULL REFERENCES lots(id) ON DELETE RESTRICT,
    user_id           UUID REFERENCES users(id) ON DELETE RESTRICT,
    display_name      VARCHAR(150) NOT NULL,
    contact_encrypted TEXT,
    status            VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    CONSTRAINT uq_resident_profiles_lot_id UNIQUE (lot_id, id)
);

CREATE TABLE resident_unit_memberships (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    lot_id      UUID NOT NULL REFERENCES lots(id) ON DELETE RESTRICT,
    resident_id UUID NOT NULL,
    unit_id     UUID NOT NULL,
    valid_from  TIMESTAMPTZ NOT NULL DEFAULT now(),
    valid_until TIMESTAMPTZ,
    status      VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    CONSTRAINT chk_resident_membership_window CHECK (valid_until IS NULL OR valid_until > valid_from),
    CONSTRAINT fk_membership_resident_same_lot FOREIGN KEY (lot_id, resident_id) REFERENCES resident_profiles(lot_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_membership_unit_same_lot FOREIGN KEY (lot_id, unit_id) REFERENCES residential_units(lot_id, id) ON DELETE RESTRICT
);

CREATE TABLE resident_vehicle_links (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    lot_id            UUID NOT NULL REFERENCES lots(id) ON DELETE RESTRICT,
    resident_id       UUID NOT NULL,
    unit_id           UUID NOT NULL,
    vehicle_id        UUID REFERENCES vehicles(id) ON DELETE RESTRICT,
    local_vehicle_ref VARCHAR(100),
    plate_normalized  VARCHAR(20) NOT NULL,
    vehicle_type      VARCHAR(20) NOT NULL
                      CHECK (vehicle_type IN ('MOTORBIKE', 'CAR', 'BICYCLE', 'EBIKE', 'TRUCK')),
    valid_from        TIMESTAMPTZ NOT NULL DEFAULT now(),
    valid_until       TIMESTAMPTZ,
    status            VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    CONSTRAINT fk_rvl_resident_same_lot FOREIGN KEY (lot_id, resident_id) REFERENCES resident_profiles(lot_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_rvl_unit_same_lot FOREIGN KEY (lot_id, unit_id) REFERENCES residential_units(lot_id, id) ON DELETE RESTRICT
);

CREATE UNIQUE INDEX uq_resident_vehicle_links_active_plate
    ON resident_vehicle_links (lot_id, plate_normalized)
    WHERE status = 'ACTIVE';

ALTER TABLE monthly_passes
    ADD CONSTRAINT fk_monthly_passes_resident_vehicle_link
    FOREIGN KEY (resident_vehicle_link_id) REFERENCES resident_vehicle_links(id) ON DELETE RESTRICT;

CREATE TABLE resident_billing_items (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    lot_id          UUID NOT NULL REFERENCES lots(id) ON DELETE RESTRICT,
    contract_id     UUID REFERENCES corporate_contracts(id) ON DELETE RESTRICT,
    monthly_pass_id UUID REFERENCES monthly_passes(id) ON DELETE RESTRICT,
    period_start    DATE NOT NULL,
    period_end      DATE NOT NULL,
    amount_vnd      BIGINT NOT NULL CHECK (amount_vnd >= 0),
    status          VARCHAR(20) NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN', 'PAID', 'VOID')),
    payment_id      UUID,
    CONSTRAINT chk_rbi_single_owner CHECK (
        (contract_id IS NOT NULL AND monthly_pass_id IS NULL)
        OR (contract_id IS NULL AND monthly_pass_id IS NOT NULL)
    ),
    CONSTRAINT chk_rbi_period CHECK (period_end > period_start)
);

CREATE UNIQUE INDEX uq_rbi_contract_period
    ON resident_billing_items (contract_id, period_start)
    WHERE contract_id IS NOT NULL;

CREATE UNIQUE INDEX uq_rbi_pass_period
    ON resident_billing_items (monthly_pass_id, period_start)
    WHERE monthly_pass_id IS NOT NULL;

CREATE TABLE visitor_permissions (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    lot_id      UUID NOT NULL REFERENCES lots(id) ON DELETE RESTRICT,
    resident_id UUID NOT NULL,
    vehicle_ref VARCHAR(100) NOT NULL,
    valid_from  TIMESTAMPTZ NOT NULL,
    valid_until TIMESTAMPTZ NOT NULL,
    status      VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    token_hash  TEXT,
    CONSTRAINT chk_visitor_window CHECK (valid_until > valid_from),
    CONSTRAINT fk_visitor_resident_same_lot FOREIGN KEY (lot_id, resident_id) REFERENCES resident_profiles(lot_id, id) ON DELETE RESTRICT
);

CREATE TABLE resident_link_requests (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    lot_id          UUID NOT NULL REFERENCES lots(id) ON DELETE RESTRICT,
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    resident_id     UUID REFERENCES resident_profiles(id) ON DELETE RESTRICT,
    unit_code_claim VARCHAR(30) NOT NULL,
    status          VARCHAR(20) NOT NULL DEFAULT 'PENDING'
                    CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'CANCELLED')),
    reviewed_by     UUID REFERENCES users(id) ON DELETE RESTRICT,
    reviewed_at     TIMESTAMPTZ,
    reason          TEXT,
    version         BIGINT NOT NULL DEFAULT 0 CHECK (version >= 0)
);
