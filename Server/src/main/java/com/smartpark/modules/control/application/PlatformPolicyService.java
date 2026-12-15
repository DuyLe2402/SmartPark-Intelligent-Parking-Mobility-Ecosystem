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

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Domain service for Platform Policies & Announcements (SRS S13, S47, DECISIONS.md D-V3-04 & D-V41-04).
 * Uses advisory locking + optimistic version checks and NEVER silently masks corrupted DB JSON.
 */
@Service
public class PlatformPolicyService {

    private static final Logger log = LoggerFactory.getLogger(PlatformPolicyService.class);
    static final String SETTING_KEY = "PLATFORM_POLICIES";

    // Aligned strictly with Docs/agent/DECISIONS.md (D-V3-04: 2.00%, D-V41-04: 30m hold, D01: 500k / 7 days)
    static final double DEFAULT_COMMISSION_RATE = 2.0;
    static final int DEFAULT_HOLD_MINUTES = 30;
    static final long DEFAULT_POSTPAID_LIMIT_VND = 500_000L;
    static final int DEFAULT_OVERDUE_LOCK_DAYS = 7;

    private final JdbcTemplate jdbcTemplate;
    private final TenantAuthorizationService tenantAuthorizationService;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public PlatformPolicyService(JdbcTemplate jdbcTemplate,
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

    public record PlatformPoliciesDto(
            int version,
            Instant effectiveAt,
            double commissionRatePercent,
            int defaultHoldMinutes,
            long defaultPostpaidLimitVnd,
            int overdueLockDays,
            boolean announcementActive,
            String systemAnnouncement
    ) {}

    public record UpdatePlatformPoliciesRequest(
            double commissionRatePercent,
            int defaultHoldMinutes,
            long defaultPostpaidLimitVnd,
            int overdueLockDays,
            boolean announcementActive,
            String systemAnnouncement,
            Integer expectedVersion,
            String reason
    ) {}

    @Transactional(readOnly = true)
    public PlatformPoliciesDto getPlatformPolicies() {
        tenantAuthorizationService.requireControlRole(RoleName.SYS_ADMIN, RoleName.SYS_ACCOUNTANT, RoleName.SYS_SUPPORT);
        return loadCurrentPoliciesInternal();
    }

    @Transactional(readOnly = true)
    public PlatformPoliciesDto loadCurrentPoliciesInternal() {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT version, value::text AS val, effective_at FROM system_settings WHERE key = ? ORDER BY version DESC LIMIT 1",
                SETTING_KEY
        );
        if (rows.isEmpty()) {
            return new PlatformPoliciesDto(
                    0,
                    clock.instant(),
                    DEFAULT_COMMISSION_RATE,
                    DEFAULT_HOLD_MINUTES,
                    DEFAULT_POSTPAID_LIMIT_VND,
                    DEFAULT_OVERDUE_LOCK_DAYS,
                    false,
                    ""
            );
        }
        Map<String, Object> row = rows.getFirst();
        String rawJson = (String) row.get("val");
        try {
            Map<String, Object> v = objectMapper.readValue(rawJson, new TypeReference<>() {});
            if (v == null || !v.containsKey("commissionRatePercent") || !v.containsKey("defaultHoldMinutes")) {
                throw new IllegalStateException("Thiếu trường bắt buộc trong JSON cấu hình PLATFORM_POLICIES");
            }
            return new PlatformPoliciesDto(
                    ((Number) row.get("version")).intValue(),
                    ((Timestamp) row.get("effective_at")).toInstant(),
                    requireNumber(v, "commissionRatePercent").doubleValue(),
                    requireNumber(v, "defaultHoldMinutes").intValue(),
                    requireNumber(v, "defaultPostpaidLimitVnd").longValue(),
                    requireNumber(v, "overdueLockDays").intValue(),
                    Boolean.TRUE.equals(v.get("announcementActive")),
                    v.get("systemAnnouncement") != null ? v.get("systemAnnouncement").toString() : ""
            );
        } catch (Exception ex) {
            log.error("Corrupted system_settings JSON for key={} version={}: {}", SETTING_KEY, row.get("version"), ex.getMessage());
            throw new ApiException(
                    ErrorCode.INTERNAL_ERROR,
                    "Dữ liệu chính sách nền tảng trong cơ sở dữ liệu bị lỗi định dạng, vui lòng kiểm tra bản ghi system_settings"
            );
        }
    }

    @Transactional
    public PlatformPoliciesDto updatePlatformPolicies(UpdatePlatformPoliciesRequest request, Integer ifMatchVersion) {
        SmartParkPrincipal principal = tenantAuthorizationService.requireControlRole(RoleName.SYS_ADMIN);
        if (request == null) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Thiếu dữ liệu chính sách nền tảng");
        }
        if (Double.isNaN(request.commissionRatePercent()) || request.commissionRatePercent() < 0.0 || request.commissionRatePercent() > 30.0) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Tỷ lệ hoa hồng nền tảng phải nằm trong khoảng 0% đến 30%");
        }
        if (request.defaultHoldMinutes() < 10 || request.defaultHoldMinutes() > 240) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Thời gian giữ chỗ mặc định phải từ 10 đến 240 phút");
        }
        if (request.defaultPostpaidLimitVnd() < 0 || request.defaultPostpaidLimitVnd() > 50_000_000L) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Hạn mức Ví trả sau mặc định phải từ 0 đến 50.000.000 ₫");
        }
        if (request.overdueLockDays() < 1 || request.overdueLockDays() > 60) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Số ngày quá hạn khóa Ví trả sau phải từ 1 đến 60 ngày");
        }
        String announcement = request.systemAnnouncement() == null ? "" : request.systemAnnouncement().trim();
        if (request.announcementActive() && announcement.isEmpty()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Vui lòng nhập nội dung khi bật Thông báo toàn hệ thống");
        }
        String reason = request.reason() == null ? "" : request.reason().trim();
        if (reason.length() < 5) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Vui lòng nhập lý do cập nhật chính sách tối thiểu 5 ký tự");
        }

        // Serialize concurrent policy updates safely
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
                    "Chính sách nền tảng đã được cập nhật lên phiên bản v" + currentVer + ". Vui lòng tải lại trước khi lưu."
            );
        }

        int nextVer = currentVer + 1;
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("commissionRatePercent", BigDecimal.valueOf(request.commissionRatePercent()));
        payload.put("defaultHoldMinutes", request.defaultHoldMinutes());
        payload.put("defaultPostpaidLimitVnd", request.defaultPostpaidLimitVnd());
        payload.put("overdueLockDays", request.overdueLockDays());
        payload.put("announcementActive", request.announcementActive());
        payload.put("systemAnnouncement", announcement);
        payload.put("reason", reason);
        try {
            String json = objectMapper.writeValueAsString(payload);
            jdbcTemplate.update(
                    "INSERT INTO system_settings (key, version, value, changed_by) VALUES (?, ?, ?::jsonb, ?)",
                    SETTING_KEY, nextVer, json, principal.userId()
            );
        } catch (Exception ex) {
            log.error("Failed to persist PLATFORM_POLICIES v{}: {}", nextVer, ex.getMessage());
            throw new ApiException(ErrorCode.INTERNAL_ERROR, "Không thể lưu chính sách nền tảng");
        }

        auditService.record(
                principal.userId(),
                null,
                "PLATFORM_POLICIES_UPDATED",
                "SYSTEM_SETTING",
                null,
                Map.of("version", currentVer),
                Map.of("version", nextVer, "commissionRatePercent", request.commissionRatePercent(), "defaultHoldMinutes", request.defaultHoldMinutes()),
                reason
        );
        return loadCurrentPoliciesInternal();
    }

    private Number requireNumber(Map<String, Object> map, String key) {
        Object val = map.get(key);
        if (!(val instanceof Number n)) {
            throw new IllegalStateException("Trường " + key + " không phải số hợp lệ");
        }
        return n;
    }
}
