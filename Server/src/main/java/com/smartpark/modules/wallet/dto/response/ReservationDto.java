package com.smartpark.modules.wallet.dto.response;

import java.time.Instant;
import java.util.UUID;

public record ReservationDto(
        UUID id,
        UUID lotId,
        String lotName,
        String plate,
        String vehicleType,
        Instant arrivalAt,
        Instant holdUntil,
        String status
) {
}
