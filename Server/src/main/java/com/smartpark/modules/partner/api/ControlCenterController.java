package com.smartpark.modules.partner.api;

import com.smartpark.common.api.ApiException;
import com.smartpark.common.api.ErrorCode;
import com.smartpark.modules.control.application.CapacityManagementService;
import com.smartpark.modules.control.application.ControlStaffService;
import com.smartpark.modules.control.application.CustomerManagementService;
import com.smartpark.modules.control.application.DeviceMonitoringService;
import com.smartpark.modules.control.application.FinanceSettlementService;
import com.smartpark.modules.control.application.MarketingLoyaltyService;
import com.smartpark.modules.control.application.PartnerManagementService;
import com.smartpark.modules.control.application.PaymentConfigurationService;
import com.smartpark.modules.control.application.PlatformPolicyService;
import com.smartpark.modules.control.application.PostpaidManagementService;
import com.smartpark.modules.control.application.SecuritySessionService;
import com.smartpark.modules.control.application.SupportDisputeService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * Control Center REST API facade delegating to 12 dedicated domain application services.
 * Preserves backward-compatible routes while supporting If-Match and Idempotency-Key headers.
 */
@RestController
@RequestMapping("/api/v1/super-admin")
public class ControlCenterController {

    private final PartnerManagementService partnerManagementService;
    private final CapacityManagementService capacityManagementService;
    private final CustomerManagementService customerManagementService;
    private final ControlStaffService controlStaffService;
    private final FinanceSettlementService financeSettlementService;
    private final PaymentConfigurationService paymentConfigurationService;
    private final PostpaidManagementService postpaidManagementService;
    private final SupportDisputeService supportDisputeService;
    private final MarketingLoyaltyService marketingLoyaltyService;
    private final DeviceMonitoringService deviceMonitoringService;
    private final SecuritySessionService securitySessionService;
    private final PlatformPolicyService platformPolicyService;

    public ControlCenterController(PartnerManagementService partnerManagementService,
                                   CapacityManagementService capacityManagementService,
                                   CustomerManagementService customerManagementService,
                                   ControlStaffService controlStaffService,
                                   FinanceSettlementService financeSettlementService,
                                   PaymentConfigurationService paymentConfigurationService,
                                   PostpaidManagementService postpaidManagementService,
                                   SupportDisputeService supportDisputeService,
                                   MarketingLoyaltyService marketingLoyaltyService,
                                   DeviceMonitoringService deviceMonitoringService,
                                   SecuritySessionService securitySessionService,
                                   PlatformPolicyService platformPolicyService) {
        this.partnerManagementService = partnerManagementService;
        this.capacityManagementService = capacityManagementService;
        this.customerManagementService = customerManagementService;
        this.controlStaffService = controlStaffService;
        this.financeSettlementService = financeSettlementService;
        this.paymentConfigurationService = paymentConfigurationService;
        this.postpaidManagementService = postpaidManagementService;
        this.supportDisputeService = supportDisputeService;
        this.marketingLoyaltyService = marketingLoyaltyService;
        this.deviceMonitoringService = deviceMonitoringService;
        this.securitySessionService = securitySessionService;
        this.platformPolicyService = platformPolicyService;
    }

    @PostMapping("/partners")
    public ResponseEntity<PartnerManagementService.CreatePartnerLotResponse> createPartnerLot(
            @RequestBody PartnerManagementService.CreatePartnerLotRequest request) {
        return ResponseEntity.ok(partnerManagementService.createPartnerLot(request));
    }

    @GetMapping("/lots/{lotId}/capacities")
    public ResponseEntity<List<CapacityManagementService.VehicleCapacityItem>> getLotCapacities(
            @PathVariable UUID lotId) {
        return ResponseEntity.ok(capacityManagementService.getLotCapacities(lotId));
    }

    @PatchMapping("/lots/{lotId}/capacity")
    public ResponseEntity<CapacityManagementService.AdjustCapacityResponse> adjustLotCapacity(
            @PathVariable UUID lotId,
            @RequestBody CapacityManagementService.AdjustCapacityRequest request) {
        return ResponseEntity.ok(capacityManagementService.adjustLotCapacity(lotId, request));
    }

    @PatchMapping("/customers/{userId}/status")
    public ResponseEntity<CustomerManagementService.UpdateCustomerStatusResponse> updateCustomerStatus(
            @PathVariable UUID userId,
            @RequestBody CustomerManagementService.UpdateCustomerStatusRequest request) {
        return ResponseEntity.ok(customerManagementService.updateCustomerStatus(userId, request));
    }

    @GetMapping("/staff")
    public ResponseEntity<List<ControlStaffService.ControlStaffDto>> listControlStaff() {
        return ResponseEntity.ok(controlStaffService.listControlStaff());
    }

    @PostMapping("/staff")
    public ResponseEntity<ControlStaffService.ControlStaffDto> createControlStaff(
            @RequestBody ControlStaffService.CreateControlStaffRequest request) {
        return ResponseEntity.ok(controlStaffService.createControlStaff(request));
    }

    @PatchMapping("/staff/{roleGrantId}")
    public ResponseEntity<ControlStaffService.ControlStaffDto> updateControlStaff(
            @PathVariable UUID roleGrantId,
            @RequestBody ControlStaffService.UpdateControlStaffRequest request) {
        return ResponseEntity.ok(controlStaffService.updateControlStaff(roleGrantId, request));
    }

    @GetMapping("/finance/overview")
    public ResponseEntity<FinanceSettlementService.FinanceOverviewDto> getFinanceOverview() {
        return ResponseEntity.ok(financeSettlementService.getFinanceOverview());
    }

    @PostMapping("/finance/settlements/{lotId}/settle")
    public ResponseEntity<FinanceSettlementService.SettlementItemDto> settlePartnerLot(
            @PathVariable UUID lotId,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestBody(required = false) FinanceSettlementService.SettlePartnerRequest request) {
        return ResponseEntity.ok(financeSettlementService.settlePartnerLot(lotId, request, idempotencyKey));
    }

    @GetMapping("/payments/config")
    public ResponseEntity<PaymentConfigurationService.PaymentConfigDto> getPaymentConfig() {
        PaymentConfigurationService.PaymentConfigDto cfg = paymentConfigurationService.getPaymentConfig();
        return ResponseEntity.ok().eTag(String.valueOf(cfg.version())).body(cfg);
    }

    @PutMapping("/payments/config")
    public ResponseEntity<PaymentConfigurationService.PaymentConfigDto> updatePaymentConfig(
            @RequestHeader(value = "If-Match", required = false) String ifMatch,
            @RequestBody PaymentConfigurationService.UpdatePaymentConfigRequest request) {
        PaymentConfigurationService.PaymentConfigDto cfg =
                paymentConfigurationService.updatePaymentConfig(request, parseOptionalVersion(ifMatch));
        return ResponseEntity.ok().eTag(String.valueOf(cfg.version())).body(cfg);
    }

    @PostMapping("/postpaid/{userId}/remind")
    public ResponseEntity<PostpaidManagementService.PostpaidRemindResponse> sendPostpaidReminder(
            @PathVariable UUID userId,
            @RequestBody(required = false) PostpaidManagementService.PostpaidRemindRequest request) {
        return ResponseEntity.ok(postpaidManagementService.sendPostpaidReminder(userId, request));
    }

    @GetMapping("/postpaid/{userId}/history")
    public ResponseEntity<List<PostpaidManagementService.PostpaidHistoryItemDto>> getPostpaidHistory(
            @PathVariable UUID userId) {
        return ResponseEntity.ok(postpaidManagementService.getPostpaidHistory(userId));
    }

    @GetMapping("/disputes")
    public ResponseEntity<List<SupportDisputeService.DisputeTicketDto>> listDisputes() {
        return ResponseEntity.ok(supportDisputeService.listDisputes());
    }

    @PostMapping("/disputes")
    public ResponseEntity<SupportDisputeService.DisputeTicketDto> createDispute(
            @RequestBody SupportDisputeService.CreateDisputeRequest request) {
        return ResponseEntity.ok(supportDisputeService.createDispute(request));
    }

    @PatchMapping("/disputes/{ticketId}")
    public ResponseEntity<SupportDisputeService.DisputeTicketDto> updateDispute(
            @PathVariable UUID ticketId,
            @RequestBody SupportDisputeService.UpdateDisputeRequest request) {
        return ResponseEntity.ok(supportDisputeService.updateDispute(ticketId, request));
    }

    @GetMapping("/marketing")
    public ResponseEntity<MarketingLoyaltyService.MarketingOverviewDto> getMarketingOverview() {
        return ResponseEntity.ok(marketingLoyaltyService.getMarketingOverview());
    }

    @PostMapping("/marketing/campaigns")
    public ResponseEntity<MarketingLoyaltyService.CampaignDto> createCampaign(
            @RequestBody MarketingLoyaltyService.CreateCampaignRequest request) {
        return ResponseEntity.ok(marketingLoyaltyService.createCampaign(request));
    }

    @PatchMapping("/marketing/campaigns/{promoId}")
    public ResponseEntity<MarketingLoyaltyService.CampaignDto> updateCampaign(
            @PathVariable UUID promoId,
            @RequestBody MarketingLoyaltyService.UpdateCampaignRequest request) {
        return ResponseEntity.ok(marketingLoyaltyService.updateCampaign(promoId, request));
    }

    @GetMapping("/monitoring")
    public ResponseEntity<DeviceMonitoringService.MonitoringOverviewDto> getMonitoringOverview() {
        return ResponseEntity.ok(deviceMonitoringService.getMonitoringOverview());
    }

    @PostMapping("/monitoring/devices/{deviceId}/action")
    public ResponseEntity<DeviceMonitoringService.MonitoringDeviceDto> performDeviceAction(
            @PathVariable UUID deviceId,
            @RequestBody DeviceMonitoringService.DeviceActionRequest request) {
        return ResponseEntity.ok(deviceMonitoringService.performDeviceAction(deviceId, request));
    }

    @PostMapping("/monitoring/devices/{deviceId}/heartbeat")
    public ResponseEntity<DeviceMonitoringService.MonitoringDeviceDto> recordDeviceHeartbeat(
            @PathVariable UUID deviceId,
            @RequestBody DeviceMonitoringService.DeviceHeartbeatRequest request) {
        return ResponseEntity.ok(deviceMonitoringService.recordDeviceHeartbeat(deviceId, request));
    }

    @GetMapping("/security/sessions")
    public ResponseEntity<List<SecuritySessionService.AuthSessionItemDto>> listAuthSessions() {
        return ResponseEntity.ok(securitySessionService.listAuthSessions());
    }

    @PostMapping("/security/sessions/{sessionId}/revoke")
    public ResponseEntity<SecuritySessionService.RevokeSessionResponse> revokeAuthSession(
            @PathVariable UUID sessionId,
            @RequestBody(required = false) SecuritySessionService.RevokeSessionRequest request) {
        return ResponseEntity.ok(securitySessionService.revokeAuthSession(sessionId, request));
    }

    @GetMapping("/settings/policies")
    public ResponseEntity<PlatformPolicyService.PlatformPoliciesDto> getPlatformPolicies() {
        PlatformPolicyService.PlatformPoliciesDto dto = platformPolicyService.getPlatformPolicies();
        return ResponseEntity.ok().eTag(String.valueOf(dto.version())).body(dto);
    }

    @PutMapping("/settings/policies")
    public ResponseEntity<PlatformPolicyService.PlatformPoliciesDto> updatePlatformPolicies(
            @RequestHeader(value = "If-Match", required = false) String ifMatch,
            @RequestBody PlatformPolicyService.UpdatePlatformPoliciesRequest request) {
        PlatformPolicyService.PlatformPoliciesDto dto =
                platformPolicyService.updatePlatformPolicies(request, parseOptionalVersion(ifMatch));
        return ResponseEntity.ok().eTag(String.valueOf(dto.version())).body(dto);
    }

    private Integer parseOptionalVersion(String ifMatch) {
        if (ifMatch == null || ifMatch.isBlank()) {
            return null;
        }
        String clean = ifMatch.trim().replace("W/", "").replace("\"", "");
        try {
            return Integer.parseInt(clean);
        } catch (NumberFormatException ex) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Header If-Match không đúng định dạng phiên bản số nguyên");
        }
    }
}
