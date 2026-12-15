package com.smartpark.modules.partner.api;

import com.smartpark.modules.partner.application.PartnerCrudService;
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

/**
 * Live Partner CRUD endpoints for Residents, Services/Pass Plans, and Staff (SRS A03, A09, A28-A35, A44-A49).
 */
@RestController
@RequestMapping("/api/v1/partner/lots/{lotId}")
public class PartnerCrudController {

    private final PartnerCrudService crudService;

    public PartnerCrudController(PartnerCrudService crudService) {
        this.crudService = crudService;
    }

    @GetMapping("/residents")
    public ResponseEntity<List<PartnerCrudService.ResidentRoomDto>> listResidents(@PathVariable UUID lotId) {
        return ResponseEntity.ok(crudService.listResidents(lotId));
    }

    @PostMapping("/residents")
    public ResponseEntity<PartnerCrudService.ResidentRoomDto> createResident(
            @PathVariable UUID lotId,
            @RequestBody PartnerCrudService.CreateResidentRequest request) {
        return ResponseEntity.ok(crudService.createResident(lotId, request));
    }

    @PostMapping("/residents/billing/{billingItemId}/collect")
    public ResponseEntity<PartnerCrudService.ResidentRoomDto> collectResidentFee(
            @PathVariable UUID lotId,
            @PathVariable UUID billingItemId) {
        return ResponseEntity.ok(crudService.collectResidentFee(lotId, billingItemId));
    }

    @GetMapping("/services")
    public ResponseEntity<List<PartnerCrudService.ServicePlanDto>> listServices(@PathVariable UUID lotId) {
        return ResponseEntity.ok(crudService.listServices(lotId));
    }

    @PostMapping("/services")
    public ResponseEntity<PartnerCrudService.ServicePlanDto> createService(
            @PathVariable UUID lotId,
            @RequestBody PartnerCrudService.CreateServicePlanRequest request) {
        return ResponseEntity.ok(crudService.createService(lotId, request));
    }

    @PatchMapping("/services/{planId}")
    public ResponseEntity<PartnerCrudService.ServicePlanDto> updateService(
            @PathVariable UUID lotId,
            @PathVariable UUID planId,
            @RequestBody PartnerCrudService.UpdateServicePlanRequest request) {
        return ResponseEntity.ok(crudService.updateService(lotId, planId, request));
    }

    @GetMapping("/staff")
    public ResponseEntity<List<PartnerCrudService.StaffMemberDto>> listStaff(@PathVariable UUID lotId) {
        return ResponseEntity.ok(crudService.listStaff(lotId));
    }

    @PostMapping("/staff")
    public ResponseEntity<PartnerCrudService.StaffMemberDto> createStaff(
            @PathVariable UUID lotId,
            @RequestBody PartnerCrudService.CreateStaffRequest request) {
        return ResponseEntity.ok(crudService.createStaff(lotId, request));
    }

    @PatchMapping("/staff/{roleGrantId}")
    public ResponseEntity<PartnerCrudService.StaffMemberDto> updateStaffStatus(
            @PathVariable UUID lotId,
            @PathVariable UUID roleGrantId,
            @RequestBody PartnerCrudService.UpdateStaffStatusRequest request) {
        return ResponseEntity.ok(crudService.updateStaffStatus(lotId, roleGrantId, request));
    }
}
