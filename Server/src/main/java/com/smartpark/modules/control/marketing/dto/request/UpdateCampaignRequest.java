package com.smartpark.modules.control.marketing.dto.request;

public record UpdateCampaignRequest(
        Boolean active,
        Long discountValue,
        Long maxDiscount,
        Integer usageLimit
) {}
