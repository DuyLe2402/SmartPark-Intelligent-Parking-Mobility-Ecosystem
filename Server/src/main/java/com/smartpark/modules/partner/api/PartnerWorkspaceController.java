package com.smartpark.modules.partner.api;

import com.smartpark.modules.partner.application.PartnerWorkspaceService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Partner lot-scoped endpoints (SRS V.6 & V.8: /api/v1/partner/lots/{lotId}/*).
 */
@RestController
@RequestMapping("/api/v1/partner/lots/{lotId}")
public class PartnerWorkspaceController {

    private final PartnerWorkspaceService partnerWorkspaceService;

    public PartnerWorkspaceController(PartnerWorkspaceService partnerWorkspaceService) {
        this.partnerWorkspaceService = partnerWorkspaceService;
    }

    @GetMapping("/workspace")
    public ResponseEntity<PartnerWorkspaceDtos.PartnerWorkspaceResponse> getWorkspace(@PathVariable UUID lotId) {
        return ResponseEntity.ok(partnerWorkspaceService.getWorkspace(lotId));
    }

    @GetMapping("/capacity")
    public ResponseEntity<PartnerWorkspaceDtos.LotCapacitySummaryResponse> getCapacity(@PathVariable UUID lotId) {
        return ResponseEntity.ok(partnerWorkspaceService.getCapacity(lotId));
    }
}
