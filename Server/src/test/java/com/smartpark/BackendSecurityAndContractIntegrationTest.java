package com.smartpark;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartpark.common.config.DevSeedRunner;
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
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Extended SRS V4.2 backend security, concurrency, RBAC/capability intersection,
 * capacity boundary, and database integrity checks (BE-01..BE-05, BE-12, BE-13).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BackendSecurityAndContractIntegrationTest {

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
    private UUID gateAlphaId;
    private UUID gateBetaId;
    private UUID tariffAlphaMotoId;
    private UUID adminId;
    private UUID supportId;
    private UUID accountantId;
    private UUID ownerAlphaId;
    private UUID managerAlphaId;
    private UUID driverId;
    private UUID suspendedDriverId;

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
    void setupFixtures() {
        jdbcTemplate.execute("""
                TRUNCATE TABLE
                  session_exceptions, capacity_holds, gate_passages, session_events, parking_sessions,
                  tariffs, gates, lot_capacities, lot_capabilities,
                  auth_sessions, user_roles, wallets, vehicles, lots, users
                RESTART IDENTITY CASCADE
                """);

        lotAlphaId = UUID.randomUUID();
        lotBetaId = UUID.randomUUID();
        gateAlphaId = UUID.randomUUID();
        gateBetaId = UUID.randomUUID();
        tariffAlphaMotoId = UUID.randomUUID();
        adminId = UUID.randomUUID();
        supportId = UUID.randomUUID();
        accountantId = UUID.randomUUID();
        ownerAlphaId = UUID.randomUUID();
        managerAlphaId = UUID.randomUUID();
        driverId = UUID.randomUUID();
        suspendedDriverId = UUID.randomUUID();

        String pwHash = passwordEncoder.encode("Secret@2026");
        String totpHash = passwordEncoder.encode("654321");

        jdbcTemplate.update("""
                INSERT INTO users (id, email, phone, smart_id, full_name, password_hash, status, phone_verified, two_fa_enabled, two_fa_secret_hash)
                VALUES
                  (?, 'admin@ext.local', '0931000001', 'SP-ADM-8001', 'Admin Ext', ?, 'ACTIVE', TRUE, TRUE, ?),
                  (?, 'support@ext.local', '0931000002', 'SP-SUP-8001', 'Support Ext', ?, 'ACTIVE', TRUE, TRUE, ?),
                  (?, 'accountant@ext.local', '0931000003', 'SP-ACC-8001', 'Accountant Ext', ?, 'ACTIVE', TRUE, TRUE, ?),
                  (?, 'owner@ext.local', '0931000004', 'SP-OWN-8001', 'Owner Ext', ?, 'ACTIVE', TRUE, FALSE, NULL),
                  (?, 'manager@ext.local', '0931000005', 'SP-MGR-8001', 'Manager Ext', ?, 'ACTIVE', TRUE, FALSE, NULL),
                  (?, 'driver@ext.local', '0931000006', 'SP-DRV-8001', 'Driver Ext', ?, 'ACTIVE', TRUE, FALSE, NULL),
                  (?, 'suspended@ext.local', '0931000007', 'SP-DRV-8002', 'Suspended Ext', ?, 'SUSPENDED', TRUE, FALSE, NULL)
                """,
                adminId, pwHash, totpHash,
                supportId, pwHash, totpHash,
                accountantId, pwHash, totpHash,
                ownerAlphaId, pwHash,
                managerAlphaId, pwHash,
                driverId, pwHash,
                suspendedDriverId, pwHash
        );

        jdbcTemplate.update("""
                INSERT INTO lots (id, name, address, latitude, longitude, status, lot_type, environment, operating_mode, ui_preset)
                VALUES
                  (?, 'Lot Alpha Ext', '10 Nguyen Hue', 10.774, 106.703, 'ACTIVE', 'COMMERCIAL', 'INDOOR', 'SEMI_AUTOMATED', 'STANDARD'),
                  (?, 'Lot Beta Ext', '20 Hai Ba Trung', 21.024, 105.851, 'ACTIVE', 'RESIDENTIAL', 'INDOOR', 'MANUAL', 'LITE')
                """,
                lotAlphaId, lotBetaId
        );

        jdbcTemplate.update("""
                INSERT INTO user_roles (user_id, lot_id, role, status) VALUES
                  (?, NULL, 'SYS_ADMIN', 'ACTIVE'),
                  (?, NULL, 'SYS_SUPPORT', 'ACTIVE'),
                  (?, NULL, 'SYS_ACCOUNTANT', 'ACTIVE'),
                  (?, ?, 'OWNER', 'ACTIVE'),
                  (?, ?, 'MANAGER', 'ACTIVE'),
                  (?, NULL, 'DRIVER', 'ACTIVE'),
                  (?, NULL, 'DRIVER', 'ACTIVE')
                """,
                adminId,
                supportId,
                accountantId,
                ownerAlphaId, lotAlphaId,
                managerAlphaId, lotAlphaId,
                driverId,
                suspendedDriverId
        );

        jdbcTemplate.update("""
                INSERT INTO lot_capacities (lot_id, vehicle_type, capacity, reservation_quota) VALUES
                  (?, 'MOTORBIKE', 100, 10),
                  (?, 'CAR', 40, 5)
                """,
                lotAlphaId, lotAlphaId
        );

        jdbcTemplate.update("""
                INSERT INTO lot_capabilities (lot_id, capability, enabled) VALUES
                  (?, 'MANUAL_ENTRY', TRUE),
                  (?, 'QR_SCAN', TRUE),
                  (?, 'CASH_PAYMENT', FALSE),
                  (?, 'RESIDENT_MANAGEMENT', TRUE)
                """,
                lotAlphaId, lotAlphaId, lotAlphaId, lotAlphaId
        );

        jdbcTemplate.update("""
                INSERT INTO gates (id, lot_id, code, direction, status) VALUES
                  (?, ?, 'G-A1', 'ENTRY', 'ACTIVE'),
                  (?, ?, 'G-B1', 'ENTRY', 'ACTIVE')
                """,
                gateAlphaId, lotAlphaId,
                gateBetaId, lotBetaId
        );

        jdbcTemplate.update("""
                INSERT INTO tariffs (id, lot_id, vehicle_type, version, status, free_minutes, lost_ticket_fee)
                VALUES (?, ?, 'MOTORBIKE', 1, 'PUBLISHED', 15, 50000)
                """,
                tariffAlphaMotoId, lotAlphaId
        );
    }

    @Test
    void noUserEnumerationOnMissingOrSuspendedAccounts() throws Exception {
        // Unknown identifier -> 401 INVALID_CREDENTIALS
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "identifier", "nobody@ext.local",
                                "password", "WrongPass@1",
                                "portal", "GO"
                        ))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));

        // Suspended account with WRONG password must STILL return 401 INVALID_CREDENTIALS (not 403)
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "identifier", "suspended@ext.local",
                                "password", "WrongPass@1",
                                "portal", "GO"
                        ))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));

        // Suspended account with CORRECT password returns 403 FORBIDDEN
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "identifier", "suspended@ext.local",
                                "password", "Secret@2026",
                                "portal", "GO"
                        ))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void controlWrongTotpCountsTowardFiveAttemptLockoutAndAudits() throws Exception {
        for (int i = 1; i <= 4; i++) {
            mockMvc.perform(post("/api/v1/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of(
                                    "identifier", "admin@ext.local",
                                    "password", "Secret@2026",
                                    "portal", "CONTROL",
                                    "totpCode", "000000"
                            ))))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("TWO_FA_REQUIRED"));
        }

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "identifier", "admin@ext.local",
                                "password", "Secret@2026",
                                "portal", "CONTROL",
                                "totpCode", "000000"
                        ))))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("ACCOUNT_LOCKED"));

        Integer failedAudits = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_logs WHERE actor_id = ? AND action = 'AUTH_LOGIN_FAILED'",
                Integer.class, adminId);
        assertThat(failedAudits).isEqualTo(5);
    }

    @Test
    void concurrentRefreshRaceAllowsOnlyOneWinnerAndRevokesFamily() throws Exception {
        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "identifier", "driver@ext.local",
                                "password", "Secret@2026",
                                "portal", "GO"
                        ))))
                .andExpect(status().isOk())
                .andReturn();

        Cookie refreshCookie = loginResult.getResponse().getCookie("sp_refresh_token");
        assertThat(refreshCookie).isNotNull();

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch go = new CountDownLatch(1);
        try {
            Callable<Integer> task = () -> {
                ready.countDown();
                go.await(5, TimeUnit.SECONDS);
                return mockMvc.perform(post("/api/v1/auth/refresh").cookie(refreshCookie))
                        .andReturn()
                        .getResponse()
                        .getStatus();
            };
            Future<Integer> f1 = pool.submit(task);
            Future<Integer> f2 = pool.submit(task);
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            go.countDown();

            List<Integer> statuses = List.of(f1.get(10, TimeUnit.SECONDS), f2.get(10, TimeUnit.SECONDS));
            assertThat(statuses).containsExactlyInAnyOrder(200, 401);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void suspendingUserInvalidatesJwtImmediatelyAndActuatorEnforcesAdminRole() throws Exception {
        String driverToken = loginAndGetToken("driver@ext.local", "Secret@2026", "GO", null);
        String ownerToken = loginAndGetToken("owner@ext.local", "Secret@2026", "PARTNER", null);
        String adminToken = loginAndGetToken("admin@ext.local", "Secret@2026", "CONTROL", "654321");

        mockMvc.perform(get("/api/v1/me/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + driverToken))
                .andExpect(status().isOk());

        // Suspend driver -> existing JWT must be rejected immediately
        jdbcTemplate.update("UPDATE users SET status = 'SUSPENDED' WHERE id = ?", driverId);
        mockMvc.perform(get("/api/v1/me/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + driverToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_REQUIRED"));

        // Malformed token -> 401 AUTH_REQUIRED
        mockMvc.perform(get("/api/v1/me/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer not.a.valid.jwt"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_REQUIRED"));

        // Actuator RBAC: /health public, /metrics SYS_ADMIN only
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mockMvc.perform(get("/actuator/metrics")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/actuator/metrics")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/actuator/metrics")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    @Test
    void partnerWorkspaceEnforcesRolesDisabledCapabilitiesCapacityAndControlRoles() throws Exception {
        // Sessions occupying capacity: ACTIVE, AWAITING_PAYMENT, PAID, EXCEPTION; non-occupying: COMPLETED, CANCELLED
        jdbcTemplate.update("""
                INSERT INTO parking_sessions (lot_id, plate_normalized, entry_gate_id, tariff_id, status, vehicle_type)
                VALUES
                  (?, '51A10001', ?, ?, 'AWAITING_PAYMENT', 'MOTORBIKE'),
                  (?, '51A10002', ?, ?, 'PAID', 'MOTORBIKE'),
                  (?, '51A10003', ?, ?, 'EXCEPTION', 'MOTORBIKE'),
                  (?, '51A10004', ?, ?, 'COMPLETED', 'MOTORBIKE'),
                  (?, '51A10005', ?, ?, 'CANCELLED', 'MOTORBIKE')
                """,
                lotAlphaId, gateAlphaId, tariffAlphaMotoId,
                lotAlphaId, gateAlphaId, tariffAlphaMotoId,
                lotAlphaId, gateAlphaId, tariffAlphaMotoId,
                lotAlphaId, gateAlphaId, tariffAlphaMotoId,
                lotAlphaId, gateAlphaId, tariffAlphaMotoId
        );

        // 1 active hold + 1 expired hold -> only active hold counts
        jdbcTemplate.update("""
                INSERT INTO capacity_holds (lot_id, vehicle_type, entry_request_id, status, expires_at)
                VALUES
                  (?, 'MOTORBIKE', ?, 'HELD', ?),
                  (?, 'MOTORBIKE', ?, 'HELD', ?)
                """,
                lotAlphaId, UUID.randomUUID(), Timestamp.from(Instant.now().plusSeconds(120)),
                lotAlphaId, UUID.randomUUID(), Timestamp.from(Instant.now().minusSeconds(10))
        );

        String ownerToken = loginAndGetToken("owner@ext.local", "Secret@2026", "PARTNER", null);
        String managerToken = loginAndGetToken("manager@ext.local", "Secret@2026", "PARTNER", null);
        String supportToken = loginAndGetToken("support@ext.local", "Secret@2026", "CONTROL", "654321");
        String accountantToken = loginAndGetToken("accountant@ext.local", "Secret@2026", "CONTROL", "654321");

        // Owner workspace: present=3, held=1, available=136; CASH_PAYMENT disabled -> no COLLECT_CASH_PAYMENT
        MvcResult ownerRes = mockMvc.perform(get("/api/v1/partner/lots/{lotId}/workspace", lotAlphaId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.capacity.totalCapacity").value(140))
                .andExpect(jsonPath("$.capacity.totalPresent").value(3))
                .andExpect(jsonPath("$.capacity.totalHeld").value(1))
                .andExpect(jsonPath("$.capacity.totalAvailable").value(136))
                .andReturn();
        JsonNode ownerJson = objectMapper.readTree(ownerRes.getResponse().getContentAsString());
        assertThat(ownerJson.get("allowedActions").toString())
                .contains("MANAGE_STAFF", "MANAGE_PAYOUT_ACCOUNT", "MANAGE_RESIDENTS")
                .doesNotContain("COLLECT_CASH_PAYMENT");

        // Manager workspace: has MANAGE_RESIDENTS/MANAGE_CAPACITY/MANAGE_TARIFFS, excludes MANAGE_STAFF/MANAGE_PAYOUT_ACCOUNT
        MvcResult mgrRes = mockMvc.perform(get("/api/v1/partner/lots/{lotId}/workspace", lotAlphaId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode mgrJson = objectMapper.readTree(mgrRes.getResponse().getContentAsString());
        assertThat(mgrJson.get("allowedActions").toString())
                .contains("MANAGE_RESIDENTS", "MANAGE_CAPACITY", "MANAGE_TARIFFS", "GATE_MANUAL_ENTRY")
                .doesNotContain("MANAGE_STAFF", "MANAGE_LOT_CONFIG", "MANAGE_PAYOUT_ACCOUNT", "COLLECT_CASH_PAYMENT");

        // Non-existent lotId -> 403 FORBIDDEN (does not leak existence)
        mockMvc.perform(get("/api/v1/partner/lots/{lotId}/workspace", UUID.randomUUID())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        // Control support & accountant can access system-overview
        mockMvc.perform(get("/api/v1/super-admin/system-overview")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supportToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeParkingSessions").value(3));

        mockMvc.perform(get("/api/v1/super-admin/system-overview")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken))
                .andExpect(status().isOk());
    }

    @Test
    void extraDbConstraintsAndDevSeedIdempotencyAreEnforced() throws Exception {
        // Cross-lot gate_id on gate_passages & session_exceptions must fail composite FK
        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO gate_passages (lot_id, gate_id, event_key, direction, status, plate_normalized, vehicle_type)
                VALUES (?, ?, 'evt-cross-lot-1', 'ENTRY', 'PREPARED', '51F99999', 'MOTORBIKE')
                """, lotAlphaId, gateBetaId))
                .isInstanceOf(DataIntegrityViolationException.class);

        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO session_exceptions (lot_id, gate_id, reason_code)
                VALUES (?, ?, 'MISMATCH')
                """, lotAlphaId, gateBetaId))
                .isInstanceOf(DataIntegrityViolationException.class);

        // Partial unique index on parking_sessions blocks duplicate even when first is PAID
        jdbcTemplate.update("""
                INSERT INTO parking_sessions (lot_id, plate_normalized, entry_gate_id, tariff_id, status, vehicle_type)
                VALUES (?, '59B77777', ?, ?, 'PAID', 'MOTORBIKE')
                """, lotAlphaId, gateAlphaId, tariffAlphaMotoId);
        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO parking_sessions (lot_id, plate_normalized, entry_gate_id, tariff_id, status, vehicle_type)
                VALUES (?, '59B77777', ?, ?, 'ACTIVE', 'MOTORBIKE')
                """, lotAlphaId, gateAlphaId, tariffAlphaMotoId))
                .isInstanceOf(DataIntegrityViolationException.class);

        // Partial unique index on capacity_holds entry_request_id
        UUID reqId = UUID.randomUUID();
        jdbcTemplate.update("""
                INSERT INTO capacity_holds (lot_id, vehicle_type, entry_request_id, status, expires_at)
                VALUES (?, 'MOTORBIKE', ?, 'HELD', ?)
                """, lotAlphaId, reqId, Timestamp.from(Instant.now().plusSeconds(120)));
        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO capacity_holds (lot_id, vehicle_type, entry_request_id, status, expires_at)
                VALUES (?, 'MOTORBIKE', ?, 'HELD', ?)
                """, lotAlphaId, reqId, Timestamp.from(Instant.now().plusSeconds(120))))
                .isInstanceOf(DataIntegrityViolationException.class);

        // DevSeedRunner idempotency on clean DB
        jdbcTemplate.execute("""
                TRUNCATE TABLE
                  session_exceptions, capacity_holds, gate_passages, session_events, parking_sessions,
                  tariffs, gates, lot_capacities, lot_capabilities,
                  auth_sessions, user_roles, wallets, vehicles, lots, users
                RESTART IDENTITY CASCADE
                """);
        DevSeedRunner seedRunner = new DevSeedRunner(jdbcTemplate, passwordEncoder);
        seedRunner.run(null);
        seedRunner.run(null);
        Integer seededUsers = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM users", Integer.class);
        Integer seededLots = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM lots", Integer.class);
        assertThat(seededUsers).isEqualTo(14);
        assertThat(seededLots).isEqualTo(6);
    }

    private String loginAndGetToken(String identifier, String password, String portal, String totpCode) throws Exception {
        Map<String, Object> body = totpCode == null
                ? Map.of("identifier", identifier, "password", password, "portal", portal)
                : Map.of("identifier", identifier, "password", password, "portal", portal, "totpCode", totpCode);
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("accessToken").asText();
    }
}
