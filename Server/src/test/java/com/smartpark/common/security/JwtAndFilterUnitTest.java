package com.smartpark.common.security;

import com.smartpark.common.domain.PortalType;
import com.smartpark.common.domain.RoleName;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class JwtAndFilterUnitTest {

    private static final String VALID_SECRET = "unit-test-secret-key-with-at-least-32-bytes-length";
    private static final Instant NOW = Instant.parse("2026-12-15T00:00:00Z");
    private static final Clock FIXED_CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void smartParkPrincipalEnforcesRoleScopeAndImmutability() {
        UUID userId = UUID.randomUUID();
        UUID lotA = UUID.randomUUID();
        UUID lotB = UUID.randomUUID();

        SmartParkPrincipal principal = new SmartParkPrincipal(
                userId,
                "SP-OWN-1",
                PortalType.PARTNER,
                UUID.randomUUID(),
                List.of(
                        new SmartParkPrincipal.RoleGrant(RoleName.OWNER, lotA),
                        new SmartParkPrincipal.RoleGrant(RoleName.GUARD, lotA),
                        new SmartParkPrincipal.RoleGrant(RoleName.MANAGER, lotB)
                )
        );

        assertThat(principal.getName()).isEqualTo(userId.toString());
        assertThat(principal.hasLotRole(null, RoleName.OWNER)).isFalse();
        assertThat(principal.hasLotRole(lotA, RoleName.OWNER)).isTrue();
        assertThat(principal.hasLotRole(lotA, RoleName.MANAGER)).isFalse();
        assertThat(principal.hasPlatformRole(RoleName.OWNER)).isFalse();
        assertThat(principal.rolesForLot(null)).isEmpty();
        assertThat(principal.rolesForLot(lotA)).containsExactlyInAnyOrder(RoleName.OWNER, RoleName.GUARD);
        assertThat(principal.accessibleLotIds()).containsExactlyInAnyOrder(lotA, lotB);

        SmartParkPrincipal nullGrants = new SmartParkPrincipal(userId, "SP-1", PortalType.GO, UUID.randomUUID(), null);
        assertThat(nullGrants.grants()).isEmpty();
    }

    @Test
    void jwtServiceRejectsWeakSecretWrongKeyWrongIssuerAndMalformedTokens() {
        JwtProperties shortSecret = new JwtProperties("smartpark-server", "too-short", 600, 3600, "c", false);
        assertThatThrownBy(() -> new JwtService(shortSecret, FIXED_CLOCK))
                .isInstanceOf(IllegalStateException.class);
        JwtProperties nullSecret = new JwtProperties("smartpark-server", null, 600, 3600, "c", false);
        assertThatThrownBy(() -> new JwtService(nullSecret, FIXED_CLOCK))
                .isInstanceOf(IllegalStateException.class);

        JwtService svc = new JwtService(new JwtProperties("smartpark-server", VALID_SECRET, 600, 3600, "c", false), FIXED_CLOCK);
        UUID lotId = UUID.randomUUID();
        SmartParkPrincipal p = new SmartParkPrincipal(
                UUID.randomUUID(), "SP-1", PortalType.CONTROL, UUID.randomUUID(),
                List.of(
                        new SmartParkPrincipal.RoleGrant(RoleName.SYS_ADMIN, null),
                        new SmartParkPrincipal.RoleGrant(RoleName.OWNER, lotId)
                )
        );
        String token = svc.issueAccessToken(p);

        assertThat(svc.parseAccessToken(null)).isEmpty();
        assertThat(svc.parseAccessToken("   ")).isEmpty();
        assertThat(svc.parseAccessToken(token + "tamper")).isEmpty();

        Optional<SmartParkPrincipal> parsed = svc.parseAccessToken(token);
        assertThat(parsed).isPresent();
        assertThat(parsed.get().grants()).hasSize(2);
        assertThat(parsed.get().hasPlatformRole(RoleName.SYS_ADMIN)).isTrue();
        assertThat(parsed.get().hasLotRole(lotId, RoleName.OWNER)).isTrue();

        JwtService otherKey = new JwtService(
                new JwtProperties("smartpark-server", "another-secret-key-with-at-least-32-bytes-length", 600, 3600, "c", false),
                FIXED_CLOCK
        );
        assertThat(otherKey.parseAccessToken(token)).isEmpty();

        JwtService otherIssuer = new JwtService(new JwtProperties("other-issuer", VALID_SECRET, 600, 3600, "c", false), FIXED_CLOCK);
        assertThat(otherIssuer.parseAccessToken(token)).isEmpty();
    }

    @Test
    void jwtAuthenticationFilterPopulatesContextOnlyForValidActiveSession() throws Exception {
        JwtService jwtService = new JwtService(new JwtProperties("smartpark-server", VALID_SECRET, 600, 3600, "c", false), FIXED_CLOCK);
        AuthSessionVerifier verifier = mock(AuthSessionVerifier.class);
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwtService, verifier);

        UUID sid = UUID.randomUUID();
        UUID lot1 = UUID.randomUUID();
        UUID lot2 = UUID.randomUUID();
        SmartParkPrincipal principal = new SmartParkPrincipal(
                UUID.randomUUID(), "SP-OWN-1", PortalType.PARTNER, sid,
                List.of(
                        new SmartParkPrincipal.RoleGrant(RoleName.OWNER, lot1),
                        new SmartParkPrincipal.RoleGrant(RoleName.OWNER, lot2),
                        new SmartParkPrincipal.RoleGrant(RoleName.GUARD, lot2)
                )
        );
        String validToken = jwtService.issueAccessToken(principal);

        // 1. Valid token + active session -> authenticated with deduplicated ROLE_* authorities
        when(verifier.isSessionActive(sid)).thenReturn(true);
        MockHttpServletRequest req1 = new MockHttpServletRequest();
        req1.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + validToken);
        MockHttpServletResponse res1 = new MockHttpServletResponse();
        FilterChain chain1 = mock(FilterChain.class);
        filter.doFilter(req1, res1, chain1);
        verify(chain1).doFilter(req1, res1);

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assertThat(auth).isNotNull();
        assertThat(auth.getPrincipal()).isEqualTo(principal);
        assertThat(auth.getAuthorities()).extracting(GrantedAuthority::getAuthority)
                .containsExactlyInAnyOrder("ROLE_OWNER", "ROLE_GUARD");

        // 2. Revoked/inactive session -> stays unauthenticated
        SecurityContextHolder.clearContext();
        when(verifier.isSessionActive(sid)).thenReturn(false);
        MockHttpServletRequest req2 = new MockHttpServletRequest();
        req2.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + validToken);
        FilterChain chain2 = mock(FilterChain.class);
        filter.doFilter(req2, new MockHttpServletResponse(), chain2);
        verify(chain2).doFilter(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();

        // 3. Non-Bearer header -> verifier not called
        AuthSessionVerifier freshVerifier = mock(AuthSessionVerifier.class);
        JwtAuthenticationFilter freshFilter = new JwtAuthenticationFilter(jwtService, freshVerifier);
        MockHttpServletRequest req3 = new MockHttpServletRequest();
        req3.addHeader(HttpHeaders.AUTHORIZATION, "Basic dXNlcjpwYXNz");
        freshFilter.doFilter(req3, new MockHttpServletResponse(), mock(FilterChain.class));
        verifyNoInteractions(freshVerifier);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }
}
