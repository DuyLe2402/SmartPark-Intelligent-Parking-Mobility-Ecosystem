package com.smartpark.modules.identity.domain;

import com.smartpark.common.domain.PortalType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "auth_sessions")
public class AuthSessionEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "family_id", nullable = false)
    private UUID familyId;

    @Enumerated(EnumType.STRING)
    @Column(name = "portal", nullable = false, length = 20)
    private PortalType portal;

    @Column(name = "refresh_token_hash", nullable = false, unique = true)
    private String refreshTokenHash;

    @Column(name = "device_label", nullable = false)
    private String deviceLabel;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "rotated_at")
    private Instant rotatedAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    protected AuthSessionEntity() {
    }

    public AuthSessionEntity(UUID id,
                             Instant createdAt,
                             UUID userId,
                             UUID familyId,
                             PortalType portal,
                             String refreshTokenHash,
                             String deviceLabel,
                             Instant expiresAt) {
        this.id = id;
        this.createdAt = createdAt;
        this.userId = userId;
        this.familyId = familyId;
        this.portal = portal;
        this.refreshTokenHash = refreshTokenHash;
        this.deviceLabel = deviceLabel;
        this.expiresAt = expiresAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getFamilyId() {
        return familyId;
    }

    public PortalType getPortal() {
        return portal;
    }

    public String getRefreshTokenHash() {
        return refreshTokenHash;
    }

    public String getDeviceLabel() {
        return deviceLabel;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getRotatedAt() {
        return rotatedAt;
    }

    public Instant getRevokedAt() {
        return revokedAt;
    }

    public boolean isActiveAt(Instant now) {
        return revokedAt == null && rotatedAt == null && expiresAt.isAfter(now);
    }

    public void markRotated(Instant now) {
        this.rotatedAt = now;
    }

    public void revoke(Instant now) {
        if (this.revokedAt == null) {
            this.revokedAt = now;
        }
    }
}
