package com.smartpark.modules.identity;

import com.smartpark.common.api.ApiException;
import com.smartpark.common.api.ErrorCode;
import com.smartpark.common.domain.PortalType;
import com.smartpark.common.domain.RoleName;
import com.smartpark.common.security.JwtProperties;
import com.smartpark.common.security.JwtService;
import com.smartpark.common.security.SmartParkPrincipal;
import com.smartpark.common.security.TenantAuthorizationService;
import com.smartpark.common.security.TokenHasher;
import com.smartpark.modules.audit.application.AuditService;
import com.smartpark.modules.identity.api.AuthController;
import com.smartpark.modules.identity.api.AuthDtos;
import com.smartpark.modules.identity.api.ControlOverviewController;
import com.smartpark.modules.identity.api.GoProfileController;
import com.smartpark.modules.identity.application.AuthService;
import com.smartpark.modules.identity.application.AuthSessionVerifierImpl;
import com.smartpark.modules.identity.domain.AuthSessionEntity;
import com.smartpark.modules.identity.domain.UserEntity;
import com.smartpark.modules.identity.domain.UserRoleEntity;
import com.smartpark.modules.identity.infrastructure.AuthSessionRepository;
import com.smartpark.modules.identity.infrastructure.UserRepository;
import com.smartpark.modules.identity.infrastructure.UserRoleRepository;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class IdentityUnitTest {

    private static final Instant NOW = Instant.parse("2026-12-15T00:00:00Z");
    private static final Clock FIXED_CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    private UserRepository userRepository;
    private UserRoleRepository userRoleRepository;
    private AuthSessionRepository authSessionRepository;
    private PasswordEncoder passwordEncoder;
    private JwtProperties jwtProperties;
    private JwtService jwtService;
    private AuditService auditService;
    private AuthService authService;

    @BeforeEach
    void setup() {
        userRepository = mock(UserRepository.class);
        userRoleRepository = mock(UserRoleRepository.class);
        authSessionRepository = mock(AuthSessionRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        jwtProperties = new JwtProperties(
                "smartpark-server",
                "unit-test-secret-key-with-at-least-32-bytes-length",
                600,
                3600,
                "sp_refresh_token",
                true
        );
        jwtService = new JwtService(jwtProperties, FIXED_CLOCK);
        auditService = mock(AuditService.class);
        authService = new AuthService(
                userRepository,
                userRoleRepository,
                authSessionRepository,
                passwordEncoder,
                jwtService,
                auditService,
                FIXED_CLOCK
        );
    }

    @Test
    void userEntityLockoutAndResetStateTransitionsAreExact() {
        UserEntity user = new UserEntity(
                UUID.randomUUID(), NOW, "u@test.local", "0901234567", "SP-DRV-1",
                "User", "hash", "ACTIVE", true, false, null
        );

        for (int i = 1; i <= 4; i++) {
            user.recordFailedLogin(NOW, 5, 15);
            assertThat(user.getFailedLoginCount()).isEqualTo(i);
            assertThat(user.getLockedUntil()).isNull();
            assertThat(user.isTemporarilyLocked(NOW)).isFalse();
        }

        user.recordFailedLogin(NOW, 5, 15);
        assertThat(user.getFailedLoginCount()).isEqualTo(5);
        assertThat(user.getLockedUntil()).isEqualTo(NOW.plusSeconds(900));
        assertThat(user.isTemporarilyLocked(NOW)).isTrue();
        assertThat(user.isTemporarilyLocked(NOW.plusSeconds(899))).isTrue();
        assertThat(user.isTemporarilyLocked(NOW.plusSeconds(900))).isFalse();

        user.resetFailedLogins();
        assertThat(user.getFailedLoginCount()).isZero();
        assertThat(user.getLockedUntil()).isNull();
    }

    @Test
    void authSessionEntityAndVerifierEnforceActiveStateAndIdempotentRevocation() {
        UUID sid = UUID.randomUUID();
        AuthSessionEntity session = new AuthSessionEntity(
                sid, NOW, UUID.randomUUID(), UUID.randomUUID(), PortalType.GO, "hash", "Phone", NOW.plusSeconds(60)
        );
        assertThat(session.isActiveAt(NOW)).isTrue();
        assertThat(session.isActiveAt(NOW.plusSeconds(60))).isFalse();

        session.markRotated(NOW.plusSeconds(10));
        assertThat(session.isActiveAt(NOW.plusSeconds(11))).isFalse();

        AuthSessionEntity revocable = new AuthSessionEntity(
                sid, NOW, UUID.randomUUID(), UUID.randomUUID(), PortalType.GO, "hash2", "Phone", NOW.plusSeconds(60)
        );
        Instant firstRevoke = NOW.plusSeconds(5);
        revocable.revoke(firstRevoke);
        revocable.revoke(NOW.plusSeconds(20));
        assertThat(revocable.getRevokedAt()).isEqualTo(firstRevoke);
        assertThat(revocable.isActiveAt(NOW.plusSeconds(6))).isFalse();

        AuthSessionVerifierImpl verifier = new AuthSessionVerifierImpl(authSessionRepository, userRepository, FIXED_CLOCK);
        assertThat(verifier.isSessionActive(null)).isFalse();
        when(authSessionRepository.findById(sid)).thenReturn(Optional.empty());
        assertThat(verifier.isSessionActive(sid)).isFalse();
        when(authSessionRepository.findById(sid)).thenReturn(Optional.of(revocable));
        assertThat(verifier.isSessionActive(sid)).isFalse();

        UUID activeUserId = UUID.randomUUID();
        AuthSessionEntity active = new AuthSessionEntity(
                sid, NOW, activeUserId, UUID.randomUUID(), PortalType.GO, "hash3", "Phone", NOW.plusSeconds(60)
        );
        when(authSessionRepository.findById(sid)).thenReturn(Optional.of(active));
        UserEntity activeUser = new UserEntity(
                activeUserId, NOW, "active@test.local", "0911111111", "SP-ACT-1",
                "Active User", "pw", "ACTIVE", true, false, null
        );
        when(userRepository.findById(activeUserId)).thenReturn(Optional.of(activeUser));
        assertThat(verifier.isSessionActive(sid)).isTrue();

        // Suspended user must fail active session verification even if auth_sessions row is not yet revoked
        UserEntity suspendedUser = new UserEntity(
                activeUserId, NOW, "active@test.local", "0911111111", "SP-ACT-1",
                "Suspended User", "pw", "SUSPENDED", true, false, null
        );
        when(userRepository.findById(activeUserId)).thenReturn(Optional.of(suspendedUser));
        assertThat(verifier.isSessionActive(sid)).isFalse();
    }

    @Test
    void authServiceLoginRefreshLogoutAndProfileMaskingWork() {
        UUID userId = UUID.randomUUID();
        UserEntity driver = new UserEntity(
                userId, NOW, "drv@test.local", "0912345678", "SP-DRV-10",
                "Tai Xe", "pwHash", "ACTIVE", true, false, null
        );
        when(userRepository.findByIdentifier("drv@test.local")).thenReturn(Optional.of(driver));
        when(passwordEncoder.matches("Secret@2026", "pwHash")).thenReturn(true);
        when(userRoleRepository.findByUserIdAndStatus(userId, "ACTIVE")).thenReturn(List.of(
                new UserRoleEntity(UUID.randomUUID(), NOW, userId, null, RoleName.DRIVER, "ACTIVE"),
                new UserRoleEntity(UUID.randomUUID(), NOW, userId, UUID.randomUUID(), RoleName.OWNER, "ACTIVE")
        ));

        AuthService.LoginResult loginResult = authService.login(new AuthDtos.LoginRequest(
                " drv@test.local ", "Secret@2026", PortalType.GO, null, "  "
        ));
        assertThat(loginResult.rawRefreshToken()).isNotBlank();
        assertThat(loginResult.response().portal()).isEqualTo(PortalType.GO);
        assertThat(loginResult.response().roles()).extracting(AuthDtos.RoleGrantDto::role)
                .containsExactly(RoleName.DRIVER);
        verify(authSessionRepository).save(any(AuthSessionEntity.class));

        // Blank refresh token -> AUTH_REQUIRED
        assertThatThrownBy(() -> authService.refresh("  ", null))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).errorCode())
                .isEqualTo(ErrorCode.AUTH_REQUIRED);

        // Expired refresh session -> revokes and throws AUTH_REQUIRED
        UUID familyId = UUID.randomUUID();
        String rawExpired = "expired-refresh-token";
        AuthSessionEntity expiredSession = new AuthSessionEntity(
                UUID.randomUUID(), NOW.minusSeconds(100), userId, familyId, PortalType.GO,
                TokenHasher.sha256Hex(rawExpired), "GO-Web", NOW.minusSeconds(1)
        );
        when(authSessionRepository.findByRefreshTokenHash(TokenHasher.sha256Hex(rawExpired)))
                .thenReturn(Optional.of(expiredSession));
        assertThatThrownBy(() -> authService.refresh(rawExpired, null))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).errorCode())
                .isEqualTo(ErrorCode.AUTH_REQUIRED);
        assertThat(expiredSession.getRevokedAt()).isEqualTo(NOW);

        // Active refresh session with revoked portal roles -> revokes family and throws FORBIDDEN
        String rawNoRoles = "no-roles-refresh-token";
        AuthSessionEntity activeSession = new AuthSessionEntity(
                UUID.randomUUID(), NOW, userId, familyId, PortalType.GO,
                TokenHasher.sha256Hex(rawNoRoles), "GO-Web", NOW.plusSeconds(300)
        );
        when(authSessionRepository.findByRefreshTokenHash(TokenHasher.sha256Hex(rawNoRoles)))
                .thenReturn(Optional.of(activeSession));
        when(userRepository.findById(userId)).thenReturn(Optional.of(driver));
        when(userRoleRepository.findByUserIdAndStatus(userId, "ACTIVE")).thenReturn(List.of());
        assertThatThrownBy(() -> authService.refresh(rawNoRoles, null))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).errorCode())
                .isEqualTo(ErrorCode.FORBIDDEN);
        verify(authSessionRepository).revokeFamily(familyId, NOW);

        // Short phone masking (< 6 chars) -> "***", missing user -> NOT_FOUND
        UserEntity shortPhoneUser = new UserEntity(
                userId, NOW, "s@test.local", "12345", "SP-DRV-11",
                "Short", "pwHash", "ACTIVE", true, false, null
        );
        when(userRepository.findById(userId)).thenReturn(Optional.of(shortPhoneUser));
        SmartParkPrincipal principal = new SmartParkPrincipal(
                userId, "SP-DRV-11", PortalType.GO, UUID.randomUUID(),
                List.of(new SmartParkPrincipal.RoleGrant(RoleName.DRIVER, null))
        );
        assertThat(authService.getProfile(principal).phoneMasked()).isEqualTo("***");

        when(userRepository.findById(userId)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> authService.getProfile(principal))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).errorCode())
                .isEqualTo(ErrorCode.NOT_FOUND);
    }

    @Test
    void authControlAndGoControllersDelegateAndBuildCookiesAndNullSafeOverview() {
        TenantAuthorizationService authz = mock(TenantAuthorizationService.class);
        AuthService mockAuthService = mock(AuthService.class);
        AuthController authController = new AuthController(mockAuthService, authz, jwtProperties);

        AuthDtos.AuthTokenResponse tokenRes = new AuthDtos.AuthTokenResponse(
                "jwt-1", "Bearer", 600, UUID.randomUUID(), "SP-1", "User", PortalType.GO, List.of()
        );
        AuthDtos.LoginRequest loginReq = new AuthDtos.LoginRequest("u", "Secret@1", PortalType.GO, null, "Web");
        when(mockAuthService.login(loginReq)).thenReturn(new AuthService.LoginResult(tokenRes, "raw-refresh-1"));

        MockHttpServletResponse res = new MockHttpServletResponse();
        ResponseEntity<AuthDtos.AuthTokenResponse> loginOut = authController.login(loginReq, res);
        assertThat(loginOut.getBody()).isEqualTo(tokenRes);
        assertThat(res.getHeader(HttpHeaders.SET_COOKIE))
                .contains("sp_refresh_token=raw-refresh-1", "HttpOnly", "Secure", "SameSite=Lax");

        // Refresh prefers cookie over body, falls back to body when cookie absent
        when(mockAuthService.refresh("body-rt", "Pixel")).thenReturn(new AuthService.LoginResult(tokenRes, "raw-refresh-2"));
        MockHttpServletRequest reqBodyOnly = new MockHttpServletRequest();
        MockHttpServletResponse resRefresh = new MockHttpServletResponse();
        authController.refresh(new AuthDtos.RefreshRequest("body-rt", "Pixel"), reqBodyOnly, resRefresh);
        verify(mockAuthService).refresh("body-rt", "Pixel");

        // Logout clears cookie
        SmartParkPrincipal principal = new SmartParkPrincipal(
                UUID.randomUUID(), "SP-1", PortalType.GO, UUID.randomUUID(), List.of()
        );
        when(authz.requirePrincipal()).thenReturn(principal);
        MockHttpServletResponse resLogout = new MockHttpServletResponse();
        ResponseEntity<Map<String, String>> logoutOut = authController.logout(resLogout);
        assertThat(logoutOut.getBody()).containsEntry("status", "LOGGED_OUT");
        assertThat(resLogout.getHeader(HttpHeaders.SET_COOKIE)).contains("Max-Age=0");

        // ControlOverviewController handles null JDBC counts safely as 0L
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForObject(anyString(), eq(Long.class))).thenReturn(null);
        ControlOverviewController overviewController = new ControlOverviewController(authz, jdbc, FIXED_CLOCK);
        ControlOverviewController.SystemOverviewResponse overview = overviewController.getSystemOverview().getBody();
        assertThat(overview).isNotNull();
        assertThat(overview.totalLots()).isZero();
        assertThat(overview.activeLots()).isZero();
        assertThat(overview.totalUsers()).isZero();
        assertThat(overview.activeParkingSessions()).isZero();
        assertThat(overview.generatedAtUtc()).isEqualTo(NOW);

        // GoProfileController delegates requireGoUser -> getProfile
        when(authz.requireGoUser()).thenReturn(principal);
        AuthDtos.AuthenticatedUserResponse profileDto = new AuthDtos.AuthenticatedUserResponse(
                principal.userId(), "SP-1", "User", "u@test.local", "090****678",
                PortalType.GO, false, List.of(), NOW
        );
        when(mockAuthService.getProfile(principal)).thenReturn(profileDto);
        GoProfileController goProfileController = new GoProfileController(authz, mockAuthService);
        assertThat(goProfileController.getMyProfile().getBody()).isEqualTo(profileDto);
    }

    @Test
    void authDtosEmitVietnameseValidationMessages() {
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        AuthDtos.LoginRequest invalid = new AuthDtos.LoginRequest("", "123", null, "1234567890123", "x".repeat(121));
        Set<ConstraintViolation<AuthDtos.LoginRequest>> violations = validator.validate(invalid);
        assertThat(violations).hasSize(5);
        assertThat(violations).extracting(ConstraintViolation::getMessage)
                .containsExactlyInAnyOrder(
                        "Vui lòng nhập email, số điện thoại hoặc SmartID",
                        "Mật khẩu phải từ 6 đến 128 ký tự",
                        "Thiếu thông tin cổng đăng nhập",
                        "Mã xác thực 2FA tối đa 12 ký tự",
                        "Tên thiết bị tối đa 120 ký tự"
                );
    }
}
