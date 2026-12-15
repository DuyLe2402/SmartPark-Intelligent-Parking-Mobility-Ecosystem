package com.smartpark.modules.partner.api;

import com.smartpark.modules.partner.application.ControlOperationsService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * Live Control Portal APIs backed by PostgreSQL (SRS S02, S14, S15, S21-S24, S49).
 */
@RestController
@RequestMapping("/api/v1/super-admin")
public class ControlOperationsController {

    private final ControlOperationsService operationsService;

    public ControlOperationsController(ControlOperationsService operationsService) {
        this.operationsService = operationsService;
    }

    @GetMapping("/lots")
    public ResponseEntity<List<ControlOperationsService.LotLiveSummaryDto>> listLots() {
        return ResponseEntity.ok(operationsService.listControlLots());
    }

    @GetMapping("/sessions")
    public ResponseEntity<List<ControlOperationsService.SystemSessionDto>> listSessions(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String q) {
        return ResponseEntity.ok(operationsService.listControlSessions(status, q));
    }

    @GetMapping("/postpaid")
    public ResponseEntity<List<ControlOperationsService.PostpaidAccountDto>> listPostpaid() {
        return ResponseEntity.ok(operationsService.listPostpaidAccounts());
    }

    @PatchMapping("/postpaid/{userId}")
    public ResponseEntity<ControlOperationsService.PostpaidAccountDto> updatePostpaid(
            @PathVariable UUID userId,
            @RequestBody ControlOperationsService.UpdatePostpaidRequest request) {
        return ResponseEntity.ok(operationsService.updatePostpaidAccount(userId, request));
    }

    @GetMapping("/audit-logs")
    public ResponseEntity<List<ControlOperationsService.AuditLogItemDto>> listAuditLogs() {
        return ResponseEntity.ok(operationsService.listAuditLogs());
    }

    @GetMapping("/customers")
    public ResponseEntity<List<ControlOperationsService.CustomerSummaryDto>> listCustomers() {
        return ResponseEntity.ok(operationsService.listCustomers());
    }

    @GetMapping("/partners")
    public ResponseEntity<List<ControlOperationsService.PartnerSummaryDto>> listPartners() {
        return ResponseEntity.ok(operationsService.listPartners());
    }

    @PatchMapping("/partners/{lotId}/status")
    public ResponseEntity<ControlOperationsService.PartnerSummaryDto> updatePartnerStatus(
            @PathVariable UUID lotId,
            @RequestBody ControlOperationsService.UpdatePartnerStatusRequest request) {
        return ResponseEntity.ok(operationsService.updatePartnerStatus(lotId, request));
    }

    @GetMapping("/kyc-vehicles")
    public ResponseEntity<List<ControlOperationsService.KycVehicleItemDto>> listKycVehicles() {
        return ResponseEntity.ok(operationsService.listKycVehicles());
    }

    @PatchMapping("/kyc-vehicles/{vehicleId}")
    public ResponseEntity<ControlOperationsService.KycVehicleItemDto> reviewKycVehicle(
            @PathVariable UUID vehicleId,
            @RequestBody ControlOperationsService.ReviewKycRequest request) {
        return ResponseEntity.ok(operationsService.reviewKycVehicle(vehicleId, request));
    }

    @GetMapping("/settings/maintenance")
    public ResponseEntity<ControlOperationsService.MaintenanceStateDto> getMaintenance() {
        return ResponseEntity.ok(operationsService.getMaintenanceState());
    }

    @org.springframework.web.bind.annotation.PostMapping("/settings/maintenance")
    public ResponseEntity<ControlOperationsService.MaintenanceStateDto> toggleMaintenance(
            @RequestBody ControlOperationsService.ToggleMaintenanceRequest request) {
        return ResponseEntity.ok(operationsService.toggleMaintenance(request));
    }
}
