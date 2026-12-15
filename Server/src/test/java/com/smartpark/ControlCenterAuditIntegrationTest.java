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
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Comprehensive Real PostgreSQL + Flyway V001..V009 integration test suite for the Control Center Audit:
 * 1. Concurrent settlement payouts (no duplicate payout) + settlement replay + finance reconciliation math
 * 2. Concurrent capacity adjustments + per-vehicle-type lower bound guard
 * 3. Duplicate / concurrent partner email onboarding + no hardcoded passwords
 * 4. Postpaid duplicate reminder guard (same-day 409) + zero-debt rejection + categorized history
 * 5. Device invalid status + truthful telemetry (PING does not auto-ACTIVE, single incident, heartbeat recovery)
 * 6. Strict RBAC (SYS_SUPPORT / SYS_ACCOUNTANT forbidden matrix) + self-demotion guard + suspended JWT invalidation
 * 7. Corrupted DB JSON config detection (fails loudly with 500) + If-Match optimistic version conflict
 * 8. Dispute state machine (CLOSED cannot reopen to OPEN)
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ControlCenterAuditIntegrationTest {

    private static EmbeddedPostgres embeddedPostgres;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ObjectMapper objectMapper;

    private UUID adminId;
    private UUID accountantId;
    private UUID supportId;
    private UUID ownerId;
    private UUID driverDebtId;
    private UUID driverZeroDebtId;
    private UUID lotId;
    private UUID gateInId;
    private UUID tariffMotoId;
    private UUID deviceId;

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
    }

    @BeforeEach
    void setUpFixtures() {
        jdbcTemplate.execute("""
                TRUNCATE TABLE
                  idempotency_records, settlement_items, settlements, refunds,
                  wallet_transactions, payments, credit_limit_changes, wallets,
                  ticket_messages, support_tickets, notifications, operation_incidents,
                  devices, user_vouchers, loyalty_accounts, promotions,
                  capacity_holds, parking_sessions, capacity_adjustments, lot_capacities,
                  tariffs, gates, lot_capabilities, lots, auth_sessions, user_roles,
                  system_settings, audit_logs, users
                RESTART IDENTITY CASCADE
                """);

        adminId = UUID.randomUUID();
        accountantId = UUID.randomUUID();
        supportId = UUID.randomUUID();
        ownerId = UUID.randomUUID();
        driverDebtId = UUID.randomUUID();
        driverZeroDebtId = UUID.randomUUID();
        lotId = UUID.randomUUID();
        gateInId = UUID.randomUUID();
        tariffMotoId = UUID.randomUUID();
        deviceId = UUID.randomUUID();

        String pw = passwordEncoder.encode("AuditPass@2026");
        String totp = passwordEncoder.encode("654321");

        jdbcTemplate.update(
                """
                INSERT INTO users (id, email, phone, smart_id, full_name, password_hash, status, phone_verified, two_fa_enabled, two_fa_secret_hash)
                VALUES
                  (?, 'audit.admin@smartpark.local', '0910000001', 'SP-ADM-9001', 'Admin Audit', ?, 'ACTIVE', TRUE, TRUE, ?),
                  (?, 'audit.acc@smartpark.local', '0910000002', 'SP-ACC-9001', 'Accountant Audit', ?, 'ACTIVE', TRUE, TRUE, ?),
                  (?, 'audit.sup@smartpark.local', '0910000003', 'SP-SUP-9001', 'Support Audit', ?, 'ACTIVE', TRUE, TRUE, ?),
                  (?, 'audit.owner@smartpark.local', '0910000004', 'SP-OWN-9001', 'Owner Audit', ?, 'ACTIVE', TRUE, FALSE, NULL),
                  (?, 'audit.debt@smartpark.local', '0910000005', 'SP-DRV-9001', 'Driver Debt', ?, 'ACTIVE', TRUE, FALSE, NULL),
                  (?, 'audit.zero@smartpark.local', '0910000006', 'SP-DRV-9002', 'Driver Zero', ?, 'ACTIVE', TRUE, FALSE, NULL)
                """,
                adminId, pw, totp,
                accountantId, pw, totp,
                supportId, pw, totp,
                ownerId, pw,
                driverDebtId, pw,
                driverZeroDebtId, pw
        );

        jdbcTemplate.update(
                """
                INSERT INTO user_roles (user_id, role, lot_id, status) VALUES
                  (?, 'SYS_ADMIN', NULL, 'ACTIVE'),
                  (?, 'SYS_ACCOUNTANT', NULL, 'ACTIVE'),
                  (?, 'SYS_SUPPORT', NULL, 'ACTIVE'),
                  (?, 'DRIVER', NULL, 'ACTIVE'),
                  (?, 'DRIVER', NULL, 'ACTIVE')
                """,
                adminId, accountantId, supportId, driverDebtId, driverZeroDebtId
        );

        jdbcTemplate.update(
                """
                INSERT INTO lots (id, name, address, latitude, longitude, lot_type, environment, operating_mode, ui_preset, status, config_version)
                VALUES (?, 'Bãi Kiểm Toán Trung Tâm', 'Hà Nội', 21.028500, 105.854200, 'COMMERCIAL', 'INDOOR', 'AUTOMATED', 'STANDARD', 'ACTIVE', 1)
                """,
                lotId
        );
        jdbcTemplate.update("INSERT INTO user_roles (user_id, role, lot_id, status) VALUES (?, 'OWNER', ?, 'ACTIVE')", ownerId, lotId);
        jdbcTemplate.update(
                """
                INSERT INTO lot_capacities (lot_id, vehicle_type, capacity, reservation_quota, version) VALUES
                  (?, 'MOTORBIKE', 50, 10, 1),
                  (?, 'CAR', 20, 5, 1)
                """,
                lotId, lotId
        );
        jdbcTemplate.update("INSERT INTO gates (id, lot_id, code, direction, status) VALUES (?, ?, 'IN-01', 'ENTRY', 'ACTIVE')", gateInId, lotId);
        jdbcTemplate.update(
                "INSERT INTO tariffs (id, lot_id, vehicle_type, version, status, free_minutes, lost_ticket_fee) VALUES (?, ?, 'MOTORBIKE', 1, 'PUBLISHED', 15, 20000)",
                tariffMotoId, lotId
        );
        jdbcTemplate.update(
                """
                INSERT INTO devices (id, lot_id, gate_id, name, connection_type, api_key_hash, status, telemetry_mode)
                VALUES (?, ?, ?, 'CAM-AUDIT-01', 'ALPR_CAMERA', 'audit-hash-1', 'DEGRADED', 'NO_HARDWARE_TELEMETRY')
                """,
                deviceId, lotId, gateInId
        );
        jdbcTemplate.update(
                "INSERT INTO operation_incidents (lot_id, device_id, severity, status, owner_id) VALUES (?, ?, 'HIGH', 'OPEN', ?)",
                lotId, deviceId, supportId
        );

        UUID walletDebtId = UUID.randomUUID();
        UUID walletZeroId = UUID.randomUUID();
        jdbcTemplate.update(
                """
                INSERT INTO wallets (id, user_id, main_balance, bonus_balance, credit_enabled, credit_limit, credit_used, credit_status)
                VALUES
                  (?, ?, 100000, 0, TRUE, 500000, 250000, 'OVERDUE'),
                  (?, ?, 500000, 0, TRUE, 500000, 0, 'ACTIVE')
                """,
                walletDebtId, driverDebtId,
                walletZeroId, driverZeroDebtId
        );
        jdbcTemplate.update(
                "INSERT INTO wallet_transactions (wallet_id, balance_type, type, delta, balance_after, entry_key) VALUES (?, 'CREDIT', 'POSTPAID_CHARGE', 250000, 250000, 'audit-debt-1')",
                walletDebtId
        );
        jdbcTemplate.update(
                "INSERT INTO credit_limit_changes (wallet_id, old_limit, new_limit, reason, changed_by) VALUES (?, 300000, 500000, 'Khởi tạo hạn mức kiểm toán', ?)",
                walletDebtId, adminId
        );
    }

    @Test
    void concurrentSettlementPayoutsReconciliationAndAlreadyPaidGuard() throws Exception {
        String accToken = loginControl("audit.acc@smartpark.local");
        String adminToken = loginControl("audit.admin@smartpark.local");

        // Seed 2 PAID online payments (300k + 200k = 500k), 1 FAILED online payment (999k - must be excluded),
        // 1 COMPLETED refund (100k - must be deducted), and 1 historic PAID settlement at 5% commission (must NOT be recalculated when policy is 2%)
        UUID pay1 = UUID.randomUUID();
        UUID pay2 = UUID.randomUUID();
        UUID payFailed = UUID.randomUUID();
        Instant now = Instant.now();
        jdbcTemplate.update(
                """
                INSERT INTO payments (id, lot_id, user_id, purpose, amount, provider, auth_method, status, idempotency_key, paid_at) VALUES
                  (?, ?, ?, 'PARKING_FEE', 300000, 'WALLET', 'ONE_TAP', 'PAID', 'p-online-1', ?),
                  (?, ?, ?, 'PARKING_FEE', 200000, 'VIETQR', 'EXTERNAL', 'PARTIALLY_REFUNDED', 'p-online-2', ?),
                  (?, ?, ?, 'PARKING_FEE', 999000, 'VIETQR', 'EXTERNAL', 'FAILED', 'p-failed-1', NULL)
                """,
                pay1, lotId, driverDebtId, Timestamp.from(now),
                pay2, lotId, driverDebtId, Timestamp.from(now),
                payFailed, lotId, driverDebtId
        );
        jdbcTemplate.update(
                """
                INSERT INTO refunds (payment_id, amount, method, reason, status, requested_by, approved_by, processed_at, request_key)
                VALUES (?, 100000, 'WALLET', 'Hoàn tiền kiểm toán', 'COMPLETED', ?, ?, ?, ?)
                """,
                pay2, supportId, adminId, Timestamp.from(now), UUID.randomUUID()
        );
        UUID historicSettlementId = UUID.randomUUID();
        jdbcTemplate.update(
                """
                INSERT INTO settlements (id, lot_id, period_start, period_end, gross_online_amount, refund_amount, commission_amount, net_payout_amount, status, transfer_ref, paid_by, paid_at)
                VALUES (?, ?, ?, ?, 1000000, 0, 50000, 950000, 'PAID', 'HIST-REF-001', ?, ?)
                """,
                historicSettlementId, lotId, Timestamp.from(now.minus(60, ChronoUnit.DAYS)), Timestamp.from(now.minus(30, ChronoUnit.DAYS)),
                adminId, Timestamp.from(now.minus(30, ChronoUnit.DAYS))
        );

        // Verify finance overview math:
        // Historic (immutable 5%): gross=1,000,000, comm=50,000, net=950,000, paidOut=950,000
        // Unsettled (at default 2%): gross=500,000, refund=100,000, netBeforeComm=400,000, comm=8,000, net=392,000
        // Totals: gross=1,500,000, refund=100,000, comm=58,000, net=1,342,000, paidOut=950,000, unsettledNet=392,000
        mockMvc.perform(get("/api/v1/super-admin/finance/overview")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.commissionRatePercent").value(2.0))
                .andExpect(jsonPath("$.totalGrossVnd").value(1500000))
                .andExpect(jsonPath("$.totalRefundVnd").value(100000))
                .andExpect(jsonPath("$.totalCommissionVnd").value(58000))
                .andExpect(jsonPath("$.totalNetPayoutVnd").value(1342000))
                .andExpect(jsonPath("$.totalPaidOutVnd").value(950000))
                .andExpect(jsonPath("$.totalUnsettledNetVnd").value(392000));

        // Missing transfer proof rejected (422)
        mockMvc.perform(post("/api/v1/super-admin/finance/settlements/{lotId}/settle", lotId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"transferRef\":\"\"}"))
                .andExpect(status().isUnprocessableEntity());

        // Attempting to pay an already-PAID historical settlement must fail with 409 VERSION_CONFLICT
        mockMvc.perform(post("/api/v1/super-admin/finance/settlements/{lotId}/settle", lotId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "settlementId", historicSettlementId.toString(),
                                "transferRef", "REPAY-ATTEMPT-001"
                        ))))
                .andExpect(status().isConflict());

        // SCENARIO 1: Two concurrent payout requests for the same unsettled revenue with different transfer refs
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> futures = new ArrayList<>();
        for (int i = 1; i <= 2; i++) {
            final int idx = i;
            futures.add(pool.submit(() -> {
                ready.countDown();
                start.await();
                MvcResult res = mockMvc.perform(post("/api/v1/super-admin/finance/settlements/{lotId}/settle", lotId)
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                                .header("Idempotency-Key", "CONCURRENT-KEY-" + idx)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                        "transferRef", "BANK-TXN-CONC-00" + idx,
                                        "reason", "Chi trả đối soát đồng thời " + idx
                                ))))
                        .andReturn();
                return res.getResponse().getStatus();
            }));
        }
        ready.await();
        start.countDown();
        List<Integer> statuses = List.of(futures.get(0).get(), futures.get(1).get());
        pool.shutdownNow();

        // Exactly ONE succeeds (200), the second sees no remaining unsettled items (422) or conflict (409)
        assertThat(statuses.stream().filter(s -> s == 200).count()).isEqualTo(1);
        assertThat(statuses.stream().filter(s -> s == 422 || s == 409).count()).isEqualTo(1);

        // Verify exactly 1 new settlement row was inserted (total = historic + 1 new = 2)
        Integer settlementCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM settlements WHERE lot_id = ?", Integer.class, lotId);
        assertThat(settlementCount).isEqualTo(2);

        // Idempotent replay with the winning key returns 200 without creating a 3rd settlement
        int winnerIdx = statuses.get(0) == 200 ? 1 : 2;
        mockMvc.perform(post("/api/v1/super-admin/finance/settlements/{lotId}/settle", lotId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .header("Idempotency-Key", "CONCURRENT-KEY-" + winnerIdx)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "transferRef", "BANK-TXN-CONC-00" + winnerIdx,
                                "reason", "Replay idempotency"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.netPayoutAmount").value(392000));
        Integer settlementCountAfterReplay = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM settlements WHERE lot_id = ?", Integer.class, lotId);
        assertThat(settlementCountAfterReplay).isEqualTo(2);

        // Same Idempotency-Key with DIFFERENT payload -> 409 IDEMPOTENCY_CONFLICT
        mockMvc.perform(post("/api/v1/super-admin/finance/settlements/{lotId}/settle", lotId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .header("Idempotency-Key", "CONCURRENT-KEY-" + winnerIdx)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "transferRef", "DIFFERENT-REF-999"
                        ))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_CONFLICT"));
    }

    @Test
    void concurrentCapacityAdjustmentsAndPerVehicleTypeGuard() throws Exception {
        String adminToken = loginControl("audit.admin@smartpark.local");

        // Place 3 active MOTORBIKE sessions in the lot
        for (int i = 1; i <= 3; i++) {
            jdbcTemplate.update(
                    """
                    INSERT INTO parking_sessions (lot_id, plate_normalized, entry_gate_id, tariff_id, status, vehicle_type)
                    VALUES (?, ?, ?, ?, 'ACTIVE', 'MOTORBIKE')
                    """,
                    lotId, "29M10000" + i, gateInId, tariffMotoId
            );
        }

        // Ambiguous total-only adjustment on a multi-vehicle-type lot must be rejected (422)
        mockMvc.perform(patch("/api/v1/super-admin/lots/{lotId}/capacity", lotId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newTotalCapacity\":80,\"reason\":\"Thử chỉ gửi tổng sức chứa\"}"))
                .andExpect(status().isUnprocessableEntity());

        // Reducing MOTORBIKE capacity below present (3) must be rejected (409 CAPACITY_FULL)
        mockMvc.perform(patch("/api/v1/super-admin/lots/{lotId}/capacity", lotId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"vehicleType\":\"MOTORBIKE\",\"newCapacity\":2,\"reason\":\"Giảm thấp hơn xe đang gửi\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CAPACITY_FULL"));

        // SCENARIO 2: Two concurrent capacity adjustments serialize cleanly via FOR UPDATE
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        Future<Integer> f1 = pool.submit(() -> {
            ready.countDown();
            start.await();
            return mockMvc.perform(patch("/api/v1/super-admin/lots/{lotId}/capacity", lotId)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"vehicleType\":\"MOTORBIKE\",\"newCapacity\":60,\"newReservationQuota\":15,\"reason\":\"Mở rộng sức chứa xe máy đồng thời 1\"}"))
                    .andReturn().getResponse().getStatus();
        });
        Future<Integer> f2 = pool.submit(() -> {
            ready.countDown();
            start.await();
            return mockMvc.perform(patch("/api/v1/super-admin/lots/{lotId}/capacity", lotId)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"vehicleType\":\"MOTORBIKE\",\"newCapacity\":70,\"newReservationQuota\":20,\"reason\":\"Mở rộng sức chứa xe máy đồng thời 2\"}"))
                    .andReturn().getResponse().getStatus();
        });
        ready.await();
        start.countDown();
        assertThat(f1.get()).isEqualTo(200);
        assertThat(f2.get()).isEqualTo(200);
        pool.shutdownNow();

        Long version = jdbcTemplate.queryForObject(
                "SELECT version FROM lot_capacities WHERE lot_id = ? AND vehicle_type = 'MOTORBIKE'", Long.class, lotId
        );
        Integer adjCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM capacity_adjustments WHERE lot_id = ? AND vehicle_type = 'MOTORBIKE'", Integer.class, lotId
        );
        assertThat(version).isEqualTo(3L); // initial 1 + 2 serialized updates
        assertThat(adjCount).isEqualTo(2);
    }

    @Test
    void duplicateAndConcurrentPartnerEmailOnboardingAndNoHardcodedPassword() throws Exception {
        String adminToken = loginControl("audit.admin@smartpark.local");

        // Cannot assign OWNER to an existing SYS_ADMIN account (403)
        mockMvc.perform(post("/api/v1/super-admin/partners")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "lotName", "Bãi Admin Test",
                                "ownerEmail", "audit.admin@smartpark.local",
                                "ownerPhone", "0912345678",
                                "motorbikeCapacity", 40,
                                "carCapacity", 10
                        ))))
                .andExpect(status().isForbidden());

        // SCENARIO 3: Concurrent onboarding with the SAME new email and SAME lot name -> exactly 1 succeeds, 1 gets 409
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> futures = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                start.await();
                return mockMvc.perform(post("/api/v1/super-admin/partners")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                        "lotName", "Bãi Trùng Đồng Thời",
                                        "address", "Cầu Giấy, Hà Nội",
                                        "ownerFullName", "Chủ Bãi Mới",
                                        "ownerEmail", "same.owner@smartpark.local",
                                        "ownerPhone", "0988776655",
                                        "motorbikeCapacity", 50,
                                        "carCapacity", 10
                                ))))
                        .andReturn().getResponse().getStatus();
            }));
        }
        ready.await();
        start.countDown();
        List<Integer> results = List.of(futures.get(0).get(), futures.get(1).get());
        pool.shutdownNow();

        assertThat(results).containsExactlyInAnyOrder(200, 409);

        // Verify password hash is NOT the old hardcoded SmartPark@2026 and must_change_password = true
        Map<String, Object> createdOwner = jdbcTemplate.queryForMap(
                "SELECT password_hash, must_change_password FROM users WHERE email = 'same.owner@smartpark.local'"
        );
        assertThat(passwordEncoder.matches("SmartPark@2026", (String) createdOwner.get("password_hash"))).isFalse();
        assertThat(createdOwner.get("must_change_password")).isEqualTo(true);
    }

    @Test
    void postpaidReminderDeduplicationZeroDebtGuardAndCategorizedHistory() throws Exception {
        String accToken = loginControl("audit.acc@smartpark.local");

        // Zero-debt account cannot receive debt reminder (422)
        mockMvc.perform(post("/api/v1/super-admin/postpaid/{userId}/remind", driverZeroDebtId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnprocessableEntity());

        // SCENARIO 4: First reminder succeeds (200); second reminder on same day is blocked (409)
        mockMvc.perform(post("/api/v1/super-admin/postpaid/{userId}/remind", driverDebtId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sent").value(true));

        mockMvc.perform(post("/api/v1/super-admin/postpaid/{userId}/remind", driverDebtId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isConflict());

        // History returns distinct categories: LEDGER_TXN, CREDIT_LIMIT_CHANGE, NOTIFICATION, ADMIN_AUDIT
        MvcResult histRes = mockMvc.perform(get("/api/v1/super-admin/postpaid/{userId}/history", driverDebtId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode histArr = objectMapper.readTree(histRes.getResponse().getContentAsString());
        List<String> categories = new ArrayList<>();
        histArr.forEach(n -> categories.add(n.get("category").asText()));
        assertThat(categories).contains("LEDGER_TXN", "CREDIT_LIMIT_CHANGE", "NOTIFICATION", "ADMIN_AUDIT");
    }

    @Test
    void deviceMonitoringRejectsInvalidActionDoesNotFakeActiveOnPingAndRecoversOnlyOnHeartbeat() throws Exception {
        String supToken = loginControl("audit.sup@smartpark.local");

        // SCENARIO 5: Invalid device action rejected (422)
        mockMvc.perform(post("/api/v1/super-admin/monitoring/devices/{deviceId}/action", deviceId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"INVALID_STATE\"}"))
                .andExpect(status().isUnprocessableEntity());

        // PING on a DEGRADED device only queues pendingCommand — MUST NOT mark ACTIVE or close open incident!
        mockMvc.perform(post("/api/v1/super-admin/monitoring/devices/{deviceId}/action", deviceId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"PING\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DEGRADED"))
                .andExpect(jsonPath("$.pendingCommand").value("PING_REQUESTED"))
                .andExpect(jsonPath("$.latencyMs").doesNotExist());

        Integer openIncidentsAfterPing = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM operation_incidents WHERE device_id = ? AND status = 'OPEN'", Integer.class, deviceId
        );
        assertThat(openIncidentsAfterPing).isEqualTo(1);

        // Repeated SET_DEGRADED must NOT create duplicate OPEN incidents
        mockMvc.perform(post("/api/v1/super-admin/monitoring/devices/{deviceId}/action", deviceId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"SET_DEGRADED\"}"))
                .andExpect(status().isOk());
        Integer openIncidentsAfterRepeat = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM operation_incidents WHERE device_id = ? AND status = 'OPEN'", Integer.class, deviceId
        );
        assertThat(openIncidentsAfterRepeat).isEqualTo(1);

        // Only a healthy heartbeat within SLA (<= 3000ms) marks device ACTIVE and closes open incident
        mockMvc.perform(post("/api/v1/super-admin/monitoring/devices/{deviceId}/heartbeat", deviceId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"latencyMs\":850,\"healthy\":true,\"telemetryMode\":\"LIVE_HEARTBEAT\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.latencyMs").value(850))
                .andExpect(jsonPath("$.telemetryMode").value("LIVE_HEARTBEAT"));

        Integer openIncidentsAfterHeartbeat = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM operation_incidents WHERE device_id = ? AND status = 'OPEN'", Integer.class, deviceId
        );
        assertThat(openIncidentsAfterHeartbeat).isEqualTo(0);
    }

    @Test
    void rbacUnauthorizedChecksSelfDemotionGuardAndSuspendedJwtInvalidation() throws Exception {
        String adminToken = loginControl("audit.admin@smartpark.local");
        String accToken = loginControl("audit.acc@smartpark.local");
        String supToken = loginControl("audit.sup@smartpark.local");

        // SCENARIO 6: Strict RBAC enforcement
        mockMvc.perform(get("/api/v1/super-admin/finance/overview").header(HttpHeaders.AUTHORIZATION, "Bearer " + supToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/super-admin/security/sessions").header(HttpHeaders.AUTHORIZATION, "Bearer " + supToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/super-admin/security/sessions").header(HttpHeaders.AUTHORIZATION, "Bearer " + accToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/super-admin/disputes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"smartId\":\"SP-DRV-9001\",\"subject\":\"Test ACC\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/super-admin/monitoring/devices/{deviceId}/action", deviceId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"PING\"}"))
                .andExpect(status().isForbidden());

        // SYS_ADMIN cannot demote themselves
        UUID adminGrantId = jdbcTemplate.queryForObject(
                "SELECT id FROM user_roles WHERE user_id = ? AND lot_id IS NULL", UUID.class, adminId
        );
        mockMvc.perform(patch("/api/v1/super-admin/staff/{grantId}", adminGrantId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"SYS_SUPPORT\"}"))
                .andExpect(status().isForbidden());

        // Creating new Control staff must NOT hardcode password or static TOTP
        mockMvc.perform(post("/api/v1/super-admin/staff")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"New Support\",\"email\":\"new.sup@smartpark.local\",\"phone\":\"0977112233\",\"role\":\"SYS_SUPPORT\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.twoFaEnabled").value(false))
                .andExpect(jsonPath("$.mustChangePassword").value(true));

        // Suspending a customer invalidates their existing Go Access JWT immediately
        String goToken = loginGo("audit.zero@smartpark.local");
        mockMvc.perform(get("/api/v1/me/profile").header(HttpHeaders.AUTHORIZATION, "Bearer " + goToken))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/v1/super-admin/customers/{userId}/status", driverZeroDebtId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"SUSPENDED\",\"reason\":\"Kiểm tra thu hồi phiên tức thời\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/me/profile").header(HttpHeaders.AUTHORIZATION, "Bearer " + goToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void corruptedDatabaseConfigFailsLoudlyAndVersionConflictIsEnforced() throws Exception {
        String adminToken = loginControl("audit.admin@smartpark.local");

        // Save valid policy v1 -> If-Match mismatch returns 409 VERSION_CONFLICT
        mockMvc.perform(put("/api/v1/super-admin/settings/policies")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .header(HttpHeaders.IF_MATCH, "\"0\"")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "commissionRatePercent": 2.5,
                                  "defaultHoldMinutes": 30,
                                  "defaultPostpaidLimitVnd": 500000,
                                  "overdueLockDays": 7,
                                  "announcementActive": false,
                                  "systemAnnouncement": "",
                                  "reason": "Khởi tạo chính sách v1"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(1));

        mockMvc.perform(put("/api/v1/super-admin/settings/policies")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .header(HttpHeaders.IF_MATCH, "\"0\"")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "commissionRatePercent": 3.0,
                                  "defaultHoldMinutes": 30,
                                  "defaultPostpaidLimitVnd": 500000,
                                  "overdueLockDays": 7,
                                  "announcementActive": false,
                                  "systemAnnouncement": "",
                                  "reason": "Thử ghi đè bản cũ"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("VERSION_CONFLICT"));

        // SCENARIO 7: Corrupted JSON stored in DB must NOT silently return defaults — must return 500 INTERNAL_ERROR
        jdbcTemplate.update(
                "INSERT INTO system_settings (key, version, value, changed_by) VALUES ('PAYMENT_CONFIG', 99, '{\"corrupted\":true}'::jsonb, ?)",
                adminId
        );
        mockMvc.perform(get("/api/v1/super-admin/payments/config")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"));
    }

    @Test
    void supportDisputeStateMachineEnforcesClosedTerminality() throws Exception {
        String supToken = loginControl("audit.sup@smartpark.local");

        MvcResult created = mockMvc.perform(post("/api/v1/super-admin/disputes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "smartId", "SP-DRV-9001",
                                "lotId", lotId.toString(),
                                "subject", "Kiểm thử quy trình trạng thái tranh chấp",
                                "message", "Mô tả ban đầu"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andReturn();
        String ticketId = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asText();

        // OPEN -> IN_PROGRESS -> RESOLVED -> CLOSED
        mockMvc.perform(patch("/api/v1/super-admin/disputes/{id}", ticketId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IN_PROGRESS\",\"resolutionNote\":\"Đang xác minh ảnh cổng\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        mockMvc.perform(patch("/api/v1/super-admin/disputes/{id}", ticketId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"RESOLVED\",\"resolutionNote\":\"Đã hoàn 25.000đ vào ví chính\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"));

        mockMvc.perform(patch("/api/v1/super-admin/disputes/{id}", ticketId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CLOSED\",\"resolutionNote\":\"Khách hàng xác nhận đồng ý đóng phiếu\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"));

        // CLOSED -> OPEN must be rejected (422)
        mockMvc.perform(patch("/api/v1/super-admin/disputes/{id}", ticketId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"OPEN\",\"resolutionNote\":\"Thử mở lại phiếu đã đóng\"}"))
                .andExpect(status().isUnprocessableEntity());
    }

    private String loginControl(String email) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "portal", "CONTROL",
                                "identifier", email,
                                "password", "AuditPass@2026",
                                "totpCode", "654321",
                                "deviceLabel", "Audit Test Runner"
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("accessToken").asText();
    }

    private String loginGo(String email) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "portal", "GO",
                                "identifier", email,
                                "password", "AuditPass@2026",
                                "deviceLabel", "Go Test Phone"
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("accessToken").asText();
    }
}
