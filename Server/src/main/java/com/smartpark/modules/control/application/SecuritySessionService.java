package com.smartpark.modules.control.application;

import com.smartpark.common.api.ApiException;
import com.smartpark.common.api.ErrorCode;
import com.smartpark.common.domain.RoleName;
import com.smartpark.common.security.SmartParkPrincipal;
import com.smartpark.common.security.TenantAuthorizationService;
import com.smartpark.modules.audit.application.AuditService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Domain service for Security & Active Auth Session Management (SRS S14, S45-S48, BE-03).
 * Restricted strictly to SYS_ADMIN (Least Privilege) and never returns token hashes or secrets.
 */
@Service
public class SecuritySessionService {

    private final JdbcTemplate jdbcTemplate;
    private final TenantAuthorizationService tenantAuthorizationService;
    private final AuditService auditService;

    public SecuritySessionService(JdbcTemplate jdbcTemplate,
                                  TenantAuthorizationService tenantAuthorizationService,
                                  AuditService auditService) {
        this.jdbcTemplate = jdbcTemplate;
        this.tenantAuthorizationService = tenantAuthorizationService;
        this.auditService = auditService;
    }

    public record AuthSessionItemDto(
            UUID id,
            UUID userId,
            String smartId,
            String fullName,
            String email,
            String portal,
            String deviceLabel,
            Instant createdAt,
            Instant expiresAt,
            boolean active
    ) {}

    public record RevokeSessionRequest(String reason) {}

    public record RevokeSessionResponse(UUID sessionId, boolean revoked) {}

    @Transactional(readOnly = true)
    public List<AuthSessionItemDto> listAuthSessions() {
        // Strict Least Privilege: only SYS_ADMIN may inspect platform-wide auth sessions
        tenantAuthorizationService.requireControlRole(RoleName.SYS_ADMIN);
        return jdbcTemplate.query(
                """
                SELECT s.id, s.user_id, u.smart_id, u.full_name, u.email,
                       s.portal, s.device_label, s.created_at, s.expires_at,
                       (s.revoked_at IS NULL AND s.expires_at > now() AND u.status = 'ACTIVE') AS is_active
                FROM auth_sessions s
                JOIN users u ON u.id = s.user_id
                ORDER BY is_active DESC, s.created_at DESC
                LIMIT 30
                """,
                (rs, rowNum) -> new AuthSessionItemDto(
                        (UUID) rs.getObject("id"),
                        (UUID) rs.getObject("user_id"),
                        rs.getString("smart_id"),
                        rs.getString("full_name"),
                        rs.getString("email"),
                        rs.getString("portal"),
                        rs.getString("device_label"),
                        rs.getTimestamp("created_at").toInstant(),
                        rs.getTimestamp("expires_at").toInstant(),
                        rs.getBoolean("is_active")
                )
        );
    }

    @Transactional
    public RevokeSessionResponse revokeAuthSession(UUID sessionId, RevokeSessionRequest request) {
        SmartParkPrincipal principal = tenantAuthorizationService.requireControlRole(RoleName.SYS_ADMIN);
        if (sessionId.equals(principal.authSessionId())) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Vui lòng dùng chức năng Đăng xuất để kết thúc phiên hiện tại của chính bạn");
        }
        int updated = jdbcTemplate.update(
                "UPDATE auth_sessions SET revoked_at = now() WHERE id = ? AND revoked_at IS NULL",
                sessionId
        );
        if (updated == 0) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Phiên đăng nhập không tồn tại hoặc đã bị thu hồi");
        }
        String reason = (request != null && request.reason() != null && !request.reason().isBlank())
                ? request.reason().trim()
                : "Thu hồi phiên đăng nhập từ xa qua trung tâm Bảo mật Control";
        auditService.record(
                principal.userId(),
                null,
                "AUTH_SESSION_REVOKED",
                "AUTH_SESSION",
                sessionId,
                Map.of("active", true),
                Map.of("active", false),
                reason
        );
        return new RevokeSessionResponse(sessionId, true);
    }
}
