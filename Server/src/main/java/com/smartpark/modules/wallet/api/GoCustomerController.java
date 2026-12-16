package com.smartpark.modules.wallet.api;

import com.smartpark.modules.wallet.application.GoCustomerService;
import com.smartpark.modules.wallet.dto.request.AddVehicleRequest;
import com.smartpark.modules.wallet.dto.request.CreateReservationRequest;
import com.smartpark.modules.wallet.dto.request.ToggleAutoPayRequest;
import com.smartpark.modules.wallet.dto.request.ToggleTheftLockRequest;
import com.smartpark.modules.wallet.dto.request.TopupWalletRequest;
import com.smartpark.modules.wallet.dto.request.UpdateParkingNoteRequest;
import com.smartpark.modules.wallet.dto.response.GoDashboardResponse;
import com.smartpark.modules.wallet.dto.response.SmartPassQrResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Live SmartPark Go customer APIs (SRS V.6: /api/v1/me/*).
 */
@RestController
@RequestMapping("/api/v1/me")
public class GoCustomerController {

    private final GoCustomerService goCustomerService;

    public GoCustomerController(GoCustomerService goCustomerService) {
        this.goCustomerService = goCustomerService;
    }

    @GetMapping("/dashboard")
    public ResponseEntity<GoDashboardResponse> getDashboard() {
        return ResponseEntity.ok(goCustomerService.getDashboard());
    }

    @PostMapping("/smartpass-qr")
    public ResponseEntity<SmartPassQrResponse> issueSmartPassQr() {
        return ResponseEntity.ok(goCustomerService.issueSmartPassQr());
    }

    @PostMapping("/wallet/topup")
    public ResponseEntity<GoDashboardResponse> topup(
            @Valid @RequestBody TopupWalletRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return ResponseEntity.ok(goCustomerService.topupWallet(request, idempotencyKey));
    }

    @PatchMapping("/wallet/auto-pay")
    public ResponseEntity<GoDashboardResponse> toggleAutoPay(
            @Valid @RequestBody ToggleAutoPayRequest request) {
        return ResponseEntity.ok(goCustomerService.toggleAutoPay(request));
    }

    @PostMapping("/sessions/{sessionId}/pay")
    public ResponseEntity<GoDashboardResponse> paySession(
            @PathVariable UUID sessionId,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return ResponseEntity.ok(goCustomerService.payMySession(sessionId, idempotencyKey));
    }

    @PatchMapping("/sessions/{sessionId}/note")
    public ResponseEntity<GoDashboardResponse> updateParkingNote(
            @PathVariable UUID sessionId,
            @Valid @RequestBody UpdateParkingNoteRequest request) {
        return ResponseEntity.ok(goCustomerService.updateParkingNote(sessionId, request));
    }

    @PostMapping("/reservations")
    public ResponseEntity<GoDashboardResponse> createReservation(
            @Valid @RequestBody CreateReservationRequest request) {
        return ResponseEntity.ok(goCustomerService.createReservation(request));
    }

    @DeleteMapping("/reservations/{reservationId}")
    public ResponseEntity<GoDashboardResponse> cancelReservation(@PathVariable UUID reservationId) {
        return ResponseEntity.ok(goCustomerService.cancelReservation(reservationId));
    }

    @PostMapping("/vehicles")
    public ResponseEntity<GoDashboardResponse> addVehicle(
            @Valid @RequestBody AddVehicleRequest request) {
        return ResponseEntity.ok(goCustomerService.addVehicle(request));
    }

    @PatchMapping("/vehicles/{vehicleId}/theft-lock")
    public ResponseEntity<GoDashboardResponse> toggleTheftLock(
            @PathVariable UUID vehicleId,
            @Valid @RequestBody ToggleTheftLockRequest request) {
        return ResponseEntity.ok(goCustomerService.toggleTheftLock(vehicleId, request));
    }

    @DeleteMapping("/vehicles/{vehicleId}")
    public ResponseEntity<GoDashboardResponse> removeVehicle(@PathVariable UUID vehicleId) {
        return ResponseEntity.ok(goCustomerService.removeVehicle(vehicleId));
    }
}
