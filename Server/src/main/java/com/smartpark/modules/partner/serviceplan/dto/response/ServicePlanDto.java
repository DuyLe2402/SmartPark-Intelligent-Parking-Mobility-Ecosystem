package com.smartpark.modules.partner.serviceplan.dto.response;

import java.util.UUID;

public record ServicePlanDto(
        UUID id,
        String name,
        String vehicleType,
        long price,
        int validDays,
        boolean active
) {}
