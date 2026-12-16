package com.smartpark.modules.control.capacity.dto.request;

public record VehicleCapacityAdjustment(
        String vehicleType,
        int newCapacity,
        Integer newReservationQuota
) {}
