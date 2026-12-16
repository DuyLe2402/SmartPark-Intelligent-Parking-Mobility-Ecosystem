package com.smartpark.modules.control.capacity;

import com.smartpark.modules.control.capacity.dto.request.AdjustCapacityRequest;
import com.smartpark.modules.control.capacity.dto.response.AdjustCapacityResponse;
import com.smartpark.modules.control.capacity.dto.response.VehicleCapacityItem;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/super-admin/lots")
public class ControlCapacityController {

    private final CapacityManagementService capacityManagementService;

    public ControlCapacityController(CapacityManagementService capacityManagementService) {
        this.capacityManagementService = capacityManagementService;
    }

    @GetMapping("/{lotId}/capacities")
    public ResponseEntity<List<VehicleCapacityItem>> getLotCapacities(@PathVariable UUID lotId) {
        return ResponseEntity.ok(capacityManagementService.getLotCapacities(lotId));
    }

    @PatchMapping("/{lotId}/capacity")
    public ResponseEntity<AdjustCapacityResponse> adjustLotCapacity(
            @PathVariable UUID lotId,
            @RequestBody AdjustCapacityRequest request) {
        return ResponseEntity.ok(capacityManagementService.adjustLotCapacity(lotId, request));
    }
}
