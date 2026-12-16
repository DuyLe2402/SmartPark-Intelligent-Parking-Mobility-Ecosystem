package com.smartpark.modules.partner.serviceplan.dto.request;

public record UpdateServicePlanRequest(
        Long price,
        Boolean active
) {}
