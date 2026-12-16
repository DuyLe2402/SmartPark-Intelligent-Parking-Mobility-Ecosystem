package com.smartpark.modules.control.finance.dto.response;

import java.time.Instant;
import java.util.UUID;

public record LedgerEntryDto(
        UUID id,
        Instant createdAt,
        String smartId,
        String customerName,
        String balanceType,
        String type,
        long delta,
        long balanceAfter
) {}
