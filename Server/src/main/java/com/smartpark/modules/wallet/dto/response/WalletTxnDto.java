package com.smartpark.modules.wallet.dto.response;

import java.time.Instant;
import java.util.UUID;

public record WalletTxnDto(
        UUID id,
        Instant createdAt,
        String balanceType,
        String type,
        long delta,
        long balanceAfter
) {
}
