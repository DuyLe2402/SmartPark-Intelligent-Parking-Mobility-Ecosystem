package com.smartpark.modules.partner.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "lots")
public class LotEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Column(name = "address", nullable = false)
    private String address;

    @Column(name = "latitude", nullable = false, precision = 9, scale = 6)
    private BigDecimal latitude;

    @Column(name = "longitude", nullable = false, precision = 9, scale = 6)
    private BigDecimal longitude;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @Column(name = "cash_rounding_step", nullable = false)
    private int cashRoundingStep;

    @Column(name = "commission_rate", nullable = false, precision = 5, scale = 2)
    private BigDecimal commissionRate;

    @Column(name = "image_retention_days", nullable = false)
    private int imageRetentionDays;

    @Column(name = "exit_grace_minutes", nullable = false)
    private int exitGraceMinutes;

    @Column(name = "hotline", length = 20)
    private String hotline;

    @Column(name = "lot_type", nullable = false, length = 30)
    private String lotType;

    @Column(name = "environment", nullable = false, length = 20)
    private String environment;

    @Column(name = "operating_mode", nullable = false, length = 20)
    private String operatingMode;

    @Column(name = "ui_preset", nullable = false, length = 20)
    private String uiPreset;

    @Version
    @Column(name = "config_version", nullable = false)
    private long configVersion;

    protected LotEntity() {
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getAddress() {
        return address;
    }

    public String getStatus() {
        return status;
    }

    public int getCashRoundingStep() {
        return cashRoundingStep;
    }

    public int getExitGraceMinutes() {
        return exitGraceMinutes;
    }

    public String getLotType() {
        return lotType;
    }

    public String getEnvironment() {
        return environment;
    }

    public String getOperatingMode() {
        return operatingMode;
    }

    public String getUiPreset() {
        return uiPreset;
    }

    public long getConfigVersion() {
        return configVersion;
    }
}
