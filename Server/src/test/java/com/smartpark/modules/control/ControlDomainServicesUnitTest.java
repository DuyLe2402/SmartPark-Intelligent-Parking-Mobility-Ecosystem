package com.smartpark.modules.control;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartpark.common.api.ApiException;
import com.smartpark.common.api.ErrorCode;
import com.smartpark.common.domain.PortalType;
import com.smartpark.common.domain.RoleName;
import com.smartpark.common.security.SmartParkPrincipal;
import com.smartpark.common.security.TenantAuthorizationService;
import com.smartpark.modules.audit.application.AuditService;
import com.smartpark.modules.control.marketing.MarketingLoyaltyService;
import com.smartpark.modules.control.marketing.dto.request.CreateCampaignRequest;
import com.smartpark.modules.control.monitoring.DeviceMonitoringService;
import com.smartpark.modules.control.monitoring.dto.request.DeviceActionRequest;
import com.smartpark.modules.control.payment.PaymentConfigurationService;
import com.smartpark.modules.control.payment.dto.common.PaymentGatewayConfig;
import com.smartpark.modules.control.payment.dto.common.TopupDenominationConfig;
import com.smartpark.modules.control.payment.dto.request.UpdatePaymentConfigRequest;
import com.smartpark.modules.control.policy.PlatformPolicyService;
import com.smartpark.modules.control.policy.dto.request.UpdatePlatformPoliciesRequest;
import com.smartpark.modules.control.policy.dto.response.PlatformPoliciesDto;
import com.smartpark.modules.control.support.SupportDisputeService;
import com.smartpark.modules.control.support.dto.request.CreateDisputeRequest;
import com.smartpark.modules.control.support.dto.request.UpdateDisputeRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ControlDomainServicesUnitTest {

    private static final Instant NOW = Instant.parse("2026-12-15T12:00:00Z");
    private static final Clock FIXED_CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    private JdbcTemplate jdbcTemplate;
    private TenantAuthorizationService authService;
    private AuditService auditService;
    private ObjectMapper objectMapper;
    private SmartParkPrincipal adminPrincipal;

    @BeforeEach
    void setUp() {
        jdbcTemplate = mock(JdbcTemplate.class);
        authService = mock(TenantAuthorizationService.class);
        auditService = mock(AuditService.class);
        objectMapper = new ObjectMapper();
        adminPrincipal = new SmartParkPrincipal(
                UUID.randomUUID(),
                "SP-ADM-UNIT",
                PortalType.CONTROL,
                UUID.randomUUID(),
                List.of(new SmartParkPrincipal.RoleGrant(RoleName.SYS_ADMIN, null))
        );
        when(authService.requireControlRole(any())).thenReturn(adminPrincipal);
    }

    @Test
    void paymentConfigurationRejectsNegativeFeesDuplicateCodesAndCorruptedDbJson() {
        PaymentConfigurationService service = new PaymentConfigurationService(
                jdbcTemplate, authService, auditService, objectMapper, FIXED_CLOCK
        );

        // Negative fee rejected
        assertThatThrownBy(() -> service.updatePaymentConfig(
                new UpdatePaymentConfigRequest(
                        List.of(new PaymentGatewayConfig("VIETQR", "VietQR", true, -1.0, "")),
                        List.of(new TopupDenominationConfig(50000, 50000, 0, 50, "—", true)),
                        null,
                        "Test phí âm"
                ),
                null
        )).isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).errorCode())
                .isEqualTo(ErrorCode.VALIDATION_ERROR);

        // Duplicate gateway code rejected
        assertThatThrownBy(() -> service.updatePaymentConfig(
                new UpdatePaymentConfigRequest(
                        List.of(
                                new PaymentGatewayConfig("VIETQR", "VietQR 1", true, 0.0, ""),
                                new PaymentGatewayConfig("vietqr", "VietQR 2", true, 0.5, "")
                        ),
                        List.of(new TopupDenominationConfig(50000, 50000, 0, 50, "—", true)),
                        null,
                        "Test trùng mã cổng"
                ),
                null
        )).isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).errorCode())
                .isEqualTo(ErrorCode.VALIDATION_ERROR);

        // Bonus > pay rejected
        assertThatThrownBy(() -> service.updatePaymentConfig(
                new UpdatePaymentConfigRequest(
                        List.of(new PaymentGatewayConfig("VIETQR", "VietQR", true, 0.0, "")),
                        List.of(new TopupDenominationConfig(50000, 50000, 60000, 50, "—", true)),
                        null,
                        "Test thưởng lớn hơn mệnh giá"
                ),
                null
        )).isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).errorCode())
                .isEqualTo(ErrorCode.VALIDATION_ERROR);

        // Corrupted JSON in DB fails loudly instead of silently returning defaults
        when(jdbcTemplate.queryForList(anyString(), any(Object[].class))).thenReturn(List.of(Map.of(
                "version", 2,
                "val", "{corrupted-json",
                "effective_at", Timestamp.from(NOW)
        )));
        assertThatThrownBy(service::getPaymentConfig)
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).errorCode())
                .isEqualTo(ErrorCode.INTERNAL_ERROR);
    }

    @Test
    void platformPolicyDefaultsAlignWithDecisionsAndRejectsCorruptedDbJson() {
        PlatformPolicyService service = new PlatformPolicyService(
                jdbcTemplate, authService, auditService, objectMapper, FIXED_CLOCK
        );

        when(jdbcTemplate.queryForList(anyString(), any(Object[].class))).thenReturn(List.of());
        PlatformPoliciesDto defaults = service.getPlatformPolicies();
        assertThat(defaults.commissionRatePercent()).isEqualTo(2.0);
        assertThat(defaults.defaultHoldMinutes()).isEqualTo(30);
        assertThat(defaults.defaultPostpaidLimitVnd()).isEqualTo(500_000L);
        assertThat(defaults.overdueLockDays()).isEqualTo(7);

        // Out-of-bounds commission rejected
        assertThatThrownBy(() -> service.updatePlatformPolicies(
                new UpdatePlatformPoliciesRequest(45.0, 30, 500000, 7, false, "", null, "Test vượt ngưỡng"),
                null
        )).isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).errorCode())
                .isEqualTo(ErrorCode.VALIDATION_ERROR);

        // Corrupted JSON fails loudly
        when(jdbcTemplate.queryForList(anyString(), any(Object[].class))).thenReturn(List.of(Map.of(
                "version", 3,
                "val", "{\"broken\":true}",
                "effective_at", Timestamp.from(NOW)
        )));
        assertThatThrownBy(service::getPlatformPolicies)
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).errorCode())
                .isEqualTo(ErrorCode.INTERNAL_ERROR);
    }

    @Test
    void marketingRejectsOver100PercentAndInvalidTimeWindow() {
        MarketingLoyaltyService service = new MarketingLoyaltyService(jdbcTemplate, authService, auditService, FIXED_CLOCK);

        assertThatThrownBy(() -> service.createCampaign(
                new CreateCampaignRequest(
                        "BADPCT", "Giảm quá 100%", "SmartPark", "PERCENT", 150, 50000L, 100, null, null, 30
                )
        )).isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).errorCode())
                .isEqualTo(ErrorCode.VALIDATION_ERROR);

        assertThatThrownBy(() -> service.createCampaign(
                new CreateCampaignRequest(
                        "BADTIME", "Thời gian ngược", "SmartPark", "FIXED_VND", 10000, 10000L, 100,
                        NOW.plusSeconds(3600), NOW, null
                )
        )).isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).errorCode())
                .isEqualTo(ErrorCode.VALIDATION_ERROR);
    }

    @Test
    void supportDisputeRejectsMissingSmartIdAndClosedReopen() {
        SupportDisputeService service = new SupportDisputeService(jdbcTemplate, authService, auditService);

        assertThatThrownBy(() -> service.createDispute(
                new CreateDisputeRequest("   ", null, "Thiếu SmartID", "Chi tiết")
        )).isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).errorCode())
                .isEqualTo(ErrorCode.VALIDATION_ERROR);

        UUID ticketId = UUID.randomUUID();
        when(jdbcTemplate.queryForList(anyString(), any(Object[].class))).thenReturn(List.of(Map.of(
                "id", ticketId,
                "status", "CLOSED"
        )));
        assertThatThrownBy(() -> service.updateDispute(
                ticketId,
                new UpdateDisputeRequest("OPEN", "Mở lại phiếu đã đóng")
        )).isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).errorCode())
                .isEqualTo(ErrorCode.VALIDATION_ERROR);
    }

    @Test
    void deviceMonitoringRejectsInvalidAction() {
        DeviceMonitoringService service = new DeviceMonitoringService(jdbcTemplate, authService, auditService, FIXED_CLOCK);

        assertThatThrownBy(() -> service.performDeviceAction(
                UUID.randomUUID(),
                new DeviceActionRequest("FAKE_ACTIVE", "Thử trạng thái không hợp lệ")
        )).isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).errorCode())
                .isEqualTo(ErrorCode.VALIDATION_ERROR);
    }
}
