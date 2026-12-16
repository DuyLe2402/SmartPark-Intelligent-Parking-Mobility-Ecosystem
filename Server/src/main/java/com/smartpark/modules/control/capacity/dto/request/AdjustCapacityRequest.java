package com.smartpark.modules.control.capacity.dto.request;

import java.util.List;

public record AdjustCapacityRequest(
        String vehicleType,
        Integer newCapacity,
        Integer newReservationQuota,
        List<VehicleCapacityAdjustment> adjustments,
        Integer newTotalCapacity,
        String reason
) {}
