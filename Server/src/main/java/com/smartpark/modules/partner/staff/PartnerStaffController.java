package com.smartpark.modules.partner.staff;

import com.smartpark.modules.partner.staff.dto.request.CreateStaffRequest;
import com.smartpark.modules.partner.staff.dto.request.UpdateStaffStatusRequest;
import com.smartpark.modules.partner.staff.dto.response.StaffMemberDto;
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
@RequestMapping("/api/v1/partner/lots/{lotId}/staff")
public class PartnerStaffController {

    private final PartnerStaffService staffService;

    public PartnerStaffController(PartnerStaffService staffService) {
        this.staffService = staffService;
    }

    @GetMapping
    public ResponseEntity<List<StaffMemberDto>> listStaff(@PathVariable UUID lotId) {
        return ResponseEntity.ok(staffService.listStaff(lotId));
    }

    @PostMapping
    public ResponseEntity<StaffMemberDto> createStaff(
            @PathVariable UUID lotId,
            @RequestBody CreateStaffRequest request) {
        return ResponseEntity.ok(staffService.createStaff(lotId, request));
    }

    @PatchMapping("/{roleGrantId}")
    public ResponseEntity<StaffMemberDto> updateStaffStatus(
            @PathVariable UUID lotId,
            @PathVariable UUID roleGrantId,
            @RequestBody UpdateStaffStatusRequest request) {
        return ResponseEntity.ok(staffService.updateStaffStatus(lotId, roleGrantId, request));
    }
}
