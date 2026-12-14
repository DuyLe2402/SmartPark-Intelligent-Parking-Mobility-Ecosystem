-- V007: Postpaid Credit Draws, Refunds, Settlements & Reconciliation Cases
-- Traces to SRS V4.2: V.3.6, BE-02, BE-10, BE-12

CREATE TABLE credit_limit_changes (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    wallet_id  UUID NOT NULL REFERENCES wallets(id) ON DELETE RESTRICT,
    old_limit  BIGINT NOT NULL CHECK (old_limit >= 0),
    new_limit  BIGINT NOT NULL CHECK (new_limit >= 0),
    reason     TEXT NOT NULL,
    changed_by UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT
);

CREATE TABLE credit_draws (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    wallet_id   UUID NOT NULL REFERENCES wallets(id) ON DELETE RESTRICT,
    payment_id  UUID NOT NULL REFERENCES payments(id) ON DELETE RESTRICT,
    principal   BIGINT NOT NULL CHECK (principal >= 0),
    outstanding BIGINT NOT NULL CHECK (outstanding >= 0 AND outstanding <= principal),
    due_at      TIMESTAMPTZ NOT NULL,
    status      VARCHAR(20) NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN', 'PARTIAL', 'PAID', 'OVERDUE'))
);

CREATE INDEX idx_credit_draws_wallet_status ON credit_draws (wallet_id, status, due_at);

CREATE TABLE refunds (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    payment_id   UUID NOT NULL REFERENCES payments(id) ON DELETE RESTRICT,
    amount       BIGINT NOT NULL CHECK (amount >= 0),
    method       VARCHAR(20) NOT NULL,
    reason       TEXT NOT NULL,
    status       VARCHAR(20) NOT NULL DEFAULT 'REQUESTED'
                 CHECK (status IN ('REQUESTED', 'APPROVED', 'PROCESSING', 'COMPLETED', 'REJECTED', 'FAILED')),
    requested_by UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    approved_by  UUID REFERENCES users(id) ON DELETE RESTRICT,
    processed_at TIMESTAMPTZ,
    request_key  UUID NOT NULL UNIQUE
);

ALTER TABLE wallet_transactions
    ADD CONSTRAINT fk_wallet_transactions_refund
    FOREIGN KEY (refund_id) REFERENCES refunds(id) ON DELETE RESTRICT;

CREATE TABLE settlements (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    lot_id              UUID NOT NULL REFERENCES lots(id) ON DELETE RESTRICT,
    period_start        TIMESTAMPTZ NOT NULL,
    period_end          TIMESTAMPTZ NOT NULL,
    gross_online_amount BIGINT NOT NULL DEFAULT 0 CHECK (gross_online_amount >= 0),
    refund_amount       BIGINT NOT NULL DEFAULT 0 CHECK (refund_amount >= 0),
    commission_amount   BIGINT NOT NULL DEFAULT 0 CHECK (commission_amount >= 0),
    net_payout_amount   BIGINT NOT NULL DEFAULT 0 CHECK (net_payout_amount >= 0),
    status              VARCHAR(20) NOT NULL DEFAULT 'DRAFT'
                        CHECK (status IN ('DRAFT', 'LOCKED', 'APPROVED', 'PAID', 'CANCELLED')),
    transfer_ref        VARCHAR(100) UNIQUE,
    paid_by             UUID REFERENCES users(id) ON DELETE RESTRICT,
    paid_at             TIMESTAMPTZ,
    CONSTRAINT chk_settlements_period CHECK (period_end > period_start)
);

CREATE TABLE settlement_items (
    id                   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    settlement_id        UUID NOT NULL REFERENCES settlements(id) ON DELETE RESTRICT,
    payment_id           UUID REFERENCES payments(id) ON DELETE RESTRICT,
    refund_id            UUID REFERENCES refunds(id) ON DELETE RESTRICT,
    commission_policy_id UUID REFERENCES commission_policies(id) ON DELETE RESTRICT,
    gross_delta          BIGINT NOT NULL,
    commission_delta     BIGINT NOT NULL,
    net_delta            BIGINT NOT NULL,
    CONSTRAINT chk_settlement_item_source CHECK (
        (payment_id IS NOT NULL AND refund_id IS NULL)
        OR (payment_id IS NULL AND refund_id IS NOT NULL)
    )
);

CREATE UNIQUE INDEX uq_settlement_items_payment
    ON settlement_items (payment_id)
    WHERE payment_id IS NOT NULL;

CREATE UNIQUE INDEX uq_settlement_items_refund
    ON settlement_items (refund_id)
    WHERE refund_id IS NOT NULL;

CREATE TABLE reconciliation_cases (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    provider           VARCHAR(30) NOT NULL,
    external_ref       VARCHAR(100) NOT NULL,
    payment_id         UUID REFERENCES payments(id) ON DELETE RESTRICT,
    status             VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    discrepancy_amount BIGINT NOT NULL DEFAULT 0,
    evidence_ref       TEXT,
    CONSTRAINT uq_reconciliation_provider_ref UNIQUE (provider, external_ref)
);
