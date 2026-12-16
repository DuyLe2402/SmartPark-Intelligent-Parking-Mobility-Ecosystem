package com.smartpark.modules.wallet.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AddVehicleRequest(
        @NotBlank(message = "Vui lòng nhập biển số phương tiện")
        @Size(min = 5, max = 20, message = "Biển số phương tiện phải từ 5 đến 20 ký tự")
        String plate,
        String vehicleType
) {
}
