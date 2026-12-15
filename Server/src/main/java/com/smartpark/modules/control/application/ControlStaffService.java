package com.smartpark.modules.control.application;

import com.smartpark.common.api.ApiException;
import com.smartpark.common.api.ErrorCode;
import com.smartpark.common.domain.RoleName;
import com.smartpark.common.security.SmartParkPrincipal;
import com.smartpark.common.security.TenantAuthorizationService;
import com.smartpark.modules.audit.application.AuditService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Domain service for internal Control Staff & RBAC management (SRS S28, D-V3-01, BE-03).
 * Prohibits hardcoded passwords/TOTP secrets, self-demotion/self-lockout, and removing the last SYS_ADMIN.
 */
@Service
public class ControlStaffService {

    private static final Set<String> CONTROL_ROLES = Set.of("SYS_ADMIN", "SYS_ACCOUNTANT", "SYS_SUPPORT");

    private final JdbcTemplate jdbcTemplate;
    private final TenantAuthorizationService tenantAuthorizationService;
    private final AuditService auditService;
    private final PasswordEncoder passwordEncoder;

    public ControlStaffService(JdbcTemplate jdbcTemplate,
                               TenantAuthorizationService tenantAuthorizationService,
                               AuditService auditService,
                               PasswordEncoder passwordEncoder) {
        this.jdbcTemplate = jdbcTemplate;
        this.tenantAuthorizationService = tenantAuthorizationService;
        this.auditService = auditService;
        this.passwordEncoder = passwordEncoder;
    }

    public record ControlStaffDto(
            UUID roleGrantId,
            UUID userId,
            String smartId,
            String fullName,
            String email,
            String phone,
            String role,
            String status,
            boolean twoFaEnabled,
            boolean mustChangePassword,
            Instant createdAt
    ) {}

    public record CreateControlStaffRequest(String fullName, String email, String phone, String role) {}

    public record UpdateControlStaffRequest(String status, String role) {}

    @Transactional(readOnly = true)
    public List<ControlStaffDto> listControlStaff() {
        tenantAuthorizationService.requireControlRole(RoleName.SYS_ADMIN, RoleName.SYS_ACCOUNTANT, RoleName.SYS_SUPPORT);
        return jdbcTemplate.query(
                """
                SELECT ur.id AS grant_id, u.id AS user_id, u.smart_id, u.full_name, u.email, u.phone,
                       ur.role, ur.status, u.two_fa_enabled, u.must_change_password, u.created_at
                FROM user_roles ur
                JOIN users u ON u.id = ur.user_id
                WHERE ur.lot_id IS NULL AND ur.role IN ('SYS_ADMIN', 'SYS_ACCOUNTANT', 'SYS_SUPPORT')
                ORDER BY CASE ur.role WHEN 'SYS_ADMIN' THEN 1 WHEN 'SYS_ACCOUNTANT' THEN 2 ELSE 3 END, u.created_at ASC
                """,
                (rs, rowNum) -> new ControlStaffDto(
                        (UUID) rs.getObject("grant_id"),
                        (UUID) rs.getObject("user_id"),
                        rs.getString("smart_id"),
                        rs.getString("full_name"),
                        rs.getString("email"),
                        rs.getString("phone"),
                        rs.getString("role"),
                        rs.getString("status"),
                        rs.getBoolean("two_fa_enabled"),
                        rs.getBoolean("must_change_password"),
                        rs.getTimestamp("created_at").toInstant()
                )
        );
    }

    @Transactional
    public ControlStaffDto createControlStaff(CreateControlStaffRequest request) {
        SmartParkPrincipal principal = tenantAuthorizationService.requireControlRole(RoleName.SYS_ADMIN);
        if (request == null || request.fullName() == null || request.fullName().trim().length() < 2) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Vui lòng nhập họ tên nhân sự hợp lệ");
        }
        String email = ControlCredentialSupport.requireValidEmail(request.email(), "Email nhân sự");
        String phone = ControlCredentialSupport.requireValidPhone(request.phone(), "số điện thoại nhân sự");
        String targetRole = ControlCredentialSupport.requireValidEnum(request.role(), CONTROL_ROLES, "Vai trò nội bộ");

        jdbcTemplate.queryForObject("SELECT pg_advisory_xact_lock(hashtext(?))", Object.class, "CONTROL_STAFF:" + email);

        Integer emailDup = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM users WHERE LOWER(email) = ?", Integer.class, email);
        if (emailDup != null && emailDup > 0) {
            throw new ApiException(ErrorCode.VERSION_CONFLICT, "Email nhân sự này đã tồn tại trong hệ thống");
        }
        Integer phoneDup = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM users WHERE phone = ?", Integer.class, phone);
        if (phoneDup != null && phoneDup > 0) {
            throw new ApiException(ErrorCode.VERSION_CONFLICT, "Số điện thoại nhân sự này đã được sử dụng");
        }

        UUID userId = UUID.randomUUID();
        UUID grantId = UUID.randomUUID();
        String prefix = switch (targetRole) {
            case "SYS_ADMIN" -> "SP-ADM-";
            case "SYS_ACCOUNTANT" -> "SP-ACC-";
            default -> "SP-SUP-";
        };
        String smartId = ControlCredentialSupport.generateSmartId(prefix);
        // Cryptographically strong random initial password; 2FA must be enrolled properly (never static OTP)
        String tempPassword = ControlCredentialSupport.generateTemporaryPassword();
        try {
            jdbcTemplate.update(
                    """
                    INSERT INTO users (id, email, phone, smart_id, full_name, password_hash, status, phone_verified, two_fa_enabled, two_fa_secret_hash, must_change_password)
                    VALUES (?, ?, ?, ?, ?, ?, 'ACTIVE', FALSE, FALSE, NULL, TRUE)
                    """,
                    userId, email, phone, smartId, request.fullName().trim(), passwordEncoder.encode(tempPassword)
            );
            jdbcTemplate.update(
                    "INSERT INTO user_roles (id, user_id, role, lot_id, status) VALUES (?, ?, ?, NULL, 'ACTIVE')",
                    grantId, userId, targetRole
            );
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(ErrorCode.VERSION_CONFLICT, "Nhân sự với email hoặc số điện thoại này đã tồn tại");
        }

        auditService.record(
                principal.userId(),
                null,
                "CONTROL_STAFF_CREATED",
                "USER_ROLE",
                grantId,
                null,
                Map.of("email", email, "role", targetRole, "smartId", smartId, "mustChangePassword", true, "twoFaEnrolled", false),
                "Thêm nhân sự nội bộ Control (" + targetRole + ")"
        );
        return listControlStaff().stream().filter(s -> s.roleGrantId().equals(grantId)).findFirst().orElseThrow();
    }

    @Transactional
    public ControlStaffDto updateControlStaff(UUID roleGrantId, UpdateControlStaffRequest request) {
        SmartParkPrincipal principal = tenantAuthorizationService.requireControlRole(RoleName.SYS_ADMIN);
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id, user_id, role, status FROM user_roles WHERE id = ? AND lot_id IS NULL FOR UPDATE",
                roleGrantId
        );
        if (rows.isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy phân quyền nhân sự nội bộ");
        }
        UUID targetUserId = (UUID) rows.getFirst().get("user_id");
        String prevRole = (String) rows.getFirst().get("role");
        String prevStatus = (String) rows.getFirst().get("status");

        String nextStatus = (request != null && request.status() != null && !request.status().isBlank())
                ? ControlCredentialSupport.requireValidEnum(request.status(), Set.of("ACTIVE", "SUSPENDED"), "Trạng thái nhân sự")
                : prevStatus;
        String nextRole = (request != null && request.role() != null && !request.role().isBlank())
                ? ControlCredentialSupport.requireValidEnum(request.role(), CONTROL_ROLES, "Vai trò nhân sự")
                : prevRole;

        if (targetUserId.equals(principal.userId())) {
            if (!"ACTIVE".equals(nextStatus) || !prevRole.equals(nextRole)) {
                throw new ApiException(
                        ErrorCode.FORBIDDEN,
                        "Không thể tự khóa hoặc tự thay đổi vai trò của tài khoản quản trị đang đăng nhập"
                );
            }
        }

        boolean removingAdmin = "SYS_ADMIN".equals(prevRole) && "ACTIVE".equals(prevStatus)
                && (!"SYS_ADMIN".equals(nextRole) || !"ACTIVE".equals(nextStatus));
        if (removingAdmin) {
            Integer activeAdmins = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM user_roles WHERE lot_id IS NULL AND role = 'SYS_ADMIN' AND status = 'ACTIVE'",
                    Integer.class
            );
            if (activeAdmins == null || activeAdmins <= 1) {
                throw new ApiException(ErrorCode.VALIDATION_ERROR, "Hệ thống phải duy trì ít nhất 1 Quản trị hệ thống đang hoạt động");
            }
        }

        jdbcTemplate.update("UPDATE user_roles SET status = ?, role = ? WHERE id = ?", nextStatus, nextRole, roleGrantId);
        if (!"ACTIVE".equals(nextStatus)) {
            jdbcTemplate.update("UPDATE auth_sessions SET revoked_at = now() WHERE user_id = ? AND revoked_at IS NULL", targetUserId);
        }
        auditService.record(
                principal.userId(),
                null,
                "CONTROL_STAFF_UPDATED",
                "USER_ROLE",
                roleGrantId,
                Map.of("role", prevRole, "status", prevStatus),
                Map.of("role", nextRole, "status", nextStatus),
                "Cập nhật nhân sự nội bộ Control"
        );
        return listControlStaff().stream().filter(s -> s.roleGrantId().equals(roleGrantId)).findFirst().orElseThrow();
    }
}
