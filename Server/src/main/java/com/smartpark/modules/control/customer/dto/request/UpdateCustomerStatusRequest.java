package com.smartpark.modules.control.customer.dto.request;

public record UpdateCustomerStatusRequest(
        String status,
        String reason
) {}
