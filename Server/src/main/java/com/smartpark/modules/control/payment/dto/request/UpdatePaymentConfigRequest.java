package com.smartpark.modules.control.payment.dto.request;

import com.smartpark.modules.control.payment.dto.common.PaymentGatewayConfig;
import com.smartpark.modules.control.payment.dto.common.TopupDenominationConfig;
import java.util.List;

public record UpdatePaymentConfigRequest(
        List<PaymentGatewayConfig> gateways,
        List<TopupDenominationConfig> denominations,
        Integer expectedVersion,
        String reason
) {}
