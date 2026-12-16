package com.smartpark.modules.control.payment;

import com.smartpark.modules.control.payment.dto.request.UpdatePaymentConfigRequest;
import com.smartpark.modules.control.payment.dto.response.PaymentConfigDto;
import com.smartpark.modules.control.shared.ControlHttpHeaderSupport;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/super-admin/payments")
public class ControlPaymentConfigController {

    private final PaymentConfigurationService paymentConfigurationService;

    public ControlPaymentConfigController(PaymentConfigurationService paymentConfigurationService) {
        this.paymentConfigurationService = paymentConfigurationService;
    }

    @GetMapping("/config")
    public ResponseEntity<PaymentConfigDto> getPaymentConfig() {
        PaymentConfigDto cfg = paymentConfigurationService.getPaymentConfig();
        return ResponseEntity.ok().eTag(String.valueOf(cfg.version())).body(cfg);
    }

    @PutMapping("/config")
    public ResponseEntity<PaymentConfigDto> updatePaymentConfig(
            @RequestHeader(value = "If-Match", required = false) String ifMatch,
            @RequestBody UpdatePaymentConfigRequest request) {
        PaymentConfigDto cfg = paymentConfigurationService.updatePaymentConfig(
                request,
                ControlHttpHeaderSupport.parseOptionalVersion(ifMatch)
        );
        return ResponseEntity.ok().eTag(String.valueOf(cfg.version())).body(cfg);
    }
}
