package com.smartpark.modules.partner.staff;

import com.smartpark.common.api.ApiException;
import com.smartpark.common.api.ErrorCode;
import com.smartpark.common.domain.RoleName;
import com.smartpark.common.security.SmartParkPrincipal;
import com.smartpark.common.security.TenantAuthorizationService;
import com.smartpark.modules.audit.application.AuditService;
import com.smartpark.modules.control.shared.ControlCredentialSupport;
import com.smartpark.modules.partner.staff.dto.request.CreateStaffRequest;
import com.smartpark.modules.partner.staff.dto.request.UpdateStaffStatusRequest;
import com.smartpark.modules.partner.staff.dto.response.StaffMemberDto;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Partner Lot Staff & RBAC Service (SRS A03, A33-A35, BE-03).
 * Generates strong random temporary passwords with must_change_password=TRUE
 * and revokes active auth sessions immediately when a staff grant is suspended.
 */
@Service
public class PartnerStaffService {

    private final JdbcTemplate jdbcTemplate;
    private final TenantAuthorizationService tenantAuthorizationService;
    private final AuditService auditService;
    private final PasswordEncoder passwordEncoder;

    public PartnerStaffService(JdbcTemplate jdbcTemplate,
                               TenantAuthorizationService tenantAuthorizationService,
                               AuditService auditService,
                               PasswordEncoder passwordEncoder) {
        this.jdbcTemplate = jdbcTemplate;
        this.tenantAuthorizationService = tenantAuthorizationService;
        this.auditService = auditService;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<StaffMemberDto> listStaff(UUID lotId) {
        tenantAuthorizationService.requirePartnerLotAccess(lotId, RoleName.OWNER, RoleName.MANAGER, RoleName.GUARD);
        return jdbcTemplate.query("""
                SELECT ur.id AS grant_id, u.id AS user_id, u.smart_id, u.full_name, u.email, u.phone,
                       ur.role, ur.status, u.must_change_password
                FROM user_roles ur
                JOIN users u ON u.id = ur.user_id
                WHERE ur.lot_id = ?
                ORDER BY CASE ur.role WHEN 'OWNER' THEN 0 WHEN 'MANAGER' THEN 1 ELSE 2 END, u.full_name ASC
                """, (rs, rowNum) -> new StaffMemberDto(
                UUID.fromString(rs.getString("grant_id")),
                UUID.fromString(rs.getString("user_id")),
                rs.getString("smart_id"),
                rs.getString("full_name"),
                rs.getString("email"),
                rs.getString("phone"),
                rs.getString("role"),
                rs.getString("status"),
                rs.getBoolean("must_change_password")
        ), lotId);
    }

    @Transactional
    public StaffMemberDto createStaff(UUID lotId, CreateStaffRequest request) {
        SmartParkPrincipal principal = tenantAuthorizationService.requirePartnerLotAccess(lotId, RoleName.OWNER);
        if (request == null || request.fullName() == null || request.fullName().isBlank()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Vui lòng nhập họ tên nhân sự");
        }
        String email = ControlCredentialSupport.requireValidEmail(request.email(), "Email nhân sự");
        String phone = ControlCredentialSupport.requireValidPhone(request.phone(), "Số điện thoại nhân sự");
        String role = ControlCredentialSupport.requireValidEnum(
                request.role() == null || request.role().isBlank() ? "GUARD" : request.role(),
                Set.of("MANAGER", "GUARD"),
                "Vai trò nhân sự bãi xe"
        );

        Integer dup = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM users WHERE LOWER(email) = ? OR phone = ?",
                Integer.class, email, phone
        );
        if (dup != null && dup > 0) {
            throw new ApiException(ErrorCode.VERSION_CONFLICT, "Email hoặc số điện thoại này đã tồn tại trong hệ thống");
        }

        UUID userId = UUID.randomUUID();
        UUID grantId = UUID.randomUUID();
        String smartId = ControlCredentialSupport.generateSmartId("SP-STF-");
        String hash = passwordEncoder.encode(ControlCredentialSupport.generateTemporaryPassword());

        try {
            jdbcTemplate.update("""
                    INSERT INTO users (id, email, phone, smart_id, full_name, password_hash, status, phone_verified, must_change_password)
                    VALUES (?, ?, ?, ?, ?, ?, 'ACTIVE', TRUE, TRUE)
                    """, userId, email, phone, smartId, request.fullName().trim(), hash);
            jdbcTemplate.update(
                    "INSERT INTO user_roles (id, user_id, lot_id, role, status) VALUES (?, ?, ?, ?, 'ACTIVE')",
                    grantId, userId, lotId, role
            );
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(ErrorCode.VERSION_CONFLICT, "Tài khoản nhân sự đã tồn tại hoặc xảy ra xung đột đồng thời");
        }

        auditService.record(
                principal.userId(),
                lotId,
                "PARTNER_STAFF_ADDED",
                "USER_ROLE",
                grantId,
                null,
                Map.of("fullName", request.fullName().trim(), "role", role, "email", email, "mustChangePassword", true),
                "Thêm nhân sự bãi xe: " + request.fullName().trim() + " (" + role + ")"
        );
        return listStaff(lotId).stream().filter(s -> s.roleGrantId().equals(grantId)).findFirst().orElseThrow();
    }

    @Transactional
    public StaffMemberDto updateStaffStatus(UUID lotId, UUID roleGrantId, UpdateStaffStatusRequest request) {
        SmartParkPrincipal principal = tenantAuthorizationService.requirePartnerLotAccess(lotId, RoleName.OWNER);
        String nextStatus = ControlCredentialSupport.requireValidEnum(
                request == null ? null : request.status(),
                Set.of("ACTIVE", "SUSPENDED"),
                "Trạng thái nhân sự"
        );
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT user_id, role, status FROM user_roles WHERE id = ? AND lot_id = ? FOR UPDATE",
                roleGrantId, lotId
        );
        if (rows.isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy phân quyền nhân sự tại bãi này");
        }
        UUID staffUserId = (UUID) rows.getFirst().get("user_id");
        String staffRole = (String) rows.getFirst().get("role");
        String prevStatus = (String) rows.getFirst().get("status");

        if ("OWNER".equals(staffRole) && "SUSPENDED".equals(nextStatus)) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Không thể tự tạm ngưng tài khoản Chủ bãi chính");
        }
        if (staffUserId.equals(principal.userId()) && "SUSPENDED".equals(nextStatus)) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Không thể tự tạm ngưng quyền của chính bạn");
        }

        jdbcTemplate.update("UPDATE user_roles SET status = ? WHERE id = ? AND lot_id = ?", nextStatus, roleGrantId, lotId);
        if ("SUSPENDED".equals(nextStatus)) {
            jdbcTemplate.update(
                    "UPDATE auth_sessions SET revoked_at = now() WHERE user_id = ? AND portal = 'PARTNER' AND revoked_at IS NULL",
                    staffUserId
            );
        }

        auditService.record(
                principal.userId(),
                lotId,
                "PARTNER_STAFF_STATUS_UPDATED",
                "USER_ROLE",
                roleGrantId,
                Map.of("status", prevStatus),
                Map.of("status", nextStatus),
                "Cập nhật trạng thái làm việc nhân sự thành " + nextStatus
        );
        return listStaff(lotId).stream().filter(s -> s.roleGrantId().equals(roleGrantId)).findFirst().orElseThrow();
    }
}
