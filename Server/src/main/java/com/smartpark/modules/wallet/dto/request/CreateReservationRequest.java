package com.smartpark.modules.wallet.dto.request;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record CreateReservationRequest(
        @NotNull(message = "Vui lòng chọn bãi xe cần đặt chỗ")
        UUID lotId,
        UUID vehicleId,
        Integer arrivalInMinutes
) {
}
