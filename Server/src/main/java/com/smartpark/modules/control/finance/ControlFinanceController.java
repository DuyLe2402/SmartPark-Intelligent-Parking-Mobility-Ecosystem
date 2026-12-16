package com.smartpark.modules.control.finance;

import com.smartpark.modules.control.finance.dto.request.SettlePartnerRequest;
import com.smartpark.modules.control.finance.dto.response.FinanceOverviewDto;
import com.smartpark.modules.control.finance.dto.response.SettlementItemDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/super-admin/finance")
public class ControlFinanceController {

    private final FinanceSettlementService financeSettlementService;

    public ControlFinanceController(FinanceSettlementService financeSettlementService) {
        this.financeSettlementService = financeSettlementService;
    }

    @GetMapping("/overview")
    public ResponseEntity<FinanceOverviewDto> getFinanceOverview() {
        return ResponseEntity.ok(financeSettlementService.getFinanceOverview());
    }

    @PostMapping("/settlements/{lotId}/settle")
    public ResponseEntity<SettlementItemDto> settlePartnerLot(
            @PathVariable UUID lotId,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestBody(required = false) SettlePartnerRequest request) {
        return ResponseEntity.ok(financeSettlementService.settlePartnerLot(lotId, request, idempotencyKey));
    }
}
