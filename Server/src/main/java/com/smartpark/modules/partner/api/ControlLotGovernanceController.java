package com.smartpark.modules.partner.api;

import com.smartpark.modules.partner.application.LotCapabilityGovernanceService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Platform Control governance endpoints for lot model & capabilities (SRS V4.2: S49 / V31-01 / BE-04).
 */
@RestController
@RequestMapping("/api/v1/super-admin/lots/{lotId}")
public class ControlLotGovernanceController {

    private final LotCapabilityGovernanceService capabilityGovernanceService;

    public ControlLotGovernanceController(LotCapabilityGovernanceService capabilityGovernanceService) {
        this.capabilityGovernanceService = capabilityGovernanceService;
    }

    @GetMapping("/capabilities")
    public ResponseEntity<PartnerWorkspaceDtos.LotCapabilitiesResponse> getLotCapabilities(@PathVariable UUID lotId) {
        PartnerWorkspaceDtos.LotCapabilitiesResponse response =
                capabilityGovernanceService.getPlatformLotCapabilities(lotId);
        return ResponseEntity.ok()
                .eTag(String.valueOf(response.configVersion()))
                .body(response);
    }

    @PatchMapping("/capabilities")
    public ResponseEntity<PartnerWorkspaceDtos.LotCapabilitiesResponse> updateLotCapabilities(
            @PathVariable UUID lotId,
            @RequestHeader(value = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @Valid @RequestBody PartnerWorkspaceDtos.UpdateLotCapabilitiesRequest request) {
        PartnerWorkspaceDtos.LotCapabilitiesResponse response =
                capabilityGovernanceService.updatePlatformLotCapabilities(lotId, ifMatch, request);
        return ResponseEntity.ok()
                .eTag(String.valueOf(response.configVersion()))
                .body(response);
    }
}
