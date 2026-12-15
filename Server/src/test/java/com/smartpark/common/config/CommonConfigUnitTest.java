package com.smartpark.common.config;

import com.smartpark.common.security.JwtProperties;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.security.SecurityScheme;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CommonConfigUnitTest {

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    @Test
    void requestIdFilterPreservesValidUuidReplacesInvalidAndClearsMdc() throws Exception {
        RequestIdFilter filter = new RequestIdFilter();

        // Valid UUID preserved
        String validUuid = UUID.randomUUID().toString();
        MockHttpServletRequest req1 = new MockHttpServletRequest();
        req1.addHeader(RequestIdFilter.HEADER_REQUEST_ID, "  " + validUuid + "  ");
        MockHttpServletResponse res1 = new MockHttpServletResponse();
        filter.doFilter(req1, res1, (request, response) ->
                assertThat(MDC.get(RequestIdFilter.MDC_KEY)).isEqualTo(validUuid));
        assertThat(res1.getHeader(RequestIdFilter.HEADER_REQUEST_ID)).isEqualTo(validUuid);
        assertThat(MDC.get(RequestIdFilter.MDC_KEY)).isNull();

        // Invalid header replaced with fresh valid UUID
        MockHttpServletRequest req2 = new MockHttpServletRequest();
        req2.addHeader(RequestIdFilter.HEADER_REQUEST_ID, "not-a-uuid");
        MockHttpServletResponse res2 = new MockHttpServletResponse();
        filter.doFilter(req2, res2, (request, response) ->
                assertThat(UUID.fromString(MDC.get(RequestIdFilter.MDC_KEY))).isNotNull());
        assertThat(res2.getHeader(RequestIdFilter.HEADER_REQUEST_ID)).isNotEqualTo("not-a-uuid");
        assertThat(UUID.fromString(res2.getHeader(RequestIdFilter.HEADER_REQUEST_ID))).isNotNull();
        assertThat(MDC.get(RequestIdFilter.MDC_KEY)).isNull();

        // MDC still cleared if downstream throws
        MockHttpServletRequest req3 = new MockHttpServletRequest();
        MockHttpServletResponse res3 = new MockHttpServletResponse();
        FilterChain failingChain = (request, response) -> {
            throw new ServletException("boom");
        };
        assertThatThrownBy(() -> filter.doFilter(req3, res3, failingChain))
                .isInstanceOf(ServletException.class);
        assertThat(MDC.get(RequestIdFilter.MDC_KEY)).isNull();
        assertThat(RequestIdFilter.currentRequestUuid()).isNotNull();
    }

    @Test
    void jwtAndCorsPropertiesApplySafeDefaults() {
        JwtProperties defaulted = new JwtProperties("  ", "secret", 0, -5, " ", true);
        assertThat(defaulted.issuer()).isEqualTo("smartpark-server");
        assertThat(defaulted.accessTtlSeconds()).isEqualTo(600);
        assertThat(defaulted.refreshTtlSeconds()).isEqualTo(604800);
        assertThat(defaulted.refreshCookieName()).isEqualTo("sp_refresh_token");
        assertThat(defaulted.refreshCookieSecure()).isTrue();

        CorsProperties nullCors = new CorsProperties(null);
        assertThat(nullCors.allowedOrigins()).isEmpty();

        List<String> mutable = new ArrayList<>(List.of("http://localhost:3001"));
        CorsProperties copiedCors = new CorsProperties(mutable);
        mutable.add("http://evil.local");
        assertThat(copiedCors.allowedOrigins()).containsExactly("http://localhost:3001");
    }

    @Test
    void openApiConfigRegistersBearerJwtSecurityScheme() {
        OpenAPI api = new OpenApiConfig().smartParkOpenApi();
        assertThat(api.getInfo().getTitle()).isEqualTo("SmartPark V4.2 API");
        assertThat(api.getInfo().getVersion()).isEqualTo("0.1.0");
        SecurityScheme scheme = api.getComponents().getSecuritySchemes().get(OpenApiConfig.BEARER_SCHEME);
        assertThat(scheme).isNotNull();
        assertThat(scheme.getType()).isEqualTo(SecurityScheme.Type.HTTP);
        assertThat(scheme.getScheme()).isEqualTo("bearer");
        assertThat(scheme.getBearerFormat()).isEqualTo("JWT");
    }

    @Test
    void devSeedRunnerIsIdempotentWhenUsersAlreadyExistAndSeedsWhenEmpty() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        DevSeedRunner runner = new DevSeedRunner(jdbc, encoder);

        // Already seeded -> no writes
        when(jdbc.queryForObject("SELECT COUNT(*) FROM users", Long.class)).thenReturn(3L);
        runner.run(null);
        verify(jdbc, never()).update(anyString(), any(Object[].class));

        // Empty DB -> seeds rich synthetic dataset (users, lots, roles, capacities, 6x13 capabilities, gates, tariffs, vehicles, wallets, txns, reservations, holds, sessions, audits)
        when(jdbc.queryForObject("SELECT COUNT(*) FROM users", Long.class)).thenReturn(0L);
        when(encoder.encode(anyString())).thenReturn("hashed");
        runner.run(null);
        verify(encoder, times(2)).encode(anyString());
        verify(jdbc, times(99)).update(anyString(), any(Object[].class));
        verify(jdbc, times(2)).queryForObject(eq("SELECT COUNT(*) FROM users"), eq(Long.class));
    }
}
