package com.smartpark.modules.identity.application;

import com.smartpark.common.api.ApiException;
import com.smartpark.common.api.ErrorCode;
import com.smartpark.common.domain.PortalType;
import com.smartpark.common.security.JwtService;
import com.smartpark.common.security.SmartParkPrincipal;
import com.smartpark.common.security.TokenHasher;
import com.smartpark.modules.audit.application.AuditService;
import com.smartpark.modules.identity.api.AuthDtos;
import com.smartpark.modules.identity.domain.AuthSessionEntity;
import com.smartpark.modules.identity.domain.UserEntity;
import com.smartpark.modules.identity.domain.UserRoleEntity;
import com.smartpark.modules.identity.infrastructure.AuthSessionRepository;
import com.smartpark.modules.identity.infrastructure.UserRepository;
import com.smartpark.modules.identity.infrastructure.UserRoleRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Identity & authentication service enforcing SRS FR-M1-03..06 and BE-03:
 * - Portal-isolated login (CONTROL / PARTNER / GO)
 * - 5-attempt lockout without revealing account existence
 * - Mandatory 2FA on CONTROL portal
 * - Rotating opaque refresh tokens with family reuse revocation
 */
@Service
public class AuthService {

    private static final int MAX_FAILED_LOGIN_ATTEMPTS = 5;
    private static final long LOCKOUT_MINUTES = 15;

    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;
    private final AuthSessionRepository authSessionRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuditService auditService;
    private final Clock clock;

    public AuthService(UserRepository userRepository,
                       UserRoleRepository userRoleRepository,
                       AuthSessionRepository authSessionRepository,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService,
                       AuditService auditService,
                       Clock clock) {
        this.userRepository = userRepository;
        this.userRoleRepository = userRoleRepository;
        this.authSessionRepository = authSessionRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.auditService = auditService;
        this.clock = clock;
    }

    public record LoginResult(AuthDtos.AuthTokenResponse response, String rawRefreshToken) {
    }

    @Transactional(noRollbackFor = ApiException.class)
    public LoginResult login(AuthDtos.LoginRequest request) {
        Instant now = clock.instant();
        UserEntity user = userRepository.findByIdentifier(request.identifier().trim())
                .orElseThrow(() -> new ApiException(ErrorCode.INVALID_CREDENTIALS, "Thông tin đăng nhập không chính xác"));

        if (user.isTemporarilyLocked(now)) {
            throw new ApiException(ErrorCode.ACCOUNT_LOCKED, "Tài khoản tạm khóa do đăng nhập sai nhiều lần, vui lòng thử lại sau");
        }

        // SRS FR-M1-04: Verify password BEFORE revealing account status (prevents user enumeration on suspended accounts)
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            user.recordFailedLogin(now, MAX_FAILED_LOGIN_ATTEMPTS, LOCKOUT_MINUTES);
            userRepository.save(user);
            auditService.record(user.getId(), null, "AUTH_LOGIN_FAILED", "USER", user.getId(),
                    null, Map.of("portal", request.portal().name(), "failedCount", user.getFailedLoginCount()), "Invalid password");
            if (user.isTemporarilyLocked(now)) {
                throw new ApiException(ErrorCode.ACCOUNT_LOCKED, "Tài khoản tạm khóa do đăng nhập sai 5 lần liên tiếp");
            }
            throw new ApiException(ErrorCode.INVALID_CREDENTIALS, "Thông tin đăng nhập không chính xác");
        }

        if (!"ACTIVE".equals(user.getStatus())) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Tài khoản hiện không khả dụng");
        }

        List<SmartParkPrincipal.RoleGrant> portalGrants = loadPortalGrants(user.getId(), request.portal());
        if (portalGrants.isEmpty()) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Tài khoản không có quyền truy cập cổng " + request.portal().name());
        }

        // SRS FR-M1-06 / BE-03: Control portal requires 2FA; invalid TOTP attempts count toward 5-attempt lockout
        if (request.portal() == PortalType.CONTROL) {
            if (!user.isTwoFaEnabled() || user.getTwoFaSecretHash() == null) {
                throw new ApiException(ErrorCode.TWO_FA_REQUIRED, "Tài khoản quản trị bắt buộc kích hoạt xác thực 2 bước (2FA)");
            }
            if (request.totpCode() == null || request.totpCode().isBlank()) {
                throw new ApiException(ErrorCode.TWO_FA_REQUIRED, "Mã xác thực 2FA không hợp lệ hoặc bị thiếu");
            }
            if (!passwordEncoder.matches(request.totpCode().trim(), user.getTwoFaSecretHash())) {
                user.recordFailedLogin(now, MAX_FAILED_LOGIN_ATTEMPTS, LOCKOUT_MINUTES);
                userRepository.save(user);
                auditService.record(user.getId(), null, "AUTH_LOGIN_FAILED", "USER", user.getId(),
                        null, Map.of("portal", request.portal().name(), "reason", "INVALID_2FA", "failedCount", user.getFailedLoginCount()),
                        "Invalid 2FA code");
                if (user.isTemporarilyLocked(now)) {
                    throw new ApiException(ErrorCode.ACCOUNT_LOCKED, "Tài khoản tạm khóa do nhập sai 2FA 5 lần liên tiếp");
                }
                throw new ApiException(ErrorCode.TWO_FA_REQUIRED, "Mã xác thực 2FA không chính xác");
            }
        }

        user.resetFailedLogins();
        userRepository.save(user);

        String deviceLabel = (request.deviceLabel() == null || request.deviceLabel().isBlank())
                ? request.portal().name() + "-Web"
                : request.deviceLabel().trim();

        return createSessionAndIssueTokens(user, request.portal(), portalGrants, UUID.randomUUID(), deviceLabel, now);
    }

    @Transactional(noRollbackFor = ApiException.class)
    public LoginResult refresh(String rawRefreshToken, String deviceLabel) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new ApiException(ErrorCode.AUTH_REQUIRED, "Thiếu refresh token");
        }
        Instant now = clock.instant();
        String hash = TokenHasher.sha256Hex(rawRefreshToken.trim());
        AuthSessionEntity session = authSessionRepository.findByRefreshTokenHash(hash)
                .orElseThrow(() -> new ApiException(ErrorCode.AUTH_REQUIRED, "Phiên đăng nhập không hợp lệ"));

        // SRS BE-03: Refresh token reuse detection -> revoke entire session family immediately
        if (session.getRotatedAt() != null || session.getRevokedAt() != null) {
            authSessionRepository.revokeFamily(session.getFamilyId(), now);
            auditService.record(session.getUserId(), null, "AUTH_REFRESH_REUSE_REVOKED", "AUTH_SESSION", session.getId(),
                    null, Map.of("familyId", session.getFamilyId().toString()), "Detected refresh token reuse");
            throw new ApiException(ErrorCode.AUTH_REQUIRED, "Phát hiện bất thường phiên đăng nhập, vui lòng đăng nhập lại");
        }

        if (!session.getExpiresAt().isAfter(now)) {
            session.revoke(now);
            authSessionRepository.save(session);
            throw new ApiException(ErrorCode.AUTH_REQUIRED, "Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại");
        }

        UserEntity user = userRepository.findById(session.getUserId())
                .filter(u -> "ACTIVE".equals(u.getStatus()))
                .orElseThrow(() -> new ApiException(ErrorCode.FORBIDDEN, "Tài khoản không khả dụng"));

        List<SmartParkPrincipal.RoleGrant> portalGrants = loadPortalGrants(user.getId(), session.getPortal());
        if (portalGrants.isEmpty()) {
            authSessionRepository.revokeFamily(session.getFamilyId(), now);
            throw new ApiException(ErrorCode.FORBIDDEN, "Quyền truy cập đã bị thu hồi");
        }

        session.markRotated(now);
        authSessionRepository.save(session);

        String effectiveDevice = (deviceLabel == null || deviceLabel.isBlank()) ? session.getDeviceLabel() : deviceLabel.trim();
        return createSessionAndIssueTokens(user, session.getPortal(), portalGrants, session.getFamilyId(), effectiveDevice, now);
    }

    @Transactional
    public void logoutCurrent(SmartParkPrincipal principal) {
        Instant now = clock.instant();
        authSessionRepository.findById(principal.authSessionId()).ifPresent(session -> {
            session.revoke(now);
            authSessionRepository.save(session);
        });
        auditService.record(principal.userId(), null, "AUTH_LOGOUT", "AUTH_SESSION", principal.authSessionId(),
                null, Map.of("portal", principal.portal().name()), "User logout");
    }

    @Transactional
    public void logoutAll(SmartParkPrincipal principal) {
        Instant now = clock.instant();
        int revokedCount = authSessionRepository.revokeAllForUser(principal.userId(), now);
        auditService.record(principal.userId(), null, "AUTH_LOGOUT_ALL", "USER", principal.userId(),
                null, Map.of("revokedSessions", revokedCount), "User logout all devices");
    }

    @Transactional(readOnly = true)
    public AuthDtos.AuthenticatedUserResponse getProfile(SmartParkPrincipal principal) {
        UserEntity user = userRepository.findById(principal.userId())
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy hồ sơ người dùng"));
        List<AuthDtos.RoleGrantDto> roles = principal.grants().stream()
                .map(g -> new AuthDtos.RoleGrantDto(g.role(), g.lotId()))
                .toList();
        return new AuthDtos.AuthenticatedUserResponse(
                user.getId(),
                user.getSmartId(),
                user.getFullName(),
                user.getEmail(),
                maskPhone(user.getPhone()),
                principal.portal(),
                user.isTwoFaEnabled(),
                roles,
                clock.instant()
        );
    }

    private LoginResult createSessionAndIssueTokens(UserEntity user,
                                                    PortalType portal,
                                                    List<SmartParkPrincipal.RoleGrant> grants,
                                                    UUID familyId,
                                                    String deviceLabel,
                                                    Instant now) {
        String rawRefreshToken = TokenHasher.generateOpaqueToken();
        UUID sessionId = UUID.randomUUID();
        AuthSessionEntity authSession = new AuthSessionEntity(
                sessionId,
                now,
                user.getId(),
                familyId,
                portal,
                TokenHasher.sha256Hex(rawRefreshToken),
                deviceLabel,
                now.plusSeconds(jwtService.refreshTtlSeconds())
        );
        authSessionRepository.save(authSession);

        SmartParkPrincipal principal = new SmartParkPrincipal(user.getId(), user.getSmartId(), portal, sessionId, grants);
        String accessToken = jwtService.issueAccessToken(principal);

        auditService.record(user.getId(), null, "AUTH_LOGIN_SUCCESS", "AUTH_SESSION", sessionId,
                null, Map.of("portal", portal.name(), "familyId", familyId.toString()), null);

        List<AuthDtos.RoleGrantDto> roleDtos = grants.stream()
                .map(g -> new AuthDtos.RoleGrantDto(g.role(), g.lotId()))
                .toList();

        AuthDtos.AuthTokenResponse response = new AuthDtos.AuthTokenResponse(
                accessToken,
                "Bearer",
                jwtService.accessTtlSeconds(),
                user.getId(),
                user.getSmartId(),
                user.getFullName(),
                portal,
                roleDtos
        );
        return new LoginResult(response, rawRefreshToken);
    }

    private List<SmartParkPrincipal.RoleGrant> loadPortalGrants(UUID userId, PortalType portal) {
        List<UserRoleEntity> activeRoles = userRoleRepository.findByUserIdAndStatus(userId, "ACTIVE");
        return activeRoles.stream()
                .filter(ur -> ur.getRole().portalType() == portal)
                .map(ur -> new SmartParkPrincipal.RoleGrant(ur.getRole(), ur.getLotId()))
                .toList();
    }

    private String maskPhone(String phone) {
        if (phone == null || phone.length() < 6) {
            return "***";
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 3);
    }
}
