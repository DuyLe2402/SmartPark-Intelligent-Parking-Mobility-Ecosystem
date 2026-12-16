package com.smartpark.modules.control.finance.dto.response;

import java.time.Instant;
import java.util.UUID;

public record SettlementItemDto(
        UUID settlementId,
        UUID lotId,
        String lotName,
        String ownerName,
        long grossAmount,
        long refundAmount,
        long commissionAmount,
        long netPayoutAmount,
        long unsettledGrossAmount,
        long unsettledRefundAmount,
        long unsettledNetAmount,
        String status,
        String transferRef,
        Instant paidAt
) {}
