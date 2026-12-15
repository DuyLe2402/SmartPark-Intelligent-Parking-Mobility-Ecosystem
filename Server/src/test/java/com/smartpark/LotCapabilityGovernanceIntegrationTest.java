package com.smartpark;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Real PostgreSQL + Spring Boot integration tests for V31-01 (S49/A42/BE-04/IT41-02):
 * - Partner & Control lot capability configuration APIs
 * - ETag / If-Match optimistic concurrency control
 * - RBAC & multi-tenant lot_id isolation
 * - Append-only audit_logs recording with before/after & mandatory reason
 * - Non-destructive capability toggles preserving active parking sessions
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class LotCapabilityGovernanceIntegrationTest {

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
    private UUID sysAdminId;
    private UUID sysSupportId;
    private UUID sysAccountantId;
    private UUID ownerAlphaId;
    private UUID managerAlphaId;
    private UUID guardAlphaId;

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
    void seedFixtures() {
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
        sysAdminId = UUID.randomUUID();
        sysSupportId = UUID.randomUUID();
        sysAccountantId = UUID.randomUUID();
        ownerAlphaId = UUID.randomUUID();
        managerAlphaId = UUID.randomUUID();
        guardAlphaId = UUID.randomUUID();

        String pwHash = passwordEncoder.encode("Secret@2026");
        String totpHash = passwordEncoder.encode("654321");

        jdbcTemplate.update("""
                INSERT INTO users (id, email, phone, smart_id, full_name, password_hash, status, phone_verified, two_fa_enabled, two_fa_secret_hash)
                VALUES
                  (?, 'admin@test.local', '0921000001', 'SP-ADM-8001', 'Sys Admin', ?, 'ACTIVE', TRUE, TRUE, ?),
                  (?, 'support@test.local', '0921000002', 'SP-SUP-8001', 'Sys Support', ?, 'ACTIVE', TRUE, TRUE, ?),
                  (?, 'accountant@test.local', '0921000003', 'SP-ACC-8001', 'Sys Accountant', ?, 'ACTIVE', TRUE, TRUE, ?),
                  (?, 'owner.a@test.local', '0921000004', 'SP-OWN-8001', 'Owner Alpha', ?, 'ACTIVE', TRUE, FALSE, NULL),
                  (?, 'manager.a@test.local', '0921000005', 'SP-MGR-8001', 'Manager Alpha', ?, 'ACTIVE', TRUE, FALSE, NULL),
                  (?, 'guard.a@test.local', '0921000006', 'SP-GRD-8001', 'Guard Alpha', ?, 'ACTIVE', TRUE, FALSE, NULL)
                """,
                sysAdminId, pwHash, totpHash,
                sysSupportId, pwHash, totpHash,
                sysAccountantId, pwHash, totpHash,
                ownerAlphaId, pwHash,
                managerAlphaId, pwHash,
                guardAlphaId, pwHash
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
                  (?, NULL, 'SYS_SUPPORT', 'ACTIVE'),
                  (?, NULL, 'SYS_ACCOUNTANT', 'ACTIVE'),
                  (?, ?, 'OWNER', 'ACTIVE'),
                  (?, ?, 'MANAGER', 'ACTIVE'),
                  (?, ?, 'GUARD', 'ACTIVE')
                """,
                sysAdminId,
                sysSupportId,
                sysAccountantId,
                ownerAlphaId, lotAlphaId,
                managerAlphaId, lotAlphaId,
                guardAlphaId, lotAlphaId
        );

        jdbcTemplate.update("""
                INSERT INTO lot_capabilities (lot_id, capability, enabled) VALUES
                  (?, 'MANUAL_ENTRY', TRUE),
                  (?, 'QR_SCAN', TRUE),
                  (?, 'CASH_PAYMENT', TRUE),
                  (?, 'RESIDENT_MANAGEMENT', FALSE)
                """,
                lotAlphaId, lotAlphaId, lotAlphaId, lotAlphaId
        );

        jdbcTemplate.update(
                "INSERT INTO gates (id, lot_id, code, direction, status) VALUES (?, ?, 'GATE-A1', 'ENTRY', 'ACTIVE')",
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
    void partnerOwnerUpdatesCapabilitiesWithIfMatchAuditAndWorkspaceSyncWithoutBreakingActiveSessions() throws Exception {
        // Seed an active parking session inside Lot Alpha before toggling capabilities off
        UUID activeSessionId = UUID.randomUUID();
        jdbcTemplate.update("""
                INSERT INTO parking_sessions (id, lot_id, plate_normalized, entry_gate_id, tariff_id, status, vehicle_type)
                VALUES (?, ?, '59X112345', ?, ?, 'ACTIVE', 'MOTORBIKE')
                """,
                activeSessionId, lotAlphaId, gateAlphaEntryId, tariffAlphaMotoId
        );

        String ownerToken = login("PARTNER", "owner.a@test.local", "Secret@2026", null);

        // 1. GET capabilities returns ETag "0" and all 13 canonical items
        MvcResult getResult = mockMvc.perform(get("/api/v1/partner/lots/{lotId}/capabilities", lotAlphaId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"0\""))
                .andExpect(jsonPath("$.configVersion").value(0))
                .andExpect(jsonPath("$.capabilities.length()").value(13))
                .andReturn();

        String etag = getResult.getResponse().getHeader(HttpHeaders.ETAG);
        assertThat(etag).isEqualTo("\"0\"");

        // 2. PATCH with valid If-Match updates operatingMode, uiPreset, disables MANUAL_ENTRY & CASH_PAYMENT, enables RESERVATION
        Map<String, Object> patchPayload = Map.of(
                "operatingMode", "MANUAL",
                "uiPreset", "LITE",
                "capabilities", Map.of(
                        "MANUAL_ENTRY", false,
                        "CASH_PAYMENT", false,
                        "RESERVATION", true
                ),
                "reason", "Chuyển chế độ bảo trì cuối tuần và bật đặt chỗ"
        );

        mockMvc.perform(patch("/api/v1/partner/lots/{lotId}/capabilities", lotAlphaId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .header(HttpHeaders.IF_MATCH, etag)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(patchPayload)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"1\""))
                .andExpect(jsonPath("$.configVersion").value(1))
                .andExpect(jsonPath("$.operatingMode").value("MANUAL"))
                .andExpect(jsonPath("$.uiPreset").value("LITE"));

        // 3. Stale If-Match "0" must fail with 409 VERSION_CONFLICT
        mockMvc.perform(patch("/api/v1/partner/lots/{lotId}/capabilities", lotAlphaId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .header(HttpHeaders.IF_MATCH, "\"0\"")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(patchPayload)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("VERSION_CONFLICT"));

        // 4. Missing If-Match must fail with 409 VERSION_CONFLICT
        mockMvc.perform(patch("/api/v1/partner/lots/{lotId}/capabilities", lotAlphaId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(patchPayload)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("VERSION_CONFLICT"));

        // 5. Workspace immediately reflects updated capabilities & server-computed allowedActions
        MvcResult wsResult = mockMvc.perform(get("/api/v1/partner/lots/{lotId}/workspace", lotAlphaId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.configVersion").value(1))
                .andExpect(jsonPath("$.operatingMode").value("MANUAL"))
                .andExpect(jsonPath("$.uiPreset").value("LITE"))
                .andReturn();
        JsonNode wsJson = objectMapper.readTree(wsResult.getResponse().getContentAsString());
        assertThat(wsJson.get("enabledCapabilities").toString()).contains("RESERVATION").contains("QR_SCAN");
        assertThat(wsJson.get("enabledCapabilities").toString()).doesNotContain("MANUAL_ENTRY").doesNotContain("CASH_PAYMENT");
        assertThat(wsJson.get("allowedActions").toString()).doesNotContain("GATE_MANUAL_ENTRY").doesNotContain("COLLECT_CASH_PAYMENT");

        // 6. Audit log recorded with actor, lot, reason, before & after JSONB
        Integer auditCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_logs WHERE action = 'LOT_CAPABILITIES_UPDATED' AND entity_id = ? AND actor_id = ?",
                Integer.class,
                lotAlphaId,
                ownerAlphaId
        );
        assertThat(auditCount).isEqualTo(1);

        // 7. Existing active parking session inside the lot remains completely intact (non-destructive toggle)
        String sessionStatus = jdbcTemplate.queryForObject(
                "SELECT status FROM parking_sessions WHERE id = ?",
                String.class,
                activeSessionId
        );
        assertThat(sessionStatus).isEqualTo("ACTIVE");
    }

    @Test
    void rbacTenantIsolationAndValidationAreStrictlyEnforced() throws Exception {
        String ownerToken = login("PARTNER", "owner.a@test.local", "Secret@2026", null);
        String managerToken = login("PARTNER", "manager.a@test.local", "Secret@2026", null);
        String guardToken = login("PARTNER", "guard.a@test.local", "Secret@2026", null);
        String adminToken = login("CONTROL", "admin@test.local", "Secret@2026", "654321");
        String supportToken = login("CONTROL", "support@test.local", "Secret@2026", "654321");
        String accountantToken = login("CONTROL", "accountant@test.local", "Secret@2026", "654321");

        Map<String, Object> toggleBody = Map.of(
                "capabilities", Map.of("MONTHLY_PASS", true),
                "reason", "Bật tính năng vé tháng cho khách quen"
        );

        // IT41-02: GUARD cannot view or modify lot capabilities -> 403
        mockMvc.perform(get("/api/v1/partner/lots/{lotId}/capabilities", lotAlphaId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + guardToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mockMvc.perform(patch("/api/v1/partner/lots/{lotId}/capabilities", lotAlphaId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + guardToken)
                        .header(HttpHeaders.IF_MATCH, "\"0\"")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(toggleBody)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        // MANAGER can read capabilities (200) but cannot mutate (403)
        mockMvc.perform(get("/api/v1/partner/lots/{lotId}/capabilities", lotAlphaId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"0\""));
        mockMvc.perform(patch("/api/v1/partner/lots/{lotId}/capabilities", lotAlphaId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + managerToken)
                        .header(HttpHeaders.IF_MATCH, "\"0\"")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(toggleBody)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        // Cross-lot isolation: Owner Alpha cannot read or modify Lot Beta -> 403
        mockMvc.perform(get("/api/v1/partner/lots/{lotId}/capabilities", lotBetaId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        // Partner OWNER cannot change lotType -> 403
        Map<String, Object> illegalLotType = Map.of(
                "lotType", "PUBLIC",
                "reason", "Thử tự đổi loại hình bãi không qua quản trị"
        );
        mockMvc.perform(patch("/api/v1/partner/lots/{lotId}/capabilities", lotAlphaId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .header(HttpHeaders.IF_MATCH, "\"0\"")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(illegalLotType)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        // Control SYS_ACCOUNTANT cannot read or modify S49 -> 403
        mockMvc.perform(get("/api/v1/super-admin/lots/{lotId}/capabilities", lotAlphaId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        // Control SYS_SUPPORT can inspect S49 (200) but cannot mutate (403)
        mockMvc.perform(get("/api/v1/super-admin/lots/{lotId}/capabilities", lotAlphaId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supportToken))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"0\""));
        mockMvc.perform(patch("/api/v1/super-admin/lots/{lotId}/capabilities", lotAlphaId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supportToken)
                        .header(HttpHeaders.IF_MATCH, "\"0\"")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(toggleBody)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        // Validation: invalid capability -> 422, blank reason -> 422
        mockMvc.perform(patch("/api/v1/super-admin/lots/{lotId}/capabilities", lotAlphaId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .header(HttpHeaders.IF_MATCH, "\"0\"")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "capabilities", Map.of("UNKNOWN_CAP", true),
                                "reason", "Kiểm thử khả năng không hợp lệ"
                        ))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        mockMvc.perform(patch("/api/v1/super-admin/lots/{lotId}/capabilities", lotAlphaId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .header(HttpHeaders.IF_MATCH, "\"0\"")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "capabilities", Map.of("ALPR", true),
                                "reason", "   "
                        ))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        // Control SYS_ADMIN updates lotType + operatingMode + capabilities -> 200 + ETag "1" + audit log
        Map<String, Object> adminUpdate = Map.of(
                "lotType", "OFFICE",
                "operatingMode", "AUTOMATED",
                "uiPreset", "ADVANCED",
                "capabilities", Map.of("ALPR", true, "AUTO_BARRIER", true, "MULTI_GATE", true),
                "reason", "Phê duyệt nâng cấp bãi văn phòng tự động có ALPR"
        );
        mockMvc.perform(patch("/api/v1/super-admin/lots/{lotId}/capabilities", lotAlphaId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .header(HttpHeaders.IF_MATCH, "\"0\"")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(adminUpdate)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"1\""))
                .andExpect(jsonPath("$.lotType").value("OFFICE"))
                .andExpect(jsonPath("$.operatingMode").value("AUTOMATED"))
                .andExpect(jsonPath("$.uiPreset").value("ADVANCED"))
                .andExpect(jsonPath("$.configVersion").value(1));

        Integer adminAuditCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_logs WHERE action = 'PLATFORM_LOT_CAPABILITIES_UPDATED' AND entity_id = ? AND actor_id = ?",
                Integer.class,
                lotAlphaId,
                sysAdminId
        );
        assertThat(adminAuditCount).isEqualTo(1);
    }

    private String login(String portal, String identifier, String password, String totpCode) throws Exception {
        Map<String, Object> body = totpCode == null
                ? Map.of("portal", portal, "identifier", identifier, "password", password, "deviceLabel", "JUnit")
                : Map.of("portal", portal, "identifier", identifier, "password", password, "totpCode", totpCode, "deviceLabel", "JUnit");
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("accessToken").asText();
    }
}
