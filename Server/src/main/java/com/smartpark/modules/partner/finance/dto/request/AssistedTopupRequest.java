package com.smartpark.modules.partner.finance.dto.request;

public record AssistedTopupRequest(
        String recipientSmartId,
        long amount,
        String idempotencyKey,
        String note
) {}
