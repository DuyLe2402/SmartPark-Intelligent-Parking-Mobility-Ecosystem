package com.smartpark.modules.control.payment.dto.response;

import com.smartpark.modules.control.payment.dto.common.PaymentGatewayConfig;
import com.smartpark.modules.control.payment.dto.common.TopupDenominationConfig;
import java.time.Instant;
import java.util.List;

public record PaymentConfigDto(
        int version,
        Instant effectiveAt,
        List<PaymentGatewayConfig> gateways,
        List<TopupDenominationConfig> denominations
) {}
