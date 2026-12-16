package com.smartpark.modules.wallet.dto.request;

import jakarta.validation.constraints.Size;

public record UpdateParkingNoteRequest(
        @Size(max = 200, message = "Ghi chú vị trí đỗ tối đa 200 ký tự")
        String note
) {
}
