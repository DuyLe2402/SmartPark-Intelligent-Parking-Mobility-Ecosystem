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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Real PostgreSQL 14 integration tests for SmartPark Go customer APIs (/api/v1/me/*):
 * - Idempotent wallet top-up + server-calculated bonus balance
 * - Persistent Auto-Pay toggle (one_tap_enabled)
 * - Persistent Find My Car parking note + cross-user isolation
 * - Per-vehicle-type reservation lock, duplicate active reservation guard, and cancellation releasing capacity_holds
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class GoModuleIntegrationTest {

    private static EmbeddedPostgres embeddedPostgres;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ObjectMapper objectMapper;

    private UUID driverAId;
    private UUID driverBId;
    private UUID lotId;
    private UUID vehicleAId;
    private UUID sessionAId;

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
                TRUNCATE TABLE smartpass_qr_tokens, capacity_holds, reservations, parking_sessions,
                               wallet_transactions, wallets, vehicles, tariffs, gates, lot_capacities,
                               lot_capabilities, lots, audit_logs, auth_sessions, user_roles, users
                RESTART IDENTITY CASCADE
                """);

        String hash = passwordEncoder.encode("SmartPark@2026");
        driverAId = UUID.randomUUID();
        driverBId = UUID.randomUUID();
        lotId = UUID.randomUUID();
        vehicleAId = UUID.randomUUID();
        UUID gateId = UUID.randomUUID();
        UUID tariffId = UUID.randomUUID();
        sessionAId = UUID.randomUUID();

        jdbcTemplate.update("""
                INSERT INTO users (id, smart_id, email, phone, password_hash, full_name, status)
                VALUES (?, 'SP-DRV-1001', 'driver.a@smartpark.local', '0911000001', ?, 'Nguyễn Minh An', 'ACTIVE'),
                       (?, 'SP-DRV-1002', 'driver.b@smartpark.local', '0911000002', ?, 'Trần Thị Bình', 'ACTIVE')
                """, driverAId, hash, driverBId, hash);

        jdbcTemplate.update("""
                INSERT INTO user_roles (user_id, lot_id, role, status)
                VALUES (?, NULL, 'DRIVER', 'ACTIVE'),
                       (?, NULL, 'DRIVER', 'ACTIVE')
                """, driverAId, driverBId);

        jdbcTemplate.update("""
                INSERT INTO wallets (user_id, main_balance, bonus_balance, one_tap_enabled, credit_enabled, credit_limit, credit_used, credit_status)
                VALUES (?, 50000, 0, FALSE, TRUE, 500000, 0, 'ACTIVE'),
                       (?, 50000, 0, FALSE, FALSE, 0, 0, 'INACTIVE')
                """, driverAId, driverBId);

        jdbcTemplate.update("""
                INSERT INTO lots (id, name, address, latitude, longitude, lot_type, operating_mode, ui_preset, status)
                VALUES (?, 'SmartPark Cầu Giấy', '100 Cầu Giấy', 21.031, 105.799, 'COMMERCIAL', 'AUTOMATED', 'STANDARD', 'ACTIVE')
                """, lotId);

        jdbcTemplate.update("""
                INSERT INTO lot_capacities (lot_id, vehicle_type, capacity, reservation_quota)
                VALUES (?, 'MOTORBIKE', 20, 10), (?, 'CAR', 10, 5)
                """, lotId, lotId);

        jdbcTemplate.update("""
                INSERT INTO gates (id, lot_id, code, direction, status)
                VALUES (?, ?, 'IN-01', 'ENTRY', 'ACTIVE')
                """, gateId, lotId);

        jdbcTemplate.update("""
                INSERT INTO tariffs (id, lot_id, vehicle_type, version, status)
                VALUES (?, ?, 'MOTORBIKE', 1, 'PUBLISHED')
                """, tariffId, lotId);

        jdbcTemplate.update("""
                INSERT INTO vehicles (id, owner_user_id, plate_normalized, vehicle_type, is_verified, theft_locked)
                VALUES (?, ?, '29B188888', 'MOTORBIKE', TRUE, FALSE)
                """, vehicleAId, driverAId);

        jdbcTemplate.update("""
                INSERT INTO parking_sessions (id, lot_id, user_id, vehicle_id, plate_normalized, entry_gate_id, tariff_id, status, total_fee, vehicle_type)
                VALUES (?, ?, ?, ?, '29B188888', ?, ?, 'ACTIVE', 15000, 'MOTORBIKE')
                """, sessionAId, lotId, driverAId, vehicleAId, gateId, tariffId);
    }

    @Test
    void idempotentTopupAndAutoPayPersistToDatabase() throws Exception {
        String tokenA = loginGo("driver.a@smartpark.local");

        // Top-up 100k twice with the same Idempotency-Key -> only credited once (+100k main, +2k bonus)
        for (int i = 0; i < 2; i++) {
            mockMvc.perform(post("/api/v1/me/wallet/topup")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                            .header("Idempotency-Key", "topup-go-test-001")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of("amount", 100_000, "channel", "VIETQR"))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.wallet.mainBalance").value(150_000))
                    .andExpect(jsonPath("$.wallet.bonusBalance").value(2_000));
        }

        // Toggle Auto-Pay ON -> persisted in DB
        mockMvc.perform(patch("/api/v1/me/wallet/auto-pay")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("enabled", true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wallet.oneTapEnabled").value(true));

        Boolean dbFlag = jdbcTemplate.queryForObject(
                "SELECT one_tap_enabled FROM wallets WHERE user_id = ?", Boolean.class, driverAId);
        assertThat(dbFlag).isTrue();
    }

    @Test
    void parkingNoteAndReservationLifecycleEnforceOwnershipAndCapacityHolds() throws Exception {
        String tokenA = loginGo("driver.a@smartpark.local");
        String tokenB = loginGo("driver.b@smartpark.local");

        // Owner updates Find My Car note -> persisted
        mockMvc.perform(patch("/api/v1/me/sessions/" + sessionAId + "/note")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("note", "Hầm B2 • Cột C08"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sessions[0].parkingNote").value("Hầm B2 • Cột C08"));

        // Another driver cannot edit Driver A's note
        mockMvc.perform(patch("/api/v1/me/sessions/" + sessionAId + "/note")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("note", "Hack"))))
                .andExpect(status().isNotFound());

        // Create reservation
        MvcResult created = mockMvc.perform(post("/api/v1/me/reservations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "lotId", lotId.toString(),
                                "vehicleId", vehicleAId.toString(),
                                "arrivalInMinutes", 30))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reservations[0].status").value("CONFIRMED"))
                .andReturn();

        JsonNode createdBody = objectMapper.readTree(created.getResponse().getContentAsString());
        String reservationId = createdBody.get("reservations").get(0).get("id").asText();

        // Duplicate confirmed reservation for same vehicle -> 409
        mockMvc.perform(post("/api/v1/me/reservations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "lotId", lotId.toString(),
                                "vehicleId", vehicleAId.toString(),
                                "arrivalInMinutes", 45))))
                .andExpect(status().isConflict());

        // Driver B cannot cancel Driver A's reservation
        mockMvc.perform(delete("/api/v1/me/reservations/" + reservationId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB))
                .andExpect(status().isNotFound());

        // Driver A cancels reservation -> status CANCELLED and capacity_holds RELEASED
        mockMvc.perform(delete("/api/v1/me/reservations/" + reservationId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reservations[0].status").value("CANCELLED"));

        String holdStatus = jdbcTemplate.queryForObject(
                "SELECT status FROM capacity_holds WHERE reservation_id = ?",
                String.class, UUID.fromString(reservationId));
        assertThat(holdStatus).isEqualTo("RELEASED");
    }

    private String loginGo(String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "portal", "GO",
                                "identifier", email,
                                "password", "SmartPark@2026",
                                "deviceLabel", "JUnit Go"))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("accessToken").asText();
    }
}
