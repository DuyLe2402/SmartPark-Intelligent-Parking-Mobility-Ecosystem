package com.smartpark.modules.control.customer.dto.response;

import java.util.UUID;

public record UpdateCustomerStatusResponse(
        UUID userId,
        String smartId,
        String status
) {}
