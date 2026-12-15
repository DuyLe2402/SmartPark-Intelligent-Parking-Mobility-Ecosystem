package com.smartpark.modules.partner.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "lot_capabilities")
public class LotCapabilityEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "lot_id", nullable = false)
    private UUID lotId;

    @Column(name = "capability", nullable = false, length = 40)
    private String capability;

    @Column(name = "enabled", nullable = false)
    private boolean enabled;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected LotCapabilityEntity() {
    }

    public LotCapabilityEntity(UUID id, Instant createdAt, UUID lotId, String capability, boolean enabled) {
        this.id = id;
        this.createdAt = createdAt;
        this.lotId = lotId;
        this.capability = capability;
        this.enabled = enabled;
        this.version = 0L;
    }

    public boolean updateEnabled(boolean enabled) {
        if (this.enabled == enabled) {
            return false;
        }
        this.enabled = enabled;
        return true;
    }

    public UUID getId() {
        return id;
    }

    public UUID getLotId() {
        return lotId;
    }

    public String getCapability() {
        return capability;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public long getVersion() {
        return version;
    }
}
