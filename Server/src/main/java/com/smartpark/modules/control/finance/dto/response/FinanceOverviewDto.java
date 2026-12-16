package com.smartpark.modules.control.finance.dto.response;

import java.util.List;

public record FinanceOverviewDto(
        double commissionRatePercent,
        long totalGrossVnd,
        long totalRefundVnd,
        long totalCommissionVnd,
        long totalNetPayoutVnd,
        long totalPaidOutVnd,
        long totalUnsettledNetVnd,
        List<SettlementItemDto> settlements,
        List<LedgerEntryDto> recentLedger
) {}
