package com.smartpark.modules.partner.finance.dto.response;

import java.util.List;
import java.util.UUID;

public record PartnerFinanceOverviewDto(
        UUID lotId,
        long parkingRevenueVnd,
        long residentRevenueVnd,
        long assistedTopupCashVnd,
        long pendingSettlementVnd,
        long paidSettlementVnd,
        List<PartnerSettlementSummaryDto> settlements,
        List<AssistedTopupHistoryItemDto> recentAssistedTopups
) {}
