package com.smartpark.modules.wallet.dto.response;

import java.time.Instant;
import java.util.UUID;

public record CustomerSessionDto(
        UUID id,
        UUID lotId,
        String lotName,
        String plate,
        String vehicleType,
        Instant entryAt,
        Instant paidAt,
        Instant exitAt,
        long totalFee,
        String status,
        String parkingNote
) {
}
