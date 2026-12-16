package com.smartpark.modules.partner.finance.dto.response;

import java.time.Instant;
import java.util.UUID;

public record PartnerSettlementSummaryDto(
        UUID settlementId,
        Instant periodStart,
        Instant periodEnd,
        long grossAmount,
        long commissionAmount,
        long netPayoutAmount,
        String status,
        String transferRef,
        Instant paidAt
) {}
