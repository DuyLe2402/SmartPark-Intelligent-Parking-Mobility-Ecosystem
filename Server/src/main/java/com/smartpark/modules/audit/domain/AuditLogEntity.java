package com.smartpark.modules.audit.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Append-only audit log entry (SRS FR-M2-15, BE-13).
 * Protected against UPDATE/DELETE by PostgreSQL trigger trg_audit_logs_append_only.
 */
@Entity
@Table(name = "audit_logs")
public class AuditLogEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "actor_id", updatable = false)
    private UUID actorId;

    @Column(name = "lot_id", updatable = false)
    private UUID lotId;

    @Column(name = "action", nullable = false, length = 60, updatable = false)
    private String action;

    @Column(name = "entity_type", nullable = false, length = 60, updatable = false)
    private String entityType;

    @Column(name = "entity_id", updatable = false)
    private UUID entityId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "before_data", columnDefinition = "jsonb", updatable = false)
    private Map<String, Object> beforeData;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "after_data", columnDefinition = "jsonb", updatable = false)
    private Map<String, Object> afterData;

    @Column(name = "reason", updatable = false)
    private String reason;

    @Column(name = "request_id", nullable = false, updatable = false)
    private UUID requestId;

    protected AuditLogEntity() {
    }

    public AuditLogEntity(UUID id,
                          Instant createdAt,
                          UUID actorId,
                          UUID lotId,
                          String action,
                          String entityType,
                          UUID entityId,
                          Map<String, Object> beforeData,
                          Map<String, Object> afterData,
                          String reason,
                          UUID requestId) {
        this.id = id;
        this.createdAt = createdAt;
        this.actorId = actorId;
        this.lotId = lotId;
        this.action = action;
        this.entityType = entityType;
        this.entityId = entityId;
        this.beforeData = beforeData;
        this.afterData = afterData;
        this.reason = reason;
        this.requestId = requestId;
    }

    public UUID getId() {
        return id;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public UUID getActorId() {
        return actorId;
    }

    public UUID getLotId() {
        return lotId;
    }

    public String getAction() {
        return action;
    }

    public String getEntityType() {
        return entityType;
    }

    public UUID getEntityId() {
        return entityId;
    }

    public UUID getRequestId() {
        return requestId;
    }
}
