package com.smartpark.modules.control.staff;

import com.smartpark.modules.control.staff.dto.request.CreateControlStaffRequest;
import com.smartpark.modules.control.staff.dto.request.UpdateControlStaffRequest;
import com.smartpark.modules.control.staff.dto.response.ControlStaffDto;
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
@RequestMapping("/api/v1/super-admin/staff")
public class ControlStaffController {

    private final ControlStaffService controlStaffService;

    public ControlStaffController(ControlStaffService controlStaffService) {
        this.controlStaffService = controlStaffService;
    }

    @GetMapping
    public ResponseEntity<List<ControlStaffDto>> listControlStaff() {
        return ResponseEntity.ok(controlStaffService.listControlStaff());
    }

    @PostMapping
    public ResponseEntity<ControlStaffDto> createControlStaff(
            @RequestBody CreateControlStaffRequest request) {
        return ResponseEntity.ok(controlStaffService.createControlStaff(request));
    }

    @PatchMapping("/{roleGrantId}")
    public ResponseEntity<ControlStaffDto> updateControlStaff(
            @PathVariable UUID roleGrantId,
            @RequestBody UpdateControlStaffRequest request) {
        return ResponseEntity.ok(controlStaffService.updateControlStaff(roleGrantId, request));
    }
}
