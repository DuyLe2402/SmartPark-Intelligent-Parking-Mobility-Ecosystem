package com.smartpark.modules.partner.resident.dto.request;

public record CreateResidentRequest(
        String roomCode,
        String residentName,
        String plate,
        String vehicleType,
        long monthlyFee
) {}
