package com.smartpark.modules.parking.application;

import com.smartpark.common.domain.VehicleType;

import java.util.Map;
import java.util.UUID;

/**
 * Cross-module read port exposing live present and active-hold counts per lot (SRS BE-02, BE-05).
 */
public interface ParkingOccupancyQueryPort {

    record OccupancyCounts(int present, int held) {
    }

    Map<VehicleType, OccupancyCounts> findOccupancyByLot(UUID lotId);
}
