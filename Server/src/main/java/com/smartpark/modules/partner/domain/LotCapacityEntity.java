package com.smartpark.modules.partner.domain;

import com.smartpark.common.domain.VehicleType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "lot_capacities")
public class LotCapacityEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "lot_id", nullable = false)
    private UUID lotId;

    @Enumerated(EnumType.STRING)
    @Column(name = "vehicle_type", nullable = false, length = 20)
    private VehicleType vehicleType;

    @Column(name = "capacity", nullable = false)
    private int capacity;

    @Column(name = "reservation_quota", nullable = false)
    private int reservationQuota;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected LotCapacityEntity() {
    }

    public UUID getId() {
        return id;
    }

    public UUID getLotId() {
        return lotId;
    }

    public VehicleType getVehicleType() {
        return vehicleType;
    }

    public int getCapacity() {
        return capacity;
    }

    public int getReservationQuota() {
        return reservationQuota;
    }

    public long getVersion() {
        return version;
    }
}
