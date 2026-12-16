package com.smartpark.modules.wallet.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record TopupWalletRequest(
        @Min(value = 10_000L, message = "Số tiền nạp ví phải từ 10.000đ trở lên")
        @Max(value = 50_000_000L, message = "Số tiền nạp ví tối đa 50.000.000đ mỗi lần")
        long amount,
        String channel
) {
}
