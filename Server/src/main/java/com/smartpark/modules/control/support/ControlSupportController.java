package com.smartpark.modules.control.support;

import com.smartpark.modules.control.support.dto.request.CreateDisputeRequest;
import com.smartpark.modules.control.support.dto.request.UpdateDisputeRequest;
import com.smartpark.modules.control.support.dto.response.DisputeTicketDto;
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
@RequestMapping("/api/v1/super-admin/disputes")
public class ControlSupportController {

    private final SupportDisputeService supportDisputeService;

    public ControlSupportController(SupportDisputeService supportDisputeService) {
        this.supportDisputeService = supportDisputeService;
    }

    @GetMapping
    public ResponseEntity<List<DisputeTicketDto>> listDisputes() {
        return ResponseEntity.ok(supportDisputeService.listDisputes());
    }

    @PostMapping
    public ResponseEntity<DisputeTicketDto> createDispute(@RequestBody CreateDisputeRequest request) {
        return ResponseEntity.ok(supportDisputeService.createDispute(request));
    }

    @PatchMapping("/{ticketId}")
    public ResponseEntity<DisputeTicketDto> updateDispute(
            @PathVariable UUID ticketId,
            @RequestBody UpdateDisputeRequest request) {
        return ResponseEntity.ok(supportDisputeService.updateDispute(ticketId, request));
    }
}
