package com.smartpark.modules.partner.serviceplan.dto.request;

public record CreateServicePlanRequest(
        String name,
        String vehicleType,
        long price,
        Integer validDays
) {}
