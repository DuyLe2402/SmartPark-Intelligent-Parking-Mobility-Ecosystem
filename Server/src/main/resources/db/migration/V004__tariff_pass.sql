-- V004: Tariffs, Monthly Passes, Combos, Addons, Promotions, Loyalty & Commission Policies
-- Traces to SRS V4.2: V.3.5, BE-02, BE-12

CREATE TABLE tariffs (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    lot_id          UUID NOT NULL REFERENCES lots(id) ON DELETE RESTRICT,
    vehicle_type    VARCHAR(20) NOT NULL
                    CHECK (vehicle_type IN ('MOTORBIKE', 'CAR', 'BICYCLE', 'EBIKE', 'TRUCK')),
    version         INTEGER NOT NULL CHECK (version >= 1),
    status          VARCHAR(20) NOT NULL DEFAULT 'DRAFT'
                    CHECK (status IN ('DRAFT', 'PUBLISHED', 'ARCHIVED')),
    effective_from  TIMESTAMPTZ,
    effective_to    TIMESTAMPTZ,
    free_minutes    INTEGER NOT NULL DEFAULT 0 CHECK (free_minutes >= 0),
    daily_cap       BIGINT CHECK (daily_cap IS NULL OR daily_cap >= 0),
    lost_ticket_fee BIGINT NOT NULL DEFAULT 0 CHECK (lost_ticket_fee >= 0),
    CONSTRAINT uq_tariffs_lot_type_version UNIQUE (lot_id, vehicle_type, version)
);

CREATE TABLE tariff_rules (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    tariff_id     UUID NOT NULL REFERENCES tariffs(id) ON DELETE RESTRICT,
    rule_type     VARCHAR(20) NOT NULL,
    day_mask      INTEGER NOT NULL DEFAULT 127,
    start_time    TIME,
    end_time      TIME,
    block_minutes INTEGER CHECK (block_minutes IS NULL OR block_minutes > 0),
    price         BIGINT NOT NULL CHECK (price >= 0),
    priority      INTEGER NOT NULL DEFAULT 0,
    holiday_date  DATE
);

CREATE TABLE pass_plans (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    lot_id       UUID NOT NULL REFERENCES lots(id) ON DELETE RESTRICT,
    name         VARCHAR(100) NOT NULL,
    vehicle_type VARCHAR(20) NOT NULL,
    price        BIGINT NOT NULL CHECK (price >= 0),
    valid_days   INTEGER NOT NULL CHECK (valid_days > 0),
    active       BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE monthly_passes (
    id                       UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at               TIMESTAMPTZ NOT NULL DEFAULT now(),
    plan_id                  UUID NOT NULL REFERENCES pass_plans(id) ON DELETE RESTRICT,
    user_id                  UUID REFERENCES users(id) ON DELETE RESTRICT,
    vehicle_id               UUID REFERENCES vehicles(id) ON DELETE RESTRICT,
    lot_id                   UUID NOT NULL REFERENCES lots(id) ON DELETE RESTRICT,
    valid_from               TIMESTAMPTZ NOT NULL,
    valid_until              TIMESTAMPTZ NOT NULL,
    status                   VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    payment_id               UUID,
    resident_vehicle_link_id UUID,
    CONSTRAINT chk_monthly_passes_window CHECK (valid_until > valid_from)
);

CREATE TABLE promotions (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    lot_id         UUID REFERENCES lots(id) ON DELETE RESTRICT,
    scope          VARCHAR(15) NOT NULL CHECK (scope IN ('PLATFORM', 'LOT')),
    partner_name   VARCHAR(100),
    code           VARCHAR(60) NOT NULL UNIQUE,
    discount_type  VARCHAR(20) NOT NULL,
    discount_value BIGINT NOT NULL CHECK (discount_value >= 0),
    max_discount   BIGINT CHECK (max_discount IS NULL OR max_discount >= 0),
    usage_limit    INTEGER CHECK (usage_limit IS NULL OR usage_limit > 0),
    valid_from     TIMESTAMPTZ NOT NULL,
    valid_until    TIMESTAMPTZ NOT NULL,
    active         BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE addon_catalog (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    lot_id      UUID NOT NULL REFERENCES lots(id) ON DELETE RESTRICT,
    name        VARCHAR(100) NOT NULL,
    category    VARCHAR(20) NOT NULL,
    price       BIGINT NOT NULL CHECK (price >= 0),
    unit        VARCHAR(20) NOT NULL,
    est_minutes INTEGER NOT NULL DEFAULT 15 CHECK (est_minutes >= 0),
    active      BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE parking_addons (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    session_id       UUID NOT NULL REFERENCES parking_sessions(id) ON DELETE RESTRICT,
    catalog_id       UUID NOT NULL REFERENCES addon_catalog(id) ON DELETE RESTRICT,
    price            BIGINT NOT NULL CHECK (price >= 0),
    quantity         NUMERIC(12,3) NOT NULL CHECK (quantity > 0),
    status           VARCHAR(20) NOT NULL DEFAULT 'ORDERED',
    staff_id         UUID REFERENCES users(id) ON DELETE RESTRICT,
    proof_image_path TEXT
);

CREATE TABLE combo_plans (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    lot_id             UUID REFERENCES lots(id) ON DELETE RESTRICT,
    name               VARCHAR(100) NOT NULL,
    vehicle_type       VARCHAR(20) NOT NULL,
    total_turns        INTEGER NOT NULL CHECK (total_turns > 0),
    max_hours_per_turn INTEGER NOT NULL CHECK (max_hours_per_turn > 0),
    price              BIGINT NOT NULL CHECK (price >= 0),
    valid_days         INTEGER NOT NULL CHECK (valid_days > 0),
    active             BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE user_combos (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    plan_id         UUID NOT NULL REFERENCES combo_plans(id) ON DELETE RESTRICT,
    payment_id      UUID,
    remaining_turns INTEGER NOT NULL CHECK (remaining_turns >= 0),
    expires_at      TIMESTAMPTZ NOT NULL,
    status          VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
);

ALTER TABLE parking_sessions
    ADD CONSTRAINT fk_parking_sessions_tariff FOREIGN KEY (tariff_id) REFERENCES tariffs(id) ON DELETE RESTRICT,
    ADD CONSTRAINT fk_parking_sessions_combo FOREIGN KEY (combo_id) REFERENCES user_combos(id) ON DELETE RESTRICT;

CREATE TABLE loyalty_accounts (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    user_id         UUID NOT NULL UNIQUE REFERENCES users(id) ON DELETE RESTRICT,
    tier            VARCHAR(20) NOT NULL DEFAULT 'MEMBER',
    points_balance  INTEGER NOT NULL DEFAULT 0 CHECK (points_balance >= 0),
    lifetime_points INTEGER NOT NULL DEFAULT 0 CHECK (lifetime_points >= 0)
);

CREATE TABLE loyalty_transactions (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    account_id   UUID NOT NULL REFERENCES loyalty_accounts(id) ON DELETE RESTRICT,
    points_delta INTEGER NOT NULL,
    source_key   VARCHAR(100) NOT NULL UNIQUE,
    reason       VARCHAR(40) NOT NULL
);

CREATE TABLE user_vouchers (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    user_id      UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    promotion_id UUID NOT NULL REFERENCES promotions(id) ON DELETE RESTRICT,
    expires_at   TIMESTAMPTZ NOT NULL,
    status       VARCHAR(20) NOT NULL DEFAULT 'AVAILABLE',
    redeemed_at  TIMESTAMPTZ
);

CREATE TABLE promotion_redemptions (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    promotion_id    UUID NOT NULL REFERENCES promotions(id) ON DELETE RESTRICT,
    session_id      UUID NOT NULL REFERENCES parking_sessions(id) ON DELETE RESTRICT,
    user_voucher_id UUID REFERENCES user_vouchers(id) ON DELETE RESTRICT,
    discount_amount BIGINT NOT NULL CHECK (discount_amount >= 0),
    status          VARCHAR(20) NOT NULL DEFAULT 'APPLIED',
    CONSTRAINT uq_promotion_redemptions_promo_session UNIQUE (promotion_id, session_id)
);

CREATE TABLE combo_redemptions (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    combo_id   UUID NOT NULL REFERENCES user_combos(id) ON DELETE RESTRICT,
    session_id UUID NOT NULL UNIQUE REFERENCES parking_sessions(id) ON DELETE RESTRICT,
    turns      INTEGER NOT NULL CHECK (turns > 0),
    status     VARCHAR(20) NOT NULL DEFAULT 'APPLIED'
);

CREATE TABLE commission_policies (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    lot_id          UUID REFERENCES lots(id) ON DELETE RESTRICT,
    rate            NUMERIC(5,2) NOT NULL CHECK (rate >= 0 AND rate <= 100),
    effective_from  TIMESTAMPTZ NOT NULL DEFAULT now(),
    effective_until TIMESTAMPTZ,
    changed_by      UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT
);
