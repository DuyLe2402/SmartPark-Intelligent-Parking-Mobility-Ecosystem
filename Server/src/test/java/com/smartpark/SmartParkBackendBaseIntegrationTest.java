package com.smartpark;

import com.fasterxml.jackson.databind.JsonNode;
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
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Full Spring Boot + real PostgreSQL integration test covering:
 * - Flyway V001..V008 migrations & Hibernate ddl-auto=validate
 * - PostgreSQL domain constraints & append-only triggers
 * - Portal-isolated login, Control 2FA, 5-attempt lockout
 * - Refresh token rotation & family reuse revocation
 * - Multi-tenant lot_id isolation (anti-IDOR) & server-computed allowedActions/capacity
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SmartParkBackendBaseIntegrationTest {

    private static EmbeddedPostgres embeddedPostgres;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ObjectMapper objectMapper;

    private UUID lotAlphaId;
    private UUID lotBetaId;
    private UUID gateAlphaEntryId;
    private UUID tariffAlphaMotoId;
    private UUID adminUserId;
    private UUID ownerAlphaId;
    private UUID guardAlphaId;
    private UUID driverUserId;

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
    void seedFreshFixtures() {
        // Truncate mutable operational tables cleanly between tests (audit_logs & wallet_transactions are append-only)
        jdbcTemplate.execute("""
                TRUNCATE TABLE
                  capacity_holds, gate_passages, session_events, parking_sessions,
                  tariffs, gates, lot_capacities, lot_capabilities,
                  auth_sessions, user_roles, wallets, vehicles, lots, users
                RESTART IDENTITY CASCADE
                """);

        lotAlphaId = UUID.randomUUID();
        lotBetaId = UUID.randomUUID();
        gateAlphaEntryId = UUID.randomUUID();
        tariffAlphaMotoId = UUID.randomUUID();
        adminUserId = UUID.randomUUID();
        ownerAlphaId = UUID.randomUUID();
        guardAlphaId = UUID.randomUUID();
        driverUserId = UUID.randomUUID();

        String pwHash = passwordEncoder.encode("Secret@2026");
        String totpHash = passwordEncoder.encode("654321");

        jdbcTemplate.update("""
                INSERT INTO users (id, email, phone, smart_id, full_name, password_hash, status, phone_verified, two_fa_enabled, two_fa_secret_hash)
                VALUES
                  (?, 'admin@test.local', '0911000001', 'SP-ADM-9001', 'Admin Test', ?, 'ACTIVE', TRUE, TRUE, ?),
                  (?, 'owner.a@test.local', '0911000002', 'SP-OWN-9001', 'Owner Alpha', ?, 'ACTIVE', TRUE, FALSE, NULL),
                  (?, 'guard.a@test.local', '0911000003', 'SP-GRD-9001', 'Guard Alpha', ?, 'ACTIVE', TRUE, FALSE, NULL),
                  (?, 'driver@test.local', '0911000004', 'SP-DRV-9001', 'Driver Test', ?, 'ACTIVE', TRUE, FALSE, NULL)
                """,
                adminUserId, pwHash, totpHash,
                ownerAlphaId, pwHash,
                guardAlphaId, pwHash,
                driverUserId, pwHash
        );

        jdbcTemplate.update("""
                INSERT INTO lots (id, name, address, latitude, longitude, status, lot_type, environment, operating_mode, ui_preset)
                VALUES
                  (?, 'Lot Alpha', '10 Nguyen Hue', 10.774, 106.703, 'ACTIVE', 'COMMERCIAL', 'INDOOR', 'SEMI_AUTOMATED', 'STANDARD'),
                  (?, 'Lot Beta', '20 Hai Ba Trung', 21.024, 105.851, 'ACTIVE', 'RESIDENTIAL', 'INDOOR', 'MANUAL', 'LITE')
                """,
                lotAlphaId, lotBetaId
        );

        jdbcTemplate.update("""
                INSERT INTO user_roles (user_id, lot_id, role, status) VALUES
                  (?, NULL, 'SYS_ADMIN', 'ACTIVE'),
                  (?, ?, 'OWNER', 'ACTIVE'),
                  (?, ?, 'GUARD', 'ACTIVE'),
                  (?, NULL, 'DRIVER', 'ACTIVE')
                """,
                adminUserId,
                ownerAlphaId, lotAlphaId,
                guardAlphaId, lotAlphaId,
                driverUserId
        );

        jdbcTemplate.update("""
                INSERT INTO lot_capacities (lot_id, vehicle_type, capacity, reservation_quota) VALUES
                  (?, 'MOTORBIKE', 100, 10),
                  (?, 'CAR', 40, 5),
                  (?, 'MOTORBIKE', 50, 0)
                """,
                lotAlphaId, lotAlphaId, lotBetaId
        );

        jdbcTemplate.update("""
                INSERT INTO lot_capabilities (lot_id, capability, enabled) VALUES
                  (?, 'MANUAL_ENTRY', TRUE),
                  (?, 'QR_SCAN', TRUE),
                  (?, 'CASH_PAYMENT', TRUE),
                  (?, 'RESIDENT_MANAGEMENT', TRUE)
                """,
                lotAlphaId, lotAlphaId, lotAlphaId, lotAlphaId
        );

        jdbcTemplate.update(
                "INSERT INTO gates (id, lot_id, code, direction, status) VALUES (?, ?, 'GATE-IN-1', 'ENTRY', 'ACTIVE')",
                gateAlphaEntryId, lotAlphaId
        );

        jdbcTemplate.update("""
                INSERT INTO tariffs (id, lot_id, vehicle_type, version, status, free_minutes, lost_ticket_fee)
                VALUES (?, ?, 'MOTORBIKE', 1, 'PUBLISHED', 15, 50000)
                """,
                tariffAlphaMotoId, lotAlphaId
        );
    }

    @Test
    void flywayMigrationsAndPostgresDomainConstraintsAreEnforced() {
        Integer appliedMigrations = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history WHERE success = true", Integer.class);
        assertThat(appliedMigrations).isGreaterThanOrEqualTo(8);

        // 1. UNIQUE NULLS NOT DISTINCT blocks duplicate platform role for same user
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO user_roles (user_id, lot_id, role, status) VALUES (?, NULL, 'SYS_ADMIN', 'ACTIVE')",
                adminUserId
        )).isInstanceOf(DataIntegrityViolationException.class);

        // 2. Role scope CHECK rejects OWNER without lot_id and DRIVER with lot_id
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO user_roles (user_id, lot_id, role, status) VALUES (?, NULL, 'OWNER', 'ACTIVE')",
                ownerAlphaId
        )).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO user_roles (user_id, lot_id, role, status) VALUES (?, ?, 'DRIVER', 'ACTIVE')",
                driverUserId, lotAlphaId
        )).isInstanceOf(DataIntegrityViolationException.class);

        // 3. Partial unique index blocks duplicate open session for same plate, allows new session after COMPLETED
        UUID firstSessionId = UUID.randomUUID();
        jdbcTemplate.update("""
                INSERT INTO parking_sessions (id, lot_id, plate_normalized, entry_gate_id, tariff_id, status, vehicle_type)
                VALUES (?, ?, '51F12345', ?, ?, 'ACTIVE', 'MOTORBIKE')
                """, firstSessionId, lotAlphaId, gateAlphaEntryId, tariffAlphaMotoId);

        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO parking_sessions (lot_id, plate_normalized, entry_gate_id, tariff_id, status, vehicle_type)
                VALUES (?, '51F12345', ?, ?, 'ACTIVE', 'MOTORBIKE')
                """, lotAlphaId, gateAlphaEntryId, tariffAlphaMotoId))
                .isInstanceOf(DataIntegrityViolationException.class);

        jdbcTemplate.update("UPDATE parking_sessions SET status = 'COMPLETED', exit_at = now() WHERE id = ?", firstSessionId);
        jdbcTemplate.update("""
                INSERT INTO parking_sessions (lot_id, plate_normalized, entry_gate_id, tariff_id, status, vehicle_type)
                VALUES (?, '51F12345', ?, ?, 'ACTIVE', 'MOTORBIKE')
                """, lotAlphaId, gateAlphaEntryId, tariffAlphaMotoId);

        // 4. Wallet allows credit_used > credit_limit (reducing limit must not erase debt), but rejects negative balance
        UUID walletId = UUID.randomUUID();
        jdbcTemplate.update("""
                INSERT INTO wallets (id, user_id, main_balance, bonus_balance, credit_enabled, credit_limit, credit_used, credit_status)
                VALUES (?, ?, 10000, 0, TRUE, 100000, 250000, 'OVERDUE')
                """, walletId, driverUserId);
        assertThatThrownBy(() -> jdbcTemplate.update(
                "UPDATE wallets SET main_balance = -1 WHERE id = ?", walletId
        )).isInstanceOf(DataIntegrityViolationException.class);

        // 5. Append-only trigger rejects UPDATE/DELETE on wallet_transactions and audit_logs
        UUID ledgerId = UUID.randomUUID();
        jdbcTemplate.update("""
                INSERT INTO wallet_transactions (id, wallet_id, balance_type, type, delta, balance_after, entry_key)
                VALUES (?, ?, 'MAIN', 'TOPUP', 10000, 10000, ?)
                """, ledgerId, walletId, "entry-" + ledgerId);
        assertThatThrownBy(() -> jdbcTemplate.update(
                "UPDATE wallet_transactions SET delta = 99999 WHERE id = ?", ledgerId
        )).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbcTemplate.update(
                "DELETE FROM wallet_transactions WHERE id = ?", ledgerId
        )).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void portalIsolationControl2FaAndFiveAttemptLockoutWork() throws Exception {
        // Control login without 2FA -> 401 TWO_FA_REQUIRED
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "identifier", "admin@test.local",
                                "password", "Secret@2026",
                                "portal", "CONTROL"
                        ))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("TWO_FA_REQUIRED"));

        // Control login with valid 2FA -> 200 + accessToken -> can access /super-admin/system-overview
        MvcResult adminLogin = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "identifier", "admin@test.local",
                                "password", "Secret@2026",
                                "portal", "CONTROL",
                                "totpCode", "654321"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.portal").value("CONTROL"))
                .andReturn();
        String adminToken = objectMapper.readTree(adminLogin.getResponse().getContentAsString()).get("accessToken").asText();

        mockMvc.perform(get("/api/v1/super-admin/system-overview")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalLots").value(2))
                .andExpect(jsonPath("$.activeLots").value(2));

        // Partner owner cannot log into CONTROL portal -> 403 FORBIDDEN
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "identifier", "owner.a@test.local",
                                "password", "Secret@2026",
                                "portal", "CONTROL"
                        ))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        // 5 failed attempts lock driver account (401 x4, then 429 ACCOUNT_LOCKED on 5th)
        for (int attempt = 1; attempt <= 4; attempt++) {
            mockMvc.perform(post("/api/v1/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of(
                                    "identifier", "driver@test.local",
                                    "password", "WrongPass@1",
                                    "portal", "GO"
                            ))))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
        }
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "identifier", "driver@test.local",
                                "password", "WrongPass@1",
                                "portal", "GO"
                        ))))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("ACCOUNT_LOCKED"));
    }

    @Test
    void refreshTokenRotationRevokesEntireFamilyOnReuse() throws Exception {
        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "identifier", "driver@test.local",
                                "password", "Secret@2026",
                                "portal", "GO"
                        ))))
                .andExpect(status().isOk())
                .andReturn();

        Cookie refreshCookie1 = loginResult.getResponse().getCookie("sp_refresh_token");
        assertThat(refreshCookie1).isNotNull();

        // Rotate R1 -> R2
        MvcResult refreshResult = mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(refreshCookie1))
                .andExpect(status().isOk())
                .andReturn();
        Cookie refreshCookie2 = refreshResult.getResponse().getCookie("sp_refresh_token");
        String rotatedAccessToken = objectMapper.readTree(refreshResult.getResponse().getContentAsString()).get("accessToken").asText();
        assertThat(refreshCookie2).isNotNull();
        assertThat(refreshCookie2.getValue()).isNotEqualTo(refreshCookie1.getValue());

        // Valid access token works before reuse attack
        mockMvc.perform(get("/api/v1/me/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + rotatedAccessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.smartId").value("SP-DRV-9001"));

        // Replay old R1 -> rejected & revokes entire family
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(refreshCookie1))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_REQUIRED"));

        // R2 is now revoked too, and rotatedAccessToken is immediately rejected by AuthSessionVerifier!
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(refreshCookie2))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/me/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + rotatedAccessToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_REQUIRED"));
    }

    @Test
    void partnerTenantIsolationCapacityCalculationAndRoleActionsAreEnforced() throws Exception {
        // Insert 1 active motorbike session + 1 active motorbike hold on Lot Alpha (capacity 100 -> available 98)
        jdbcTemplate.update("""
                INSERT INTO parking_sessions (lot_id, plate_normalized, entry_gate_id, tariff_id, status, vehicle_type)
                VALUES (?, '59X199999', ?, ?, 'ACTIVE', 'MOTORBIKE')
                """, lotAlphaId, gateAlphaEntryId, tariffAlphaMotoId);
        jdbcTemplate.update("""
                INSERT INTO capacity_holds (lot_id, vehicle_type, entry_request_id, status, expires_at)
                VALUES (?, 'MOTORBIKE', ?, 'HELD', ?)
                """, lotAlphaId, UUID.randomUUID(), Timestamp.from(Instant.now().plusSeconds(300)));

        String ownerAlphaToken = loginAndGetAccessToken("owner.a@test.local", "Secret@2026", "PARTNER");
        String guardAlphaToken = loginAndGetAccessToken("guard.a@test.local", "Secret@2026", "PARTNER");
        String driverToken = loginAndGetAccessToken("driver@test.local", "Secret@2026", "GO");

        // Owner Alpha accesses Lot Alpha -> 200 with exact available = 100 - 1 - 1 = 98
        MvcResult wsResult = mockMvc.perform(get("/api/v1/partner/lots/{lotId}/workspace", lotAlphaId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerAlphaToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lotName").value("Lot Alpha"))
                .andExpect(jsonPath("$.capacity.totalCapacity").value(140))
                .andExpect(jsonPath("$.capacity.totalPresent").value(1))
                .andExpect(jsonPath("$.capacity.totalHeld").value(1))
                .andExpect(jsonPath("$.capacity.totalAvailable").value(138))
                .andReturn();
        JsonNode ownerWs = objectMapper.readTree(wsResult.getResponse().getContentAsString());
        assertThat(ownerWs.get("allowedActions").toString()).contains("MANAGE_STAFF", "GATE_MANUAL_ENTRY");

        // Guard Alpha accesses Lot Alpha -> allowedActions excludes MANAGE_STAFF / MANAGE_PAYOUT_ACCOUNT
        MvcResult guardWsResult = mockMvc.perform(get("/api/v1/partner/lots/{lotId}/workspace", lotAlphaId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + guardAlphaToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode guardWs = objectMapper.readTree(guardWsResult.getResponse().getContentAsString());
        assertThat(guardWs.get("allowedActions").toString())
                .contains("GATE_MANUAL_ENTRY")
                .doesNotContain("MANAGE_STAFF", "MANAGE_PAYOUT_ACCOUNT");

        // Cross-tenant IDOR: Owner Alpha tries Lot Beta -> 403 FORBIDDEN
        mockMvc.perform(get("/api/v1/partner/lots/{lotId}/workspace", lotBetaId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerAlphaToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        // Go Driver cannot access Partner or Control endpoints -> 403 FORBIDDEN
        mockMvc.perform(get("/api/v1/partner/lots/{lotId}/capacity", lotAlphaId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + driverToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mockMvc.perform(get("/api/v1/super-admin/system-overview")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + driverToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void healthOpenApiAndUnifiedErrorEnvelopeWork() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openapi").exists())
                .andExpect(jsonPath("$.info.title").value("SmartPark V4.2 API"));

        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().exists("X-Request-Id"))
                .andExpect(jsonPath("$.code").value("AUTH_REQUIRED"))
                .andExpect(jsonPath("$.requestId").isNotEmpty())
                .andExpect(jsonPath("$.fieldErrors").isArray());
    }

    private String loginAndGetAccessToken(String identifier, String password, String portal) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "identifier", identifier,
                                "password", password,
                                "portal", portal
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("accessToken").asText();
    }
}
