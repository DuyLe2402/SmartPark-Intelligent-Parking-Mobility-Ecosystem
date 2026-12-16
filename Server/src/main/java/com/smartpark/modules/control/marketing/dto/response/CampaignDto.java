package com.smartpark.modules.control.marketing.dto.response;

import java.time.Instant;
import java.util.UUID;

public record CampaignDto(
        UUID id,
        String code,
        String title,
        String partnerName,
        String scope,
        String discountType,
        long discountValue,
        Long maxDiscount,
        Integer usageLimit,
        long redeemedCount,
        Instant validFrom,
        Instant validUntil,
        boolean active
) {}
