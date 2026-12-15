package com.smartpark.modules.control.application;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartpark.common.api.ApiException;
import com.smartpark.common.api.ErrorCode;
import com.smartpark.common.domain.RoleName;
import com.smartpark.common.security.SmartParkPrincipal;
import com.smartpark.common.security.TenantAuthorizationService;
import com.smartpark.modules.audit.application.AuditService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Domain service for Payment Gateways & Top-up Denomination configuration (SRS S05).
 * Validates all fees, duplicate codes, denominations, bonuses, concurrency versions,
 * and fails loudly when persisted JSON is corrupted.
 */
@Service
public class PaymentConfigurationService {

    private static final Logger log = LoggerFactory.getLogger(PaymentConfigurationService.class);
    static final String SETTING_KEY = "PAYMENT_CONFIG";
    private static final double MAX_GATEWAY_FEE_PERCENT = 10.0;
    private static final long MIN_DENOMINATION_VND = 10_000L;
    private static final long MAX_DENOMINATION_VND = 50_000_000L;

    private final JdbcTemplate jdbcTemplate;
    private final TenantAuthorizationService tenantAuthorizationService;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public PaymentConfigurationService(JdbcTemplate jdbcTemplate,
                                       TenantAuthorizationService tenantAuthorizationService,
                                       AuditService auditService,
                                       ObjectMapper objectMapper,
                                       Clock clock) {
        this.jdbcTemplate = jdbcTemplate;
        this.tenantAuthorizationService = tenantAuthorizationService;
        this.auditService = auditService;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    public record PaymentGatewayConfig(
            String code,
            String name,
            boolean enabled,
            double feePercent,
            String note
    ) {}

    public record TopupDenominationConfig(
            long pay,
            long main,
            long bonus,
            int points,
            String label,
            boolean active
    ) {}

    public record PaymentConfigDto(
            int version,
            Instant effectiveAt,
            List<PaymentGatewayConfig> gateways,
            List<TopupDenominationConfig> denominations
    ) {}

    public record UpdatePaymentConfigRequest(
            List<PaymentGatewayConfig> gateways,
            List<TopupDenominationConfig> denominations,
            Integer expectedVersion,
            String reason
    ) {}

    @Transactional(readOnly = true)
    public PaymentConfigDto getPaymentConfig() {
        tenantAuthorizationService.requireControlRole(RoleName.SYS_ADMIN, RoleName.SYS_ACCOUNTANT, RoleName.SYS_SUPPORT);
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT version, value::text AS val, effective_at FROM system_settings WHERE key = ? ORDER BY version DESC LIMIT 1",
                SETTING_KEY
        );
        if (rows.isEmpty()) {
            return new PaymentConfigDto(0, clock.instant(), List.of(), List.of());
        }
        Map<String, Object> row = rows.getFirst();
        String rawJson = (String) row.get("val");
        try {
            Map<String, Object> parsed = objectMapper.readValue(rawJson, new TypeReference<>() {});
            if (parsed == null || parsed.get("gateways") == null || parsed.get("denominations") == null) {
                throw new IllegalStateException("Thiếu mảng gateways hoặc denominations trong PAYMENT_CONFIG");
            }
            List<PaymentGatewayConfig> gateways = objectMapper.convertValue(parsed.get("gateways"), new TypeReference<>() {});
            List<TopupDenominationConfig> denoms = objectMapper.convertValue(parsed.get("denominations"), new TypeReference<>() {});
            return new PaymentConfigDto(
                    ((Number) row.get("version")).intValue(),
                    ((Timestamp) row.get("effective_at")).toInstant(),
                    gateways,
                    denoms
            );
        } catch (Exception ex) {
            log.error("Corrupted system_settings JSON for key={} version={}: {}", SETTING_KEY, row.get("version"), ex.getMessage());
            throw new ApiException(
                    ErrorCode.INTERNAL_ERROR,
                    "Dữ liệu cấu hình thanh toán trong cơ sở dữ liệu bị hỏng, vui lòng kiểm tra bảng system_settings"
            );
        }
    }

    @Transactional
    public PaymentConfigDto updatePaymentConfig(UpdatePaymentConfigRequest request, Integer ifMatchVersion) {
        SmartParkPrincipal principal = tenantAuthorizationService.requireControlRole(RoleName.SYS_ADMIN);
        validateRequest(request);

        String reason = request.reason().trim();
        jdbcTemplate.queryForObject("SELECT pg_advisory_xact_lock(hashtext(?))", Object.class, "SYSTEM_SETTING:" + SETTING_KEY);

        Integer maxVer = jdbcTemplate.queryForObject(
                "SELECT COALESCE(MAX(version), 0) FROM system_settings WHERE key = ?",
                Integer.class,
                SETTING_KEY
        );
        int currentVer = maxVer == null ? 0 : maxVer;
        Integer expected = ifMatchVersion != null ? ifMatchVersion : request.expectedVersion();
        if (expected != null && expected != currentVer) {
            throw new ApiException(
                    ErrorCode.VERSION_CONFLICT,
                    "Cấu hình thanh toán đã thay đổi sang phiên bản v" + currentVer + ". Vui lòng tải lại trước khi lưu."
            );
        }

        int nextVer = currentVer + 1;
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("gateways", request.gateways());
        payload.put("denominations", request.denominations());
        payload.put("reason", reason);
        try {
            String json = objectMapper.writeValueAsString(payload);
            jdbcTemplate.update(
                    "INSERT INTO system_settings (key, version, value, changed_by) VALUES (?, ?, ?::jsonb, ?)",
                    SETTING_KEY, nextVer, json, principal.userId()
            );
        } catch (Exception ex) {
            log.error("Failed to persist PAYMENT_CONFIG v{}: {}", nextVer, ex.getMessage());
            throw new ApiException(ErrorCode.INTERNAL_ERROR, "Không thể lưu cấu hình thanh toán");
        }

        auditService.record(
                principal.userId(),
                null,
                "PAYMENT_CONFIG_UPDATED",
                "SYSTEM_SETTING",
                null,
                Map.of("version", currentVer),
                Map.of("version", nextVer, "gatewayCount", request.gateways().size(), "denominationCount", request.denominations().size()),
                reason
        );
        return getPaymentConfig();
    }

    private void validateRequest(UpdatePaymentConfigRequest request) {
        if (request == null || request.gateways() == null || request.gateways().isEmpty()
                || request.denominations() == null || request.denominations().isEmpty()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Cấu hình thanh toán cần ít nhất 1 cổng thanh toán và 1 mệnh giá nạp");
        }
        if (request.reason() == null || request.reason().trim().length() < 5) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Vui lòng nhập lý do thay đổi cấu hình thanh toán tối thiểu 5 ký tự");
        }

        Set<String> seenGateways = new HashSet<>();
        for (PaymentGatewayConfig g : request.gateways()) {
            if (g == null || g.code() == null || g.code().isBlank() || g.name() == null || g.name().isBlank()) {
                throw new ApiException(ErrorCode.VALIDATION_ERROR, "Mã và tên cổng thanh toán không được để trống");
            }
            String normCode = g.code().trim().toUpperCase(Locale.ROOT);
            if (!seenGateways.add(normCode)) {
                throw new ApiException(ErrorCode.VALIDATION_ERROR, "Trùng mã cổng thanh toán: " + normCode);
            }
            if (Double.isNaN(g.feePercent()) || g.feePercent() < 0.0 || g.feePercent() > MAX_GATEWAY_FEE_PERCENT) {
                throw new ApiException(
                        ErrorCode.VALIDATION_ERROR,
                        "Phí cổng thanh toán " + normCode + " phải nằm trong khoảng 0% đến " + MAX_GATEWAY_FEE_PERCENT + "%"
                );
            }
        }

        Set<Long> seenPays = new HashSet<>();
        for (TopupDenominationConfig d : request.denominations()) {
            if (d == null || d.pay() < MIN_DENOMINATION_VND || d.pay() > MAX_DENOMINATION_VND) {
                throw new ApiException(ErrorCode.VALIDATION_ERROR, "Mệnh giá nạp phải từ 10.000 ₫ đến 50.000.000 ₫");
            }
            if (!seenPays.add(d.pay())) {
                throw new ApiException(ErrorCode.VALIDATION_ERROR, "Trùng mệnh giá nạp: " + d.pay() + " ₫");
            }
            if (d.main() != d.pay()) {
                throw new ApiException(ErrorCode.VALIDATION_ERROR, "Số dư chính cộng ví phải bằng đúng mệnh giá thanh toán");
            }
            if (d.bonus() < 0 || d.bonus() > d.pay()) {
                throw new ApiException(ErrorCode.VALIDATION_ERROR, "Tiền thưởng khuyến mãi phải từ 0 đến không vượt quá mệnh giá nạp");
            }
            if (d.points() < 0 || d.points() > 1_000_000) {
                throw new ApiException(ErrorCode.VALIDATION_ERROR, "Điểm thành viên Loyalty không hợp lệ");
            }
        }
    }
}
