package com.smartpark.modules.control.payment.dto.common;

public record PaymentGatewayConfig(
        String code,
        String name,
        boolean enabled,
        double feePercent,
        String note
) {}
