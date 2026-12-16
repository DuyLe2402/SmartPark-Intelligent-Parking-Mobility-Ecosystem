package com.smartpark.modules.partner.finance.dto.response;

import java.time.Instant;
import java.util.UUID;

public record AssistedTopupHistoryItemDto(
        UUID paymentId,
        Instant createdAt,
        String recipientSmartId,
        String recipientName,
        long amount,
        String operatorName,
        String code
) {}
