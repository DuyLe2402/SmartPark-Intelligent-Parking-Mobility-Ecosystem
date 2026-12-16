package com.smartpark.modules.parking.api;

import com.smartpark.modules.parking.api.dto.request.GateExitRequest;
import com.smartpark.modules.parking.api.dto.request.GatePayRequest;
import com.smartpark.modules.parking.application.PartnerParkingService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * Live Partner lot & gate operations endpoints (SRS V.6: /api/v1/partner/lots/*).
 */
@RestController
@RequestMapping("/api/v1/partner/lots")
public class PartnerParkingController {

    private final PartnerParkingService partnerParkingService;

    public PartnerParkingController(PartnerParkingService partnerParkingService) {
        this.partnerParkingService = partnerParkingService;
    }

    @GetMapping
    public ResponseEntity<List<PartnerParkingService.PartnerLotItemDto>> listMyLots() {
        return ResponseEntity.ok(partnerParkingService.listAccessibleLots());
    }

    @GetMapping("/{lotId}/sessions")
    public ResponseEntity<List<PartnerParkingService.PartnerSessionDto>> listSessions(@PathVariable UUID lotId) {
        return ResponseEntity.ok(partnerParkingService.listLotSessions(lotId));
    }

    @PostMapping("/{lotId}/sessions/entry")
    public ResponseEntity<PartnerParkingService.PartnerSessionDto> recordEntry(
            @PathVariable UUID lotId,
            @RequestBody PartnerParkingService.RecordEntryRequest request) {
        return ResponseEntity.ok(partnerParkingService.recordEntry(lotId, request));
    }

    @PostMapping("/{lotId}/sessions/{sessionId}/pay")
    public ResponseEntity<PartnerParkingService.PartnerSessionDto> markPaid(
            @PathVariable UUID lotId,
            @PathVariable UUID sessionId,
            @RequestBody(required = false) GatePayRequest request) {
        return ResponseEntity.ok(partnerParkingService.markSessionPaid(lotId, sessionId, request));
    }

    @PostMapping("/{lotId}/sessions/{sessionId}/exit")
    public ResponseEntity<PartnerParkingService.PartnerSessionDto> confirmExit(
            @PathVariable UUID lotId,
            @PathVariable UUID sessionId,
            @RequestBody(required = false) GateExitRequest request) {
        return ResponseEntity.ok(partnerParkingService.confirmSessionExit(lotId, sessionId, request));
    }
}
