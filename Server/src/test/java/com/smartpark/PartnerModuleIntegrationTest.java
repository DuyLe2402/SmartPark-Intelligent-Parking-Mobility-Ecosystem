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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Real PostgreSQL 14 integration tests for hardened Partner domain modules:
 * - Assisted wallet top-up ledger integrity + Idempotency-Key replay guard
 * - Partner staff random password (no hardcode) + must_change_password + session revocation on suspend
 * - Partner device telemetry truthfulness (no fabricated latency) + cross-lot tenant isolation
 * - Partner support tickets visible in Control Dispute Center
 * - Partner parking entry lot-status guard + per-vehicle-type capacity lock + 2-step exit
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PartnerModuleIntegrationTest {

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
    private UUID lotPendingId;
    private UUID deviceAlphaId;
    private UUID driverId;
    private UUID driverWalletId;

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
    static void registerProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> embeddedPostgres.getJdbcUrl("postgres", "postgres"));
        registry.add("spring.datasource.username", () -> "postgres");
        registry.add("spring.datasource.password", () -> "postgres");
        registry.add("smartpark.seed.enabled", () -> "false");
    }

    @BeforeEach
    void seedFixture() {
        jdbcTemplate.execute("""
                TRUNCATE TABLE
                  smartpass_qr_tokens, ticket_messages, support_tickets, operation_incidents, devices,
                  wallet_transactions, payments, topup_orders, shifts,
                  resident_billing_items, monthly_passes, resident_vehicle_links,
                  resident_unit_memberships, resident_profiles, residential_units,
                  pass_plans, parking_sessions, vehicles, tariffs, gates, lot_capacities,
                  lot_capabilities, settlements, wallets, auth_sessions, user_roles,
                  lots, users
                RESTART IDENTITY CASCADE
                """);

        String pwHash = passwordEncoder.encode("PartnerPass@2026");
        String totpHash = passwordEncoder.encode("123456");

        UUID adminId = UUID.randomUUID();
        UUID ownerAlphaId = UUID.randomUUID();
        UUID guardAlphaId = UUID.randomUUID();
        UUID ownerBetaId = UUID.randomUUID();
        driverId = UUID.randomUUID();

        lotAlphaId = UUID.randomUUID();
        lotBetaId = UUID.randomUUID();
        lotPendingId = UUID.randomUUID();

        jdbcTemplate.update("""
                INSERT INTO users (id, email, phone, smart_id, full_name, password_hash, status, phone_verified, two_fa_enabled, two_fa_secret_hash)
                VALUES
                  (?, 'admin.p@smartpark.local', '0901000001', 'SP-ADM-P1', 'Admin Control', ?, 'ACTIVE', TRUE, TRUE, ?),
                  (?, 'owner.a@smartpark.local', '0901000002', 'SP-OWN-A1', 'Chủ Bãi Alpha', ?, 'ACTIVE', TRUE, FALSE, NULL),
                  (?, 'guard.a@smartpark.local', '0901000003', 'SP-GRD-A1', 'Bảo Vệ Alpha', ?, 'ACTIVE', TRUE, FALSE, NULL),
                  (?, 'owner.b@smartpark.local', '0901000004', 'SP-OWN-B1', 'Chủ Bãi Beta', ?, 'ACTIVE', TRUE, FALSE, NULL),
                  (?, 'driver.p@smartpark.local', '0901000005', 'SP-DRV-P1', 'Tài Xế Kiểm Thử', ?, 'ACTIVE', TRUE, FALSE, NULL)
                """,
                adminId, pwHash, totpHash,
                ownerAlphaId, pwHash,
                guardAlphaId, pwHash,
                ownerBetaId, pwHash,
                driverId, pwHash
        );

        jdbcTemplate.update("""
                INSERT INTO lots (id, name, address, latitude, longitude, status, lot_type, environment, operating_mode, ui_preset, config_version)
                VALUES
                  (?, 'Bãi Alpha Test', '100 Cầu Giấy', 21.036900, 105.782400, 'ACTIVE', 'COMMERCIAL', 'INDOOR', 'AUTOMATED', 'STANDARD', 1),
                  (?, 'Bãi Beta Test', '200 Thanh Xuân', 20.995100, 105.812400, 'ACTIVE', 'MINI_APARTMENT', 'INDOOR', 'MANUAL', 'LITE', 1),
                  (?, 'Bãi Chờ Duyệt', '300 Hà Đông', 20.971200, 105.778500, 'PENDING', 'HOUSEHOLD', 'OUTDOOR', 'MANUAL', 'LITE', 1)
                """, lotAlphaId, lotBetaId, lotPendingId);

        jdbcTemplate.update("""
                INSERT INTO user_roles (user_id, lot_id, role, status)
                VALUES
                  (?, NULL, 'SYS_ADMIN', 'ACTIVE'),
                  (?, ?, 'OWNER', 'ACTIVE'),
                  (?, ?, 'OWNER', 'ACTIVE'),
                  (?, ?, 'GUARD', 'ACTIVE'),
                  (?, ?, 'OWNER', 'ACTIVE'),
                  (?, NULL, 'DRIVER', 'ACTIVE')
                """,
                adminId,
                ownerAlphaId, lotAlphaId,
                ownerAlphaId, lotPendingId,
                guardAlphaId, lotAlphaId,
                ownerBetaId, lotBetaId,
                driverId
        );

        jdbcTemplate.update("""
                INSERT INTO lot_capacities (lot_id, vehicle_type, capacity, reservation_quota)
                VALUES (?, 'CAR', 1, 0), (?, 'MOTORBIKE', 50, 5), (?, 'CAR', 10, 0)
                """, lotAlphaId, lotAlphaId, lotPendingId);

        UUID gateInId = UUID.randomUUID();
        UUID gateOutId = UUID.randomUUID();
        jdbcTemplate.update("""
                INSERT INTO gates (id, lot_id, code, direction, status)
                VALUES (?, ?, 'IN-01', 'ENTRY', 'ACTIVE'), (?, ?, 'OUT-01', 'EXIT', 'ACTIVE')
                """, gateInId, lotAlphaId, gateOutId, lotAlphaId);

        jdbcTemplate.update("""
                INSERT INTO tariffs (lot_id, vehicle_type, version, status)
                VALUES (?, 'CAR', 1, 'PUBLISHED'),
                       (?, 'MOTORBIKE', 1, 'PUBLISHED')
                """, lotAlphaId, lotAlphaId);

        deviceAlphaId = UUID.randomUUID();
        jdbcTemplate.update("""
                INSERT INTO devices (id, lot_id, gate_id, name, connection_type, api_key_hash, status, telemetry_mode)
                VALUES (?, ?, ?, 'Camera ALPR Cổng Vào', 'RTSP', 'hash-cam-alpha-01', 'ACTIVE', 'NO_HARDWARE_TELEMETRY')
                """, deviceAlphaId, lotAlphaId, gateInId);

        driverWalletId = UUID.randomUUID();
        jdbcTemplate.update("""
                INSERT INTO wallets (id, user_id, main_balance, bonus_balance, credit_enabled, credit_limit, credit_used, credit_status)
                VALUES (?, ?, 100000, 0, FALSE, 0, 0, 'INACTIVE')
                """, driverWalletId, driverId);
    }

    @Test
    void assistedTopupUpdatesWalletLedgerOnceAndIsIdempotent() throws Exception {
        String ownerToken = login("owner.a@smartpark.local", "PARTNER", null);

        // First call credits +150,000 VND
        mockMvc.perform(post("/api/v1/partner/lots/{lotId}/finance/assisted-topup", lotAlphaId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .header("Idempotency-Key", "TOPUP-IT-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "recipientSmartId", "SP-DRV-P1",
                                "amount", 150000,
                                "note", "Nạp hộ tiền mặt ca sáng"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.newMainBalance").value(250000))
                .andExpect(jsonPath("$.idempotentReplay").value(false));

        // Replay with exact same Idempotency-Key must NOT double credit
        mockMvc.perform(post("/api/v1/partner/lots/{lotId}/finance/assisted-topup", lotAlphaId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .header("Idempotency-Key", "TOPUP-IT-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "recipientSmartId", "SP-DRV-P1",
                                "amount", 150000
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.newMainBalance").value(250000))
                .andExpect(jsonPath("$.idempotentReplay").value(true));

        Long balance = jdbcTemplate.queryForObject("SELECT main_balance FROM wallets WHERE id = ?", Long.class, driverWalletId);
        Integer ledgerCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM wallet_transactions WHERE wallet_id = ?", Integer.class, driverWalletId);
        assertThat(balance).isEqualTo(250000L);
        assertThat(ledgerCount).isEqualTo(1);

        // Finance overview reflects real DB cash collected
        mockMvc.perform(get("/api/v1/partner/lots/{lotId}/finance", lotAlphaId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assistedTopupCashVnd").value(150000))
                .andExpect(jsonPath("$.recentAssistedTopups.length()").value(1));
    }

    @Test
    void partnerStaffUsesRandomPasswordAndRevokesSessionOnSuspend() throws Exception {
        String ownerToken = login("owner.a@smartpark.local", "PARTNER", null);

        MvcResult created = mockMvc.perform(post("/api/v1/partner/lots/{lotId}/staff", lotAlphaId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Nhân Viên Mới",
                                "email", "new.guard@smartpark.local",
                                "phone", "0911223344",
                                "role", "GUARD"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mustChangePassword").value(true))
                .andReturn();

        JsonNode staffNode = objectMapper.readTree(created.getResponse().getContentAsString());
        UUID newUserId = UUID.fromString(staffNode.get("userId").asText());
        String storedHash = jdbcTemplate.queryForObject("SELECT password_hash FROM users WHERE id = ?", String.class, newUserId);
        assertThat(passwordEncoder.matches("SmartPark@2026", storedHash)).isFalse();

        // Suspend existing guard and verify active session is revoked
        String guardToken = login("guard.a@smartpark.local", "PARTNER", null);
        UUID guardGrantId = jdbcTemplate.queryForObject(
                "SELECT ur.id FROM user_roles ur JOIN users u ON u.id = ur.user_id WHERE u.email = 'guard.a@smartpark.local' AND ur.lot_id = ?",
                UUID.class, lotAlphaId
        );

        mockMvc.perform(patch("/api/v1/partner/lots/{lotId}/staff/{grantId}", lotAlphaId, guardGrantId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"SUSPENDED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUSPENDED"));

        mockMvc.perform(get("/api/v1/partner/lots/{lotId}/workspace", lotAlphaId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + guardToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void partnerDevicesTruthfulnessTenantIsolationAndCrossPortalSupport() throws Exception {
        String ownerAlphaToken = login("owner.a@smartpark.local", "PARTNER", null);
        String adminToken = login("admin.p@smartpark.local", "CONTROL", "123456");

        // Truthful device monitoring (no fabricated latency)
        mockMvc.perform(get("/api/v1/partner/lots/{lotId}/devices", lotAlphaId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerAlphaToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasLiveHardwareTelemetry").value(false))
                .andExpect(jsonPath("$.devices[0].latencyMs").doesNotExist())
                .andExpect(jsonPath("$.devices[0].telemetryMode").value("NO_HARDWARE_TELEMETRY"));

        // PING queues pendingCommand only
        mockMvc.perform(post("/api/v1/partner/lots/{lotId}/devices/{deviceId}/action", lotAlphaId, deviceAlphaId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerAlphaToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"PING\",\"reason\":\"Kiểm tra kết nối cổng vào\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pendingCommand").value("PING_REQUESTED"));

        // Cross-lot tenant isolation strictly blocks lotBetaId
        mockMvc.perform(get("/api/v1/partner/lots/{lotId}/finance", lotBetaId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerAlphaToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/partner/lots/{lotId}/devices", lotBetaId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerAlphaToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/partner/lots/{lotId}/support", lotBetaId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerAlphaToken))
                .andExpect(status().isForbidden());

        // Partner support ticket persists to DB and appears immediately in Control Disputes
        mockMvc.perform(post("/api/v1/partner/lots/{lotId}/support", lotAlphaId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerAlphaToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "subject", "Hỗ trợ kiểm tra đối soát kỳ tháng 12",
                                "message", "Nhờ kế toán kiểm tra lại khoản đối soát bãi Alpha"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OPEN"));

        mockMvc.perform(get("/api/v1/super-admin/disputes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].subject").value("Hỗ trợ kiểm tra đối soát kỳ tháng 12"));
    }

    @Test
    void partnerParkingEnforcesActiveLotPerVehicleTypeCapacityAndTwoStepExit() throws Exception {
        String ownerAlphaToken = login("owner.a@smartpark.local", "PARTNER", null);

        // Pending lot cannot admit vehicles
        mockMvc.perform(post("/api/v1/partner/lots/{lotId}/sessions/entry", lotPendingId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerAlphaToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"plate\":\"30K-111.22\",\"vehicleType\":\"CAR\"}"))
                .andExpect(status().isForbidden());

        // Lot Alpha has CAR capacity = 1: first car enters OK (guest ticket QR issued)
        MvcResult firstCar = mockMvc.perform(post("/api/v1/partner/lots/{lotId}/sessions/entry", lotAlphaId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerAlphaToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"plate\":\"30K-111.22\",\"vehicleType\":\"CAR\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.ticketQrCode").isNotEmpty())
                .andReturn();
        JsonNode carSession = objectMapper.readTree(firstCar.getResponse().getContentAsString());
        String sessionId = carSession.get("id").asText();
        String ticketQrCode = carSession.get("ticketQrCode").asText();

        // Second car rejected because CAR capacity is full (even though MOTORBIKE has 50 free slots!)
        mockMvc.perform(post("/api/v1/partner/lots/{lotId}/sessions/entry", lotAlphaId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerAlphaToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"plate\":\"30K-333.44\",\"vehicleType\":\"CAR\"}"))
                .andExpect(status().isConflict());

        // Pay without exitPlate or with mismatched plate rejected (422)
        mockMvc.perform(post("/api/v1/partner/lots/{lotId}/sessions/{sessionId}/pay", lotAlphaId, sessionId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerAlphaToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"exitPlate\":\"30K-999.99\",\"qrToken\":\"" + ticketQrCode + "\"}"))
                .andExpect(status().isUnprocessableEntity());

        // Pay without QR token rejected (422)
        mockMvc.perform(post("/api/v1/partner/lots/{lotId}/sessions/{sessionId}/pay", lotAlphaId, sessionId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerAlphaToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"exitPlate\":\"30K-111.22\"}"))
                .andExpect(status().isUnprocessableEntity());

        // Exit before payment blocked (422 PAYMENT_REQUIRED)
        mockMvc.perform(post("/api/v1/partner/lots/{lotId}/sessions/{sessionId}/exit", lotAlphaId, sessionId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerAlphaToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"exitPlate\":\"30K-111.22\",\"qrToken\":\"" + ticketQrCode + "\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("PAYMENT_REQUIRED"));

        // Step 1 pay with matching plate + guest ticket QR -> PAID
        mockMvc.perform(post("/api/v1/partner/lots/{lotId}/sessions/{sessionId}/pay", lotAlphaId, sessionId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerAlphaToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"exitPlate\":\"30K-111.22\",\"qrToken\":\"" + ticketQrCode + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"))
                .andExpect(jsonPath("$.exitQrVerified").value(true));

        // Step 2 exit with matching plate -> COMPLETED
        mockMvc.perform(post("/api/v1/partner/lots/{lotId}/sessions/{sessionId}/exit", lotAlphaId, sessionId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerAlphaToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"exitPlate\":\"30K-111.22\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));
    }

    @Test
    void goSmartPassQrSingleUseAntiReplayAndTheftLockGateBlocking() throws Exception {
        String ownerAlphaToken = login("owner.a@smartpark.local", "PARTNER", null);
        String driverToken = login("driver.p@smartpark.local", "GO", null);

        // Register a verified motorbike for driver with theft_locked = TRUE
        UUID vehicleId = UUID.randomUUID();
        jdbcTemplate.update("""
                INSERT INTO vehicles (id, owner_user_id, plate_normalized, vehicle_type, is_verified, theft_locked)
                VALUES (?, ?, '29B188899', 'MOTORBIKE', TRUE, TRUE)
                """, vehicleId, driverId);

        MvcResult entryRes = mockMvc.perform(post("/api/v1/partner/lots/{lotId}/sessions/entry", lotAlphaId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerAlphaToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"plate\":\"29B1-888.99\",\"vehicleType\":\"MOTORBIKE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requiresSmartPassQr").value(true))
                .andExpect(jsonPath("$.theftLocked").value(true))
                .andReturn();
        String sessionId = objectMapper.readTree(entryRes.getResponse().getContentAsString()).get("id").asText();

        // Driver issues live 60s SmartPass QR from Go
        MvcResult qrRes = mockMvc.perform(post("/api/v1/me/smartpass-qr")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + driverToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ttlSeconds").value(60))
                .andReturn();
        String qrToken = objectMapper.readTree(qrRes.getResponse().getContentAsString()).get("qrToken").asText();

        // While theft_locked = TRUE, even valid plate + valid SmartPass QR is BLOCKED (403)
        mockMvc.perform(post("/api/v1/partner/lots/{lotId}/sessions/{sessionId}/pay", lotAlphaId, sessionId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerAlphaToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("exitPlate", "29B1-888.99", "qrToken", qrToken))))
                .andExpect(status().isForbidden());

        // Driver disables theft lock via Go API
        mockMvc.perform(patch("/api/v1/me/vehicles/{vehicleId}/theft-lock", vehicleId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + driverToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"theftLocked\":false}"))
                .andExpect(status().isOk());

        // Now Step 1 pay + Step 2 exit succeed with plate + SmartPass QR
        mockMvc.perform(post("/api/v1/partner/lots/{lotId}/sessions/{sessionId}/pay", lotAlphaId, sessionId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerAlphaToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("exitPlate", "29B1-888.99", "qrToken", qrToken))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"));

        mockMvc.perform(post("/api/v1/partner/lots/{lotId}/sessions/{sessionId}/exit", lotAlphaId, sessionId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerAlphaToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"exitPlate\":\"29B1-888.99\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        // Re-entry and attempting to REPLAY the already-used SmartPass QR must fail with 409 CONFLICT
        MvcResult entry2 = mockMvc.perform(post("/api/v1/partner/lots/{lotId}/sessions/entry", lotAlphaId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerAlphaToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"plate\":\"29B1-888.99\",\"vehicleType\":\"MOTORBIKE\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String session2Id = objectMapper.readTree(entry2.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(post("/api/v1/partner/lots/{lotId}/sessions/{sessionId}/pay", lotAlphaId, session2Id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerAlphaToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("exitPlate", "29B1-888.99", "qrToken", qrToken))))
                .andExpect(status().isConflict());
    }

    private String login(String email, String portal, String totp) throws Exception {
        Map<String, Object> body = totp != null
                ? Map.of("identifier", email, "password", "PartnerPass@2026", "portal", portal, "totpCode", totp)
                : Map.of("identifier", email, "password", "PartnerPass@2026", "portal", portal);
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("accessToken").asText();
    }
}
