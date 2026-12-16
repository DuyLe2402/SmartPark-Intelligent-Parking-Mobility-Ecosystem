package com.smartpark.modules.control.customer;

import com.smartpark.modules.control.shared.ControlCredentialSupport;
import com.smartpark.common.api.ApiException;
import com.smartpark.common.api.ErrorCode;
import com.smartpark.common.domain.RoleName;
import com.smartpark.common.security.SmartParkPrincipal;
import com.smartpark.common.security.TenantAuthorizationService;
import com.smartpark.modules.audit.application.AuditService;
import com.smartpark.modules.control.customer.dto.request.UpdateCustomerStatusRequest;
import com.smartpark.modules.control.customer.dto.response.UpdateCustomerStatusResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Domain service for Customer account moderation (SRS S04, BE-03).
 * Prevents non-admin staff from suspending Control/Partner accounts and revokes active sessions immediately.
 */
@Service
public class CustomerManagementService {

    private final JdbcTemplate jdbcTemplate;
    private final TenantAuthorizationService tenantAuthorizationService;
    private final AuditService auditService;

    public CustomerManagementService(JdbcTemplate jdbcTemplate,
                                     TenantAuthorizationService tenantAuthorizationService,
                                     AuditService auditService) {
        this.jdbcTemplate = jdbcTemplate;
        this.tenantAuthorizationService = tenantAuthorizationService;
        this.auditService = auditService;
    }

    @Transactional
    public UpdateCustomerStatusResponse updateCustomerStatus(UUID userId, UpdateCustomerStatusRequest request) {
        SmartParkPrincipal principal = tenantAuthorizationService.requireControlRole(RoleName.SYS_ADMIN, RoleName.SYS_SUPPORT);
        if (request == null) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Vui lòng chọn trạng thái tài khoản");
        }
        String target = ControlCredentialSupport.requireValidEnum(request.status(), Set.of("ACTIVE", "SUSPENDED"), "Trạng thái tài khoản");

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT smart_id, status FROM users WHERE id = ?", userId
        );
        if (rows.isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy tài khoản người dùng");
        }

        // Enforce scope: target must be a DRIVER/GUEST customer account, never a Control admin account
        List<String> targetRoles = jdbcTemplate.queryForList(
                "SELECT role FROM user_roles WHERE user_id = ? AND status = 'ACTIVE'",
                String.class,
                userId
        );
        boolean isControlAccount = targetRoles.stream().anyMatch(r -> Set.of("SYS_ADMIN", "SYS_ACCOUNTANT", "SYS_SUPPORT").contains(r));
        if (isControlAccount) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Không thể khóa/mở tài khoản nhân sự quản trị Control qua API khách hàng");
        }
        boolean isCustomer = targetRoles.stream().anyMatch(r -> Set.of("DRIVER", "GUEST").contains(r));
        if (!isCustomer) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Tài khoản mục tiêu không thuộc nhóm khách hàng SmartPark Go");
        }

        String prev = (String) rows.getFirst().get("status");
        String smartId = (String) rows.getFirst().get("smart_id");
        String reason = (request.reason() == null || request.reason().isBlank())
                ? (target.equals("SUSPENDED") ? "Tạm khóa tài khoản khách hàng " + smartId : "Mở khóa tài khoản khách hàng " + smartId)
                : request.reason().trim();

        jdbcTemplate.update("UPDATE users SET status = ? WHERE id = ?", target, userId);
        if ("SUSPENDED".equals(target)) {
            jdbcTemplate.update("UPDATE auth_sessions SET revoked_at = now() WHERE user_id = ? AND revoked_at IS NULL", userId);
        }
        auditService.record(
                principal.userId(),
                null,
                "CUSTOMER_STATUS_UPDATED",
                "USER",
                userId,
                Map.of("status", prev),
                Map.of("status", target),
                reason
        );
        return new UpdateCustomerStatusResponse(userId, smartId, target);
    }
}
