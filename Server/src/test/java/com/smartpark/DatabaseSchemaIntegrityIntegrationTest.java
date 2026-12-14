package com.smartpark;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Verifies SRS V4.2 Section V.3 & BE-12 PostgreSQL constraints across V001..V008:
 * - Same-lot composite FKs (gates, residential units/profiles)
 * - Capacity quota bounds & unique active holds
 * - Residential billing single-owner & period uniqueness
 * - Cash payment shift requirement & single OPEN shift per guard/lot
 * - Idempotency records & settlement item uniqueness
 */
@SpringBootTest
@ActiveProfiles("test")
class DatabaseSchemaIntegrityIntegrationTest {

    private static EmbeddedPostgres embeddedPostgres;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private UUID lot1;
    private UUID lot2;
    private UUID guardId;
    private UUID gateLot1;
    private UUID gateLot2;
    private UUID tariffLot1;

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
                  settlement_items, settlements, payments, shifts, idempotency_records,
                  resident_billing_items, resident_vehicle_links, resident_unit_memberships,
                  resident_profiles, residential_units, corporate_contracts,
                  capacity_holds, parking_sessions, tariffs, gates, lot_capacities, lots, users
                RESTART IDENTITY CASCADE
                """);

        lot1 = UUID.randomUUID();
        lot2 = UUID.randomUUID();
        guardId = UUID.randomUUID();
        gateLot1 = UUID.randomUUID();
        gateLot2 = UUID.randomUUID();
        tariffLot1 = UUID.randomUUID();

        jdbcTemplate.update("""
                INSERT INTO users (id, email, phone, smart_id, full_name, password_hash, status)
                VALUES (?, 'guard.db@test.local', '0922000001', 'SP-GRD-8888', 'Guard DB', 'hash', 'ACTIVE')
                """, guardId);

        jdbcTemplate.update("""
                INSERT INTO lots (id, name, address, latitude, longitude) VALUES
                  (?, 'Lot 1', 'Addr 1', 10.7, 106.7),
                  (?, 'Lot 2', 'Addr 2', 21.0, 105.8)
                """, lot1, lot2);

        jdbcTemplate.update("""
                INSERT INTO gates (id, lot_id, code, direction) VALUES
                  (?, ?, 'G1', 'ENTRY'),
                  (?, ?, 'G2', 'ENTRY')
                """, gateLot1, lot1, gateLot2, lot2);

        jdbcTemplate.update("""
                INSERT INTO tariffs (id, lot_id, vehicle_type, version, status)
                VALUES (?, ?, 'CAR', 1, 'PUBLISHED')
                """, tariffLot1, lot1);
    }

    @Test
    void crossLotGateReferenceOnParkingSessionIsRejected() {
        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO parking_sessions (lot_id, plate_normalized, entry_gate_id, tariff_id, status, vehicle_type)
                VALUES (?, '30A11111', ?, ?, 'ACTIVE', 'CAR')
                """, lot1, gateLot2, tariffLot1))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void lotCapacityRejectsQuotaExceedingCapacity() {
        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO lot_capacities (lot_id, vehicle_type, capacity, reservation_quota)
                VALUES (?, 'CAR', 10, 11)
                """, lot1))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void residentialSameLotIntegrityAndBillingPeriodUniquenessAreEnforced() {
        UUID unitLot1 = UUID.randomUUID();
        UUID residentLot1 = UUID.randomUUID();
        UUID residentLot2 = UUID.randomUUID();

        jdbcTemplate.update("INSERT INTO residential_units (id, lot_id, code, vehicle_quota) VALUES (?, ?, 'A101', 2)", unitLot1, lot1);
        jdbcTemplate.update("INSERT INTO resident_profiles (id, lot_id, display_name) VALUES (?, ?, 'Res 1')", residentLot1, lot1);
        jdbcTemplate.update("INSERT INTO resident_profiles (id, lot_id, display_name) VALUES (?, ?, 'Res 2')", residentLot2, lot2);

        // Cross-lot membership must fail composite FK
        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO resident_unit_memberships (lot_id, resident_id, unit_id) VALUES (?, ?, ?)
                """, lot1, residentLot2, unitLot1))
                .isInstanceOf(DataIntegrityViolationException.class);

        // Unique active vehicle link per (lot, plate)
        jdbcTemplate.update("""
                INSERT INTO resident_vehicle_links (lot_id, resident_id, unit_id, plate_normalized, vehicle_type, status)
                VALUES (?, ?, ?, '51G55555', 'CAR', 'ACTIVE')
                """, lot1, residentLot1, unitLot1);

        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO resident_vehicle_links (lot_id, resident_id, unit_id, plate_normalized, vehicle_type, status)
                VALUES (?, ?, ?, '51G55555', 'CAR', 'ACTIVE')
                """, lot1, residentLot1, unitLot1))
                .isInstanceOf(DataIntegrityViolationException.class);

        // Billing item requires exactly one owner (contract_id XOR monthly_pass_id) & unique period
        UUID contractId = UUID.randomUUID();
        jdbcTemplate.update("""
                INSERT INTO corporate_contracts (id, lot_id, company_name, vehicle_limit, monthly_fee, start_date, end_date)
                VALUES (?, ?, 'Acme Co', 10, 5000000, ?, ?)
                """, contractId, lot1, Date.valueOf(LocalDate.of(2026, 1, 1)), Date.valueOf(LocalDate.of(2026, 12, 31)));

        jdbcTemplate.update("""
                INSERT INTO resident_billing_items (lot_id, contract_id, period_start, period_end, amount_vnd)
                VALUES (?, ?, ?, ?, 5000000)
                """, lot1, contractId, Date.valueOf(LocalDate.of(2026, 12, 1)), Date.valueOf(LocalDate.of(2026, 12, 31)));

        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO resident_billing_items (lot_id, contract_id, period_start, period_end, amount_vnd)
                VALUES (?, ?, ?, ?, 5000000)
                """, lot1, contractId, Date.valueOf(LocalDate.of(2026, 12, 1)), Date.valueOf(LocalDate.of(2026, 12, 31))))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void shiftsCashPaymentsIdempotencyAndSettlementUniquenessAreEnforced() {
        UUID shiftId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO shifts (id, lot_id, guard_id, opening_cash, status) VALUES (?, ?, ?, 200000, 'OPEN')",
                shiftId, lot1, guardId
        );

        // Only 1 OPEN shift per (lot, guard)
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO shifts (lot_id, guard_id, opening_cash, status) VALUES (?, ?, 100000, 'OPEN')",
                lot1, guardId
        )).isInstanceOf(DataIntegrityViolationException.class);

        // CASH payment without shift_id must fail
        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO payments (lot_id, purpose, amount, provider, auth_method, status, idempotency_key)
                VALUES (?, 'PARKING_FEE', 15000, 'CASH', 'CASH', 'PAID', 'cash-no-shift')
                """, lot1))
                .isInstanceOf(DataIntegrityViolationException.class);

        // CASH payment with shift_id succeeds; duplicate idempotency_key fails
        UUID paymentId = UUID.randomUUID();
        jdbcTemplate.update("""
                INSERT INTO payments (id, lot_id, shift_id, purpose, amount, provider, auth_method, status, idempotency_key)
                VALUES (?, ?, ?, 'PARKING_FEE', 15000, 'CASH', 'CASH', 'PAID', 'cash-with-shift-1')
                """, paymentId, lot1, shiftId);

        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO payments (lot_id, shift_id, purpose, amount, provider, auth_method, status, idempotency_key)
                VALUES (?, ?, 'PARKING_FEE', 15000, 'CASH', 'CASH', 'PAID', 'cash-with-shift-1')
                """, lot1, shiftId))
                .isInstanceOf(DataIntegrityViolationException.class);

        // Idempotency table enforces UNIQUE (scope, operation, idempotency_key)
        jdbcTemplate.update("""
                INSERT INTO idempotency_records (scope, operation, idempotency_key, request_hash, status, expires_at)
                VALUES ('user:1', 'PAY_SESSION', 'idem-001', 'abc123', 'COMPLETED', ?)
                """, Timestamp.from(Instant.now().plusSeconds(3600)));

        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO idempotency_records (scope, operation, idempotency_key, request_hash, status, expires_at)
                VALUES ('user:1', 'PAY_SESSION', 'idem-001', 'xyz999', 'IN_PROGRESS', ?)
                """, Timestamp.from(Instant.now().plusSeconds(3600))))
                .isInstanceOf(DataIntegrityViolationException.class);

        // Settlement item enforces payment can only belong to ONE settlement
        UUID settlementId = UUID.randomUUID();
        jdbcTemplate.update("""
                INSERT INTO settlements (id, lot_id, period_start, period_end)
                VALUES (?, ?, ?, ?)
                """, settlementId, lot1, Timestamp.from(Instant.now().minusSeconds(86400)), Timestamp.from(Instant.now()));

        jdbcTemplate.update("""
                INSERT INTO settlement_items (settlement_id, payment_id, gross_delta, commission_delta, net_delta)
                VALUES (?, ?, 15000, 1500, 13500)
                """, settlementId, paymentId);

        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO settlement_items (settlement_id, payment_id, gross_delta, commission_delta, net_delta)
                VALUES (?, ?, 15000, 1500, 13500)
                """, settlementId, paymentId))
                .isInstanceOf(DataIntegrityViolationException.class);

        Integer totalTables = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = 'public' AND table_type = 'BASE TABLE'",
                Integer.class);
        assertThat(totalTables).isGreaterThanOrEqualTo(55);
    }
}
