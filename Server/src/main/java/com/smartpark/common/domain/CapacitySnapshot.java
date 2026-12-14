package com.smartpark.common.domain;

/**
 * Capacity-based parking invariant (SRS BR-V3-01, BE-05):
 * available = capacity - present - held (never individual bay allocation).
 */
public record CapacitySnapshot(
        VehicleType vehicleType,
        int capacity,
        int present,
        int held,
        int available,
        int reservationQuota,
        long version
) {
    public static CapacitySnapshot compute(VehicleType vehicleType,
                                           int capacity,
                                           int present,
                                           int held,
                                           int reservationQuota,
                                           long version) {
        if (capacity < 0 || present < 0 || held < 0 || reservationQuota < 0) {
            throw new IllegalArgumentException("Capacity counters must be non-negative");
        }
        int available = Math.max(0, capacity - present - held);
        return new CapacitySnapshot(vehicleType, capacity, present, held, available, reservationQuota, version);
    }

    public boolean canAcceptNewEntry() {
        return available > 0;
    }

    public boolean canReduceCapacityTo(int newCapacity) {
        return newCapacity >= 0 && newCapacity >= (present + held);
    }
}
