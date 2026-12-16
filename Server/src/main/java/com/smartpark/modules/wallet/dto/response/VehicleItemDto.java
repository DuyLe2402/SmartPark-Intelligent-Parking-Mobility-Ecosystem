package com.smartpark.modules.wallet.dto.response;

import java.util.UUID;

public record VehicleItemDto(
        UUID id,
        String plate,
        String vehicleType,
        boolean verified,
        boolean theftLocked
) {
}
