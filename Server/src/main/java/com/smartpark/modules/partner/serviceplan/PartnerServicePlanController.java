package com.smartpark.modules.partner.serviceplan;

import com.smartpark.modules.partner.serviceplan.dto.request.CreateServicePlanRequest;
import com.smartpark.modules.partner.serviceplan.dto.request.UpdateServicePlanRequest;
import com.smartpark.modules.partner.serviceplan.dto.response.ServicePlanDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/partner/lots/{lotId}/services")
public class PartnerServicePlanController {

    private final PartnerServicePlanService servicePlanService;

    public PartnerServicePlanController(PartnerServicePlanService servicePlanService) {
        this.servicePlanService = servicePlanService;
    }

    @GetMapping
    public ResponseEntity<List<ServicePlanDto>> listServices(@PathVariable UUID lotId) {
        return ResponseEntity.ok(servicePlanService.listServices(lotId));
    }

    @PostMapping
    public ResponseEntity<ServicePlanDto> createService(
            @PathVariable UUID lotId,
            @RequestBody CreateServicePlanRequest request) {
        return ResponseEntity.ok(servicePlanService.createService(lotId, request));
    }

    @PatchMapping("/{planId}")
    public ResponseEntity<ServicePlanDto> updateService(
            @PathVariable UUID lotId,
            @PathVariable UUID planId,
            @RequestBody UpdateServicePlanRequest request) {
        return ResponseEntity.ok(servicePlanService.updateService(lotId, planId, request));
    }
}
