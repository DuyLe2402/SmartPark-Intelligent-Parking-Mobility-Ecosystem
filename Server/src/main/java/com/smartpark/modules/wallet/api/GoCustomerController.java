package com.smartpark.modules.wallet.api;

import com.smartpark.modules.wallet.application.GoCustomerService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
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
    public ResponseEntity<GoCustomerService.GoDashboardResponse> getDashboard() {
        return ResponseEntity.ok(goCustomerService.getDashboard());
    }

    @PostMapping("/wallet/topup")
    public ResponseEntity<GoCustomerService.GoDashboardResponse> topup(
            @RequestBody GoCustomerService.TopupRequest request) {
        return ResponseEntity.ok(goCustomerService.topupWallet(request));
    }

    @PostMapping("/sessions/{sessionId}/pay")
    public ResponseEntity<GoCustomerService.GoDashboardResponse> paySession(@PathVariable UUID sessionId) {
        return ResponseEntity.ok(goCustomerService.payMySession(sessionId));
    }

    @PostMapping("/reservations")
    public ResponseEntity<GoCustomerService.GoDashboardResponse> createReservation(
            @RequestBody GoCustomerService.CreateReservationRequest request) {
        return ResponseEntity.ok(goCustomerService.createReservation(request));
    }

    @PostMapping("/vehicles")
    public ResponseEntity<GoCustomerService.GoDashboardResponse> addVehicle(
            @RequestBody GoCustomerService.AddVehicleRequest request) {
        return ResponseEntity.ok(goCustomerService.addVehicle(request));
    }

    @org.springframework.web.bind.annotation.PatchMapping("/vehicles/{vehicleId}/theft-lock")
    public ResponseEntity<GoCustomerService.GoDashboardResponse> toggleTheftLock(
            @PathVariable UUID vehicleId,
            @RequestBody GoCustomerService.ToggleTheftLockRequest request) {
        return ResponseEntity.ok(goCustomerService.toggleTheftLock(vehicleId, request));
    }

    @org.springframework.web.bind.annotation.DeleteMapping("/vehicles/{vehicleId}")
    public ResponseEntity<GoCustomerService.GoDashboardResponse> removeVehicle(@PathVariable UUID vehicleId) {
        return ResponseEntity.ok(goCustomerService.removeVehicle(vehicleId));
    }
}
