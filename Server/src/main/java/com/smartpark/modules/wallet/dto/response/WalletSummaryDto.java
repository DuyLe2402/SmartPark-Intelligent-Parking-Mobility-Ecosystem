package com.smartpark.modules.wallet.dto.response;

import java.util.UUID;

public record WalletSummaryDto(
        UUID walletId,
        long mainBalance,
        long bonusBalance,
        boolean oneTapEnabled,
        boolean creditEnabled,
        long creditLimit,
        long creditUsed,
        String creditStatus
) {
}
