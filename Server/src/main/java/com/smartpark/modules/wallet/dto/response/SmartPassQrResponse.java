package com.smartpark.modules.wallet.dto.response;

import java.time.Instant;

public record SmartPassQrResponse(
        String qrToken,
        String smartId,
        Instant issuedAt,
        Instant expiresAt,
        int ttlSeconds
) {
}
