package com.smartpark.modules.control.marketing.dto.request;

import java.time.Instant;

public record CreateCampaignRequest(
        String code,
        String title,
        String partnerName,
        String discountType,
        long discountValue,
        Long maxDiscount,
        Integer usageLimit,
        Instant validFrom,
        Instant validUntil,
        Integer validDays
) {}
