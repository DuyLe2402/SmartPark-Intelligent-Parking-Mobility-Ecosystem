-- V006: Payments, Wallets, Append-Only Ledger, Shifts, Topup & Idempotency Records
-- Traces to SRS V4.2: V.1, V.3.6, BR-V3-05..07, BE-02, BE-08, BE-09, BE-12

CREATE TABLE shifts (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    lot_id        UUID NOT NULL REFERENCES lots(id) ON DELETE RESTRICT,
    guard_id      UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    opened_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    closed_at     TIMESTAMPTZ,
    opening_cash  BIGINT NOT NULL DEFAULT 0 CHECK (opening_cash >= 0),
    counted_cash  BIGINT CHECK (counted_cash IS NULL OR counted_cash >= 0),
    expected_cash BIGINT CHECK (expected_cash IS NULL OR expected_cash >= 0),
    difference    BIGINT,
    reason        TEXT,
    confirmed_by  UUID REFERENCES users(id) ON DELETE RESTRICT,
    status        VARCHAR(20) NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN', 'CLOSED', 'RECONCILED'))
);

CREATE UNIQUE INDEX uq_shifts_open_guard_lot
    ON shifts (lot_id, guard_id)
    WHERE status = 'OPEN';

CREATE TABLE shift_assignments (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    lot_id     UUID NOT NULL REFERENCES lots(id) ON DELETE RESTRICT,
    user_id    UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    gate_id    UUID REFERENCES gates(id) ON DELETE RESTRICT,
    starts_at  TIMESTAMPTZ NOT NULL,
    ends_at    TIMESTAMPTZ NOT NULL,
    status     VARCHAR(20) NOT NULL DEFAULT 'SCHEDULED',
    CONSTRAINT chk_shift_assignments_window CHECK (ends_at > starts_at)
);

-- SRS V.3: Explicitly NO unconditional CHECK (credit_used <= credit_limit) because reducing limit does not erase existing debt.
CREATE TABLE wallets (
    id                    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    user_id               UUID NOT NULL UNIQUE REFERENCES users(id) ON DELETE RESTRICT,
    main_balance          BIGINT NOT NULL DEFAULT 0 CHECK (main_balance >= 0),
    bonus_balance         BIGINT NOT NULL DEFAULT 0 CHECK (bonus_balance >= 0),
    low_balance_threshold BIGINT NOT NULL DEFAULT 50000 CHECK (low_balance_threshold >= 0),
    one_tap_enabled       BOOLEAN NOT NULL DEFAULT FALSE,
    one_tap_limit         BIGINT NOT NULL DEFAULT 100000 CHECK (one_tap_limit >= 0),
    daily_limit           BIGINT NOT NULL DEFAULT 500000 CHECK (daily_limit >= 0),
    credit_enabled        BOOLEAN NOT NULL DEFAULT FALSE,
    credit_limit          BIGINT NOT NULL DEFAULT 0 CHECK (credit_limit >= 0),
    credit_used           BIGINT NOT NULL DEFAULT 0 CHECK (credit_used >= 0),
    credit_status         VARCHAR(20) NOT NULL DEFAULT 'INACTIVE'
                          CHECK (credit_status IN ('INACTIVE', 'ACTIVE', 'OVERDUE', 'SUSPENDED')),
    credit_due_at         TIMESTAMPTZ
);

-- SRS V.1: payment_channel_configs uses provider as PK (no synthetic id column)
CREATE TABLE payment_channel_configs (
    provider         VARCHAR(30) PRIMARY KEY,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    display_name     VARCHAR(100) NOT NULL,
    enabled          BOOLEAN NOT NULL DEFAULT TRUE,
    promo_label      TEXT,
    config_encrypted BYTEA NOT NULL
);

CREATE TABLE topup_packages (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    amount         BIGINT NOT NULL CHECK (amount >= 0),
    bonus_amount   BIGINT NOT NULL DEFAULT 0 CHECK (bonus_amount >= 0),
    loyalty_points INTEGER NOT NULL DEFAULT 0 CHECK (loyalty_points >= 0),
    badge_label    VARCHAR(30),
    sort_order     INTEGER NOT NULL DEFAULT 0,
    active         BOOLEAN NOT NULL DEFAULT TRUE,
    provider       VARCHAR(30),
    valid_from     TIMESTAMPTZ,
    valid_until    TIMESTAMPTZ
);

CREATE TABLE topup_orders (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    code            VARCHAR(20) NOT NULL UNIQUE,
    target_user_id  UUID REFERENCES users(id) ON DELETE RESTRICT,
    payer_user_id   UUID REFERENCES users(id) ON DELETE RESTRICT,
    package_id      UUID REFERENCES topup_packages(id) ON DELETE RESTRICT,
    session_id      UUID REFERENCES parking_sessions(id) ON DELETE RESTRICT,
    service_type    VARCHAR(20) NOT NULL,
    service_ref_id  UUID,
    provider        VARCHAR(30) NOT NULL,
    amount          BIGINT NOT NULL CHECK (amount >= 0),
    bonus_amount    BIGINT NOT NULL DEFAULT 0 CHECK (bonus_amount >= 0),
    loyalty_points  INTEGER NOT NULL DEFAULT 0 CHECK (loyalty_points >= 0),
    status          VARCHAR(20) NOT NULL DEFAULT 'PENDING'
                    CHECK (status IN ('PENDING', 'SUCCESS', 'FAILED', 'EXPIRED', 'DISPUTED', 'CANCELLED')),
    provider_txn_id VARCHAR(100),
    expires_at      TIMESTAMPTZ NOT NULL,
    paid_at         TIMESTAMPTZ
);

CREATE UNIQUE INDEX uq_topup_orders_provider_txn
    ON topup_orders (provider, provider_txn_id)
    WHERE provider_txn_id IS NOT NULL;

CREATE INDEX idx_topup_orders_status_expires ON topup_orders (status, expires_at);

CREATE TABLE prepaid_cards (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    batch_code     VARCHAR(40) NOT NULL,
    serial_no      VARCHAR(40) NOT NULL UNIQUE,
    pin_hash       TEXT NOT NULL,
    amount         BIGINT NOT NULL CHECK (amount >= 0),
    bonus_amount   BIGINT NOT NULL DEFAULT 0 CHECK (bonus_amount >= 0),
    status         VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'USED', 'REVOKED', 'EXPIRED')),
    used_by        UUID REFERENCES users(id) ON DELETE RESTRICT,
    used_at        TIMESTAMPTZ,
    expires_at     TIMESTAMPTZ NOT NULL,
    topup_order_id UUID REFERENCES topup_orders(id) ON DELETE RESTRICT
);

CREATE TABLE payments (
    id                       UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at               TIMESTAMPTZ NOT NULL DEFAULT now(),
    lot_id                   UUID REFERENCES lots(id) ON DELETE RESTRICT,
    user_id                  UUID REFERENCES users(id) ON DELETE RESTRICT,
    session_id               UUID REFERENCES parking_sessions(id) ON DELETE RESTRICT,
    shift_id                 UUID REFERENCES shifts(id) ON DELETE RESTRICT,
    topup_order_id           UUID REFERENCES topup_orders(id) ON DELETE RESTRICT,
    purpose                  VARCHAR(20) NOT NULL,
    amount                   BIGINT NOT NULL CHECK (amount >= 0),
    cash_rounding_amount     BIGINT NOT NULL DEFAULT 0 CHECK (cash_rounding_amount >= 0),
    provider                 VARCHAR(30) NOT NULL,
    auth_method              VARCHAR(20) NOT NULL CHECK (auth_method IN ('ONE_TAP', 'PIN', 'BIOMETRIC', 'EXTERNAL', 'CASH', 'ENTITLEMENT')),
    status                   VARCHAR(20) NOT NULL DEFAULT 'PENDING'
                             CHECK (status IN ('PENDING', 'PAID', 'FAILED', 'REFUNDED', 'PARTIALLY_REFUNDED', 'DISPUTED')),
    provider_txn_id          VARCHAR(100),
    idempotency_key          VARCHAR(100) NOT NULL UNIQUE,
    paid_at                  TIMESTAMPTZ,
    resident_billing_item_id UUID REFERENCES resident_billing_items(id) ON DELETE RESTRICT,
    CONSTRAINT chk_payments_cash_requires_shift CHECK (provider <> 'CASH' OR shift_id IS NOT NULL)
);

CREATE UNIQUE INDEX uq_payments_provider_txn
    ON payments (provider, provider_txn_id)
    WHERE provider_txn_id IS NOT NULL;

CREATE INDEX idx_payments_lot_status ON payments (lot_id, status, created_at);
CREATE INDEX idx_payments_provider_status ON payments (provider, status);

ALTER TABLE monthly_passes
    ADD CONSTRAINT fk_monthly_passes_payment FOREIGN KEY (payment_id) REFERENCES payments(id) ON DELETE RESTRICT;

ALTER TABLE user_combos
    ADD CONSTRAINT fk_user_combos_payment FOREIGN KEY (payment_id) REFERENCES payments(id) ON DELETE RESTRICT;

ALTER TABLE resident_billing_items
    ADD CONSTRAINT fk_rbi_payment FOREIGN KEY (payment_id) REFERENCES payments(id) ON DELETE RESTRICT;

CREATE TABLE wallet_transactions (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    wallet_id      UUID NOT NULL REFERENCES wallets(id) ON DELETE RESTRICT,
    payment_id     UUID REFERENCES payments(id) ON DELETE RESTRICT,
    topup_order_id UUID REFERENCES topup_orders(id) ON DELETE RESTRICT,
    refund_id      UUID,
    balance_type   VARCHAR(10) NOT NULL CHECK (balance_type IN ('MAIN', 'BONUS', 'CREDIT')),
    type           VARCHAR(30) NOT NULL,
    delta          BIGINT NOT NULL,
    balance_after  BIGINT NOT NULL CHECK (balance_after >= 0),
    entry_key      VARCHAR(100) NOT NULL UNIQUE
);

CREATE INDEX idx_wallet_transactions_wallet_created ON wallet_transactions (wallet_id, created_at);

CREATE TABLE payment_webhooks (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    provider    VARCHAR(30) NOT NULL,
    event_key   VARCHAR(100) NOT NULL,
    payload     JSONB NOT NULL,
    received_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    status      VARCHAR(20) NOT NULL DEFAULT 'RECEIVED',
    error_code  VARCHAR(40),
    CONSTRAINT uq_payment_webhooks_provider_event UNIQUE (provider, event_key)
);

-- SRS BE-09 / BE-12: Idempotency records table
CREATE TABLE idempotency_records (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    scope           VARCHAR(120) NOT NULL,
    operation       VARCHAR(80) NOT NULL,
    idempotency_key VARCHAR(120) NOT NULL,
    request_hash    VARCHAR(128) NOT NULL,
    status          VARCHAR(20) NOT NULL CHECK (status IN ('IN_PROGRESS', 'COMPLETED', 'FAILED')),
    result_ref      VARCHAR(120),
    response_status INTEGER,
    response_body   JSONB,
    expires_at      TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_idempotency_scope_op_key UNIQUE (scope, operation, idempotency_key)
);

CREATE INDEX idx_idempotency_status_expires ON idempotency_records (status, expires_at);
