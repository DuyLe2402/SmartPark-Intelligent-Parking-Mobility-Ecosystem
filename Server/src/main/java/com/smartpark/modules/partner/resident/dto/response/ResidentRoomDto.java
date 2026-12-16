package com.smartpark.modules.partner.resident.dto.response;

import java.util.UUID;

public record ResidentRoomDto(
        UUID billingItemId,
        UUID unitId,
        String roomCode,
        String residentName,
        String plate,
        String vehicleType,
        long monthlyFee,
        boolean paid,
        String status
) {}
