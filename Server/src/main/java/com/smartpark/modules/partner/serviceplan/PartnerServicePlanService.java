package com.smartpark.modules.partner.serviceplan;

import com.smartpark.common.api.ApiException;
import com.smartpark.common.api.ErrorCode;
import com.smartpark.common.domain.RoleName;
import com.smartpark.common.security.SmartParkPrincipal;
import com.smartpark.common.security.TenantAuthorizationService;
import com.smartpark.modules.audit.application.AuditService;
import com.smartpark.modules.partner.serviceplan.dto.request.CreateServicePlanRequest;
import com.smartpark.modules.partner.serviceplan.dto.request.UpdateServicePlanRequest;
import com.smartpark.modules.partner.serviceplan.dto.response.ServicePlanDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Partner Service Plans & Monthly Passes Service (SRS A09, A28-A32).
 */
@Service
public class PartnerServicePlanService {

    private static final long MAX_PLAN_PRICE_VND = 100_000_000L;

    private final JdbcTemplate jdbcTemplate;
    private final TenantAuthorizationService tenantAuthorizationService;
    private final AuditService auditService;

    public PartnerServicePlanService(JdbcTemplate jdbcTemplate,
                                     TenantAuthorizationService tenantAuthorizationService,
                                     AuditService auditService) {
        this.jdbcTemplate = jdbcTemplate;
        this.tenantAuthorizationService = tenantAuthorizationService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<ServicePlanDto> listServices(UUID lotId) {
        tenantAuthorizationService.requirePartnerLotAccess(lotId, RoleName.OWNER, RoleName.MANAGER, RoleName.GUARD);
        return jdbcTemplate.query("""
                SELECT id, name, vehicle_type, price, valid_days, active
                FROM pass_plans
                WHERE lot_id = ?
                ORDER BY created_at DESC
                """, (rs, rowNum) -> new ServicePlanDto(
                UUID.fromString(rs.getString("id")),
                rs.getString("name"),
                rs.getString("vehicle_type"),
                rs.getLong("price"),
                rs.getInt("valid_days"),
                rs.getBoolean("active")
        ), lotId);
    }

    @Transactional
    public ServicePlanDto createService(UUID lotId, CreateServicePlanRequest request) {
        SmartParkPrincipal principal = tenantAuthorizationService.requirePartnerLotAccess(lotId, RoleName.OWNER, RoleName.MANAGER);
        if (request == null || request.name() == null || request.name().isBlank()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Vui lòng nhập tên gói dịch vụ hợp lệ");
        }
        if (request.price() < 0 || request.price() > MAX_PLAN_PRICE_VND) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Đơn giá gói dịch vụ phải từ 0 đến 100.000.000 ₫");
        }
        int days = request.validDays() != null ? request.validDays() : 30;
        if (days < 1 || days > 365) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Thời hạn gói dịch vụ phải từ 1 đến 365 ngày");
        }
        UUID id = UUID.randomUUID();
        String vt = normalizeVehicleType(request.vehicleType());
        jdbcTemplate.update(
                "INSERT INTO pass_plans (id, lot_id, name, vehicle_type, price, valid_days, active) VALUES (?, ?, ?, ?, ?, ?, TRUE)",
                id, lotId, request.name().trim(), vt, request.price(), days
        );
        auditService.record(
                principal.userId(),
                lotId,
                "SERVICE_PLAN_CREATED",
                "PASS_PLAN",
                id,
                null,
                Map.of("name", request.name().trim(), "price", request.price(), "vehicleType", vt, "validDays", days),
                "Thêm gói dịch vụ / biểu phí mới: " + request.name().trim()
        );
        return listServices(lotId).stream().filter(s -> s.id().equals(id)).findFirst().orElseThrow();
    }

    @Transactional
    public ServicePlanDto updateService(UUID lotId, UUID planId, UpdateServicePlanRequest request) {
        SmartParkPrincipal principal = tenantAuthorizationService.requirePartnerLotAccess(lotId, RoleName.OWNER, RoleName.MANAGER);
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT name, price, active FROM pass_plans WHERE id = ? AND lot_id = ? FOR UPDATE",
                planId, lotId
        );
        if (rows.isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy gói dịch vụ tại bãi này");
        }
        Map<String, Object> cur = rows.getFirst();
        long nextPrice = request != null && request.price() != null ? request.price() : ((Number) cur.get("price")).longValue();
        if (nextPrice < 0 || nextPrice > MAX_PLAN_PRICE_VND) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Đơn giá dịch vụ phải từ 0 đến 100.000.000 ₫");
        }
        boolean nextActive = request != null && request.active() != null ? request.active() : Boolean.TRUE.equals(cur.get("active"));
        jdbcTemplate.update(
                "UPDATE pass_plans SET price = ?, active = ? WHERE id = ? AND lot_id = ?",
                nextPrice, nextActive, planId, lotId
        );
        auditService.record(
                principal.userId(),
                lotId,
                "SERVICE_PLAN_UPDATED",
                "PASS_PLAN",
                planId,
                Map.of("price", cur.get("price"), "active", cur.get("active")),
                Map.of("price", nextPrice, "active", nextActive),
                "Cập nhật biểu phí / trạng thái gói: " + cur.get("name")
        );
        return listServices(lotId).stream().filter(s -> s.id().equals(planId)).findFirst().orElseThrow();
    }

    private String normalizeVehicleType(String raw) {
        if (raw == null || raw.isBlank()) return "MOTORBIKE";
        String up = raw.trim().toUpperCase(Locale.ROOT);
        if (up.contains("CAR") || up.contains("Ô TÔ")) return "CAR";
        if (up.contains("EBIKE") || up.contains("ĐIỆN")) return "EBIKE";
        return "MOTORBIKE";
    }
}
