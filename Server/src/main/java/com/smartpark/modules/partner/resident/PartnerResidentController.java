package com.smartpark.modules.partner.resident;

import com.smartpark.modules.partner.resident.dto.request.CreateResidentRequest;
import com.smartpark.modules.partner.resident.dto.response.ResidentRoomDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/partner/lots/{lotId}/residents")
public class PartnerResidentController {

    private final PartnerResidentService residentService;

    public PartnerResidentController(PartnerResidentService residentService) {
        this.residentService = residentService;
    }

    @GetMapping
    public ResponseEntity<List<ResidentRoomDto>> listResidents(@PathVariable UUID lotId) {
        return ResponseEntity.ok(residentService.listResidents(lotId));
    }

    @PostMapping
    public ResponseEntity<ResidentRoomDto> createResident(
            @PathVariable UUID lotId,
            @RequestBody CreateResidentRequest request) {
        return ResponseEntity.ok(residentService.createResident(lotId, request));
    }

    @PostMapping("/billing/{billingItemId}/collect")
    public ResponseEntity<ResidentRoomDto> collectResidentFee(
            @PathVariable UUID lotId,
            @PathVariable UUID billingItemId) {
        return ResponseEntity.ok(residentService.collectResidentFee(lotId, billingItemId));
    }
}
