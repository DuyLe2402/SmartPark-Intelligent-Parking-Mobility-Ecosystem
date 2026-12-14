package com.smartpark.modules.identity.domain;

import com.smartpark.common.domain.RoleName;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "user_roles")
public class UserRoleEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "lot_id")
    private UUID lotId;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 30)
    private RoleName role;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    protected UserRoleEntity() {
    }

    public UserRoleEntity(UUID id, Instant createdAt, UUID userId, UUID lotId, RoleName role, String status) {
        this.id = id;
        this.createdAt = createdAt;
        this.userId = userId;
        this.lotId = lotId;
        this.role = role;
        this.status = status;
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getLotId() {
        return lotId;
    }

    public RoleName getRole() {
        return role;
    }

    public String getStatus() {
        return status;
    }
}
