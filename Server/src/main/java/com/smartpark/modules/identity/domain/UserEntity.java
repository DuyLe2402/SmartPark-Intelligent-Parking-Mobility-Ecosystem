package com.smartpark.modules.identity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "users")
public class UserEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "email", length = 254, unique = true)
    private String email;

    @Column(name = "phone", nullable = false, length = 20, unique = true)
    private String phone;

    @Column(name = "smart_id", nullable = false, length = 15, unique = true)
    private String smartId;

    @Column(name = "full_name", nullable = false, length = 150)
    private String fullName;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @Column(name = "phone_verified", nullable = false)
    private boolean phoneVerified;

    @Column(name = "two_fa_enabled", nullable = false)
    private boolean twoFaEnabled;

    @Column(name = "two_fa_secret_hash")
    private String twoFaSecretHash;

    @Column(name = "pay_pin_hash")
    private String payPinHash;

    @Column(name = "pay_pin_failed_count", nullable = false)
    private int payPinFailedCount;

    @Column(name = "pay_pin_locked_until")
    private Instant payPinLockedUntil;

    @Column(name = "failed_login_count", nullable = false)
    private int failedLoginCount;

    @Column(name = "locked_until")
    private Instant lockedUntil;

    @Column(name = "default_vehicle_id")
    private UUID defaultVehicleId;

    protected UserEntity() {
    }

    public UserEntity(UUID id,
                      Instant createdAt,
                      String email,
                      String phone,
                      String smartId,
                      String fullName,
                      String passwordHash,
                      String status,
                      boolean phoneVerified,
                      boolean twoFaEnabled,
                      String twoFaSecretHash) {
        this.id = id;
        this.createdAt = createdAt;
        this.email = email;
        this.phone = phone;
        this.smartId = smartId;
        this.fullName = fullName;
        this.passwordHash = passwordHash;
        this.status = status;
        this.phoneVerified = phoneVerified;
        this.twoFaEnabled = twoFaEnabled;
        this.twoFaSecretHash = twoFaSecretHash;
        this.payPinFailedCount = 0;
        this.failedLoginCount = 0;
    }

    public UUID getId() {
        return id;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public String getSmartId() {
        return smartId;
    }

    public String getFullName() {
        return fullName;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getStatus() {
        return status;
    }

    public boolean isPhoneVerified() {
        return phoneVerified;
    }

    public boolean isTwoFaEnabled() {
        return twoFaEnabled;
    }

    public String getTwoFaSecretHash() {
        return twoFaSecretHash;
    }

    public int getFailedLoginCount() {
        return failedLoginCount;
    }

    public Instant getLockedUntil() {
        return lockedUntil;
    }

    public void recordFailedLogin(Instant now, int maxAttempts, long lockMinutes) {
        this.failedLoginCount += 1;
        if (this.failedLoginCount >= maxAttempts) {
            this.lockedUntil = now.plusSeconds(lockMinutes * 60);
        }
    }

    public void resetFailedLogins() {
        this.failedLoginCount = 0;
        this.lockedUntil = null;
    }

    public boolean isTemporarilyLocked(Instant now) {
        return lockedUntil != null && lockedUntil.isAfter(now);
    }
}
