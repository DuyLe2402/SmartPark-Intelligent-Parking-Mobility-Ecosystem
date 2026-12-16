package com.smartpark.modules.partner.finance.dto.response;

import java.util.UUID;

public record AssistedTopupResponse(
        UUID paymentId,
        UUID topupOrderId,
        String orderCode,
        String recipientSmartId,
        String recipientName,
        long amount,
        long newMainBalance,
        boolean idempotentReplay
) {}
