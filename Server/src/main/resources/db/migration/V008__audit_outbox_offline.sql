-- V008: Audit Logs, Outbox Events, Offline Events, Notifications, Governance & Append-Only Guards
-- Traces to SRS V4.2: V.3.2, V.3.3, V.3.6, BE-02, BE-11, BE-12, BE-13

CREATE TABLE audit_logs (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    actor_id    UUID REFERENCES users(id) ON DELETE RESTRICT,
    lot_id      UUID REFERENCES lots(id) ON DELETE RESTRICT,
    action      VARCHAR(60) NOT NULL,
    entity_type VARCHAR(60) NOT NULL,
    entity_id   UUID,
    before_data JSONB,
    after_data  JSONB,
    reason      TEXT,
    request_id  UUID NOT NULL
);

CREATE INDEX idx_audit_logs_lot_created ON audit_logs (lot_id, created_at);
CREATE INDEX idx_audit_logs_actor_created ON audit_logs (actor_id, created_at);
CREATE INDEX idx_audit_logs_request ON audit_logs (request_id);

CREATE TABLE outbox_events (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    event_key       UUID NOT NULL UNIQUE,
    event_type      VARCHAR(40) NOT NULL,
    payload         JSONB NOT NULL,
    status          VARCHAR(20) NOT NULL DEFAULT 'PENDING'
                    CHECK (status IN ('PENDING', 'PROCESSING', 'SENT', 'DEAD_LETTER')),
    attempts        INTEGER NOT NULL DEFAULT 0 CHECK (attempts >= 0),
    next_attempt_at TIMESTAMPTZ
);

CREATE INDEX idx_outbox_status_next_attempt ON outbox_events (status, next_attempt_at);

CREATE TABLE offline_events (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    lot_id          UUID NOT NULL REFERENCES lots(id) ON DELETE RESTRICT,
    device_id       UUID NOT NULL REFERENCES devices(id) ON DELETE RESTRICT,
    client_event_id UUID NOT NULL UNIQUE,
    session_id      UUID REFERENCES parking_sessions(id) ON DELETE RESTRICT,
    event_type      VARCHAR(20) NOT NULL,
    event_at        TIMESTAMPTZ NOT NULL,
    payload         JSONB NOT NULL,
    status          VARCHAR(20) NOT NULL DEFAULT 'PENDING'
                    CHECK (status IN ('PENDING', 'ACCEPTED', 'DUPLICATE', 'CONFLICT', 'REJECTED')),
    conflict_reason TEXT
);

CREATE INDEX idx_offline_events_lot_status ON offline_events (lot_id, status, event_at);

CREATE TABLE notifications (
    id        UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    user_id   UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    type      VARCHAR(40) NOT NULL,
    body      TEXT NOT NULL,
    status    VARCHAR(20) NOT NULL DEFAULT 'UNREAD',
    read_at   TIMESTAMPTZ,
    dedup_key VARCHAR(100) NOT NULL UNIQUE
);

CREATE TABLE notification_preferences (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    user_id    UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    channel    VARCHAR(20) NOT NULL,
    type       VARCHAR(40) NOT NULL,
    enabled    BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT uq_notification_pref UNIQUE (user_id, channel, type)
);

CREATE TABLE notification_templates (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    template_key VARCHAR(100) NOT NULL,
    version      BIGINT NOT NULL CHECK (version >= 1),
    content      TEXT NOT NULL,
    locale       VARCHAR(10) NOT NULL DEFAULT 'vi',
    status       VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    CONSTRAINT uq_notification_template UNIQUE (template_key, version, locale)
);

CREATE TABLE alerts (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    lot_id     UUID REFERENCES lots(id) ON DELETE RESTRICT,
    session_id UUID REFERENCES parking_sessions(id) ON DELETE RESTRICT,
    device_id  UUID REFERENCES devices(id) ON DELETE RESTRICT,
    type       VARCHAR(40) NOT NULL,
    severity   VARCHAR(15) NOT NULL,
    status     VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    assignee_id UUID REFERENCES users(id) ON DELETE RESTRICT,
    resolution TEXT
);

CREATE TABLE support_tickets (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    user_id             UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    lot_id              UUID REFERENCES lots(id) ON DELETE RESTRICT,
    session_id          UUID REFERENCES parking_sessions(id) ON DELETE RESTRICT,
    payment_id          UUID REFERENCES payments(id) ON DELETE RESTRICT,
    subject             VARCHAR(200) NOT NULL,
    status              VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    escalated_to_system BOOLEAN NOT NULL DEFAULT FALSE,
    assignee_id         UUID REFERENCES users(id) ON DELETE RESTRICT,
    closed_at           TIMESTAMPTZ
);

CREATE TABLE ticket_messages (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    ticket_id  UUID NOT NULL REFERENCES support_tickets(id) ON DELETE RESTRICT,
    sender_id  UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    body       TEXT NOT NULL,
    image_id   UUID REFERENCES images(id) ON DELETE RESTRICT
);

CREATE TABLE partner_contract_versions (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    owner_user_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    version       BIGINT NOT NULL CHECK (version >= 1),
    status        VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    document_ref  TEXT NOT NULL,
    effective_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    expires_at    TIMESTAMPTZ,
    CONSTRAINT uq_partner_contract_owner_version UNIQUE (owner_user_id, version)
);

CREATE TABLE work_assignments (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    object_type VARCHAR(30) NOT NULL,
    object_id   UUID NOT NULL,
    assignee_id UUID REFERENCES users(id) ON DELETE RESTRICT,
    status      VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    version     BIGINT NOT NULL DEFAULT 0 CHECK (version >= 0),
    due_at      TIMESTAMPTZ
);

CREATE TABLE privacy_requests (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    user_id     UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    kind        VARCHAR(30) NOT NULL,
    status      VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    assigned_to UUID REFERENCES users(id) ON DELETE RESTRICT,
    reason      TEXT,
    resolved_at TIMESTAMPTZ
);

CREATE TABLE operation_incidents (
    id        UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    lot_id    UUID REFERENCES lots(id) ON DELETE RESTRICT,
    device_id UUID REFERENCES devices(id) ON DELETE RESTRICT,
    severity  VARCHAR(20) NOT NULL,
    status    VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    owner_id  UUID REFERENCES users(id) ON DELETE RESTRICT,
    opened_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    closed_at TIMESTAMPTZ
);

CREATE TABLE risk_alerts (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    user_id      UUID REFERENCES users(id) ON DELETE RESTRICT,
    payment_id   UUID REFERENCES payments(id) ON DELETE RESTRICT,
    rule_key     VARCHAR(100) NOT NULL,
    severity     VARCHAR(20) NOT NULL,
    status       VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    evidence_ref TEXT
);

CREATE TABLE feature_flag_versions (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    flag_key     VARCHAR(100) NOT NULL,
    scope_type   VARCHAR(20) NOT NULL,
    scope_id     UUID,
    enabled      BOOLEAN NOT NULL DEFAULT FALSE,
    version      BIGINT NOT NULL CHECK (version >= 1),
    effective_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE report_jobs (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    requested_by UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    report_type  VARCHAR(30) NOT NULL,
    scope_json   JSONB NOT NULL,
    status       VARCHAR(20) NOT NULL DEFAULT 'QUEUED',
    object_ref   TEXT,
    expires_at   TIMESTAMPTZ
);

-- SRS BR-V3-07 / FR-M2-15 / BE-08: Enforce append-only immutability on financial ledger & audit logs
CREATE OR REPLACE FUNCTION smartpark_forbid_mutation()
RETURNS TRIGGER AS $$
BEGIN
    RAISE EXCEPTION 'Table % is append-only; UPDATE and DELETE are prohibited', TG_TABLE_NAME
        USING ERRCODE = 'check_violation';
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_wallet_transactions_append_only
    BEFORE UPDATE OR DELETE ON wallet_transactions
    FOR EACH ROW EXECUTE FUNCTION smartpark_forbid_mutation();

CREATE TRIGGER trg_audit_logs_append_only
    BEFORE UPDATE OR DELETE ON audit_logs
    FOR EACH ROW EXECUTE FUNCTION smartpark_forbid_mutation();
