package com.smartpark;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.io.IOException;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration tests for session logout, logout-all, profile phone masking, and append-only audit logs (SRS FR-M1-03, FR-M2-15).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthSessionAndAuditIntegrationTest {

    private static EmbeddedPostgres embeddedPostgres;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ObjectMapper objectMapper;

    private UUID driverId;

    @BeforeAll
    static void startPostgres() throws IOException {
        embeddedPostgres = EmbeddedPostgres.builder().start();
    }

    @AfterAll
    static void stopPostgres() throws IOException {
        if (embeddedPostgres != null) {
            embeddedPostgres.close();
        }
    }

    @DynamicPropertySource
    static void configureDatasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> embeddedPostgres.getJdbcUrl("postgres", "postgres"));
        registry.add("spring.datasource.username", () -> "postgres");
        registry.add("spring.datasource.password", () -> "postgres");
    }

    @BeforeEach
    void setupUser() {
        jdbcTemplate.execute("TRUNCATE TABLE auth_sessions, user_roles, users RESTART IDENTITY CASCADE");
        driverId = UUID.randomUUID();
        jdbcTemplate.update("""
                INSERT INTO users (id, email, phone, smart_id, full_name, password_hash, status, phone_verified, two_fa_enabled)
                VALUES (?, 'audit.driver@test.local', '0987654321', 'SP-DRV-7777', 'Nguyen Van Audit', ?, 'ACTIVE', TRUE, FALSE)
                """, driverId, passwordEncoder.encode("Audit@2026"));
        jdbcTemplate.update(
                "INSERT INTO user_roles (user_id, lot_id, role, status) VALUES (?, NULL, 'DRIVER', 'ACTIVE')",
                driverId
        );
    }

    @Test
    void logoutRevokesOnlyCurrentDeviceWhileLogoutAllRevokesEveryDevice() throws Exception {
        // Device 1 login
        MvcResult dev1 = login("Device-1");
        String token1 = extractAccessToken(dev1);
        Cookie refresh1 = dev1.getResponse().getCookie("sp_refresh_token");

        // Device 2 login
        MvcResult dev2 = login("Device-2");
        String token2 = extractAccessToken(dev2);

        // /me masks phone number
        mockMvc.perform(get("/api/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phoneMasked").value("098****321"))
                .andExpect(jsonPath("$.smartId").value("SP-DRV-7777"));

        // Logout Device 1 -> token1 and refresh1 become invalid, Device 2 remains active
        mockMvc.perform(post("/api/v1/auth/logout")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("LOGGED_OUT"));

        mockMvc.perform(get("/api/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token1))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/auth/refresh").cookie(refresh1))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token2))
                .andExpect(status().isOk());

        // Device 3 login + logout-all -> both Device 2 and Device 3 revoked immediately
        String token3 = extractAccessToken(login("Device-3"));
        mockMvc.perform(post("/api/v1/auth/logout-all")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token3))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("LOGGED_OUT_ALL"));

        mockMvc.perform(get("/api/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token2))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token3))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void auditLogsAreRecordedAndProtectedByAppendOnlyTrigger() throws Exception {
        login("Audit-Device");

        Integer auditCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_logs WHERE actor_id = ? AND action = 'AUTH_LOGIN_SUCCESS'",
                Integer.class, driverId);
        assertThat(auditCount).isGreaterThanOrEqualTo(1);

        UUID auditId = jdbcTemplate.queryForObject(
                "SELECT id FROM audit_logs WHERE actor_id = ? ORDER BY created_at DESC LIMIT 1",
                UUID.class, driverId);

        assertThatThrownBy(() -> jdbcTemplate.update(
                "UPDATE audit_logs SET reason = 'tampered' WHERE id = ?", auditId
        )).isInstanceOf(DataIntegrityViolationException.class);

        assertThatThrownBy(() -> jdbcTemplate.update(
                "DELETE FROM audit_logs WHERE id = ?", auditId
        )).isInstanceOf(DataIntegrityViolationException.class);
    }

    private MvcResult login(String deviceLabel) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "identifier", "audit.driver@test.local",
                                "password", "Audit@2026",
                                "portal", "GO",
                                "deviceLabel", deviceLabel
                        ))))
                .andExpect(status().isOk())
                .andReturn();
    }

    private String extractAccessToken(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("accessToken").asText();
    }
}
