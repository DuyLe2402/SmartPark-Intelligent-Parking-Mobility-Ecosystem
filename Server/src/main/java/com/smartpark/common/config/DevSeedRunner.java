package com.smartpark.common.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

/**
 * Rich synthetic dev-only seed data (SRS BE-02: seed ONLY in dev/test, never in production).
 * Seeds 14 accounts (all 8 SRS roles), 6 lots (all 6 lot_types), 13 capabilities per lot,
 * gates, tariffs, 10 vehicles, 14 parking sessions, 3 reservations + capacity holds,
 * 6 wallets, 14 append-only wallet transactions, and 10 append-only audit logs.
 */
@Component
@Profile("dev")
@ConditionalOnProperty(prefix = "smartpark.seed", name = "enabled", havingValue = "true")
public class DevSeedRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DevSeedRunner.class);

    public static final UUID LOT_ALPHA_ID = UUID.fromString("11111111-1111-4111-8111-111111111111");
    public static final UUID LOT_BETA_ID = UUID.fromString("22222222-2222-4222-8222-222222222222");
    public static final UUID LOT_HORIZON_ID = UUID.fromString("33333333-3333-4333-8333-333333333333");
    public static final UUID LOT_NGHIADO_ID = UUID.fromString("44444444-4444-4444-8444-444444444444");
    public static final UUID LOT_SUNRISE_ID = UUID.fromString("55555555-5555-4555-8555-555555555555");
    public static final UUID LOT_NGO68_ID = UUID.fromString("66666666-6666-4666-8666-666666666666");

    private static final List<String> ALL_CAPABILITIES = List.of(
            "MANUAL_ENTRY", "QR_SCAN", "PHOTO_CAPTURE", "RESIDENT_MANAGEMENT",
            "MONTHLY_PASS", "GUEST_PARKING", "CASH_PAYMENT", "WALLET_PAYMENT",
            "RESERVATION", "SHIFT_MANAGEMENT", "MULTI_GATE", "ALPR", "AUTO_BARRIER"
    );

    private final JdbcTemplate jdbcTemplate;
    private final PasswordEncoder passwordEncoder;

    public DevSeedRunner(JdbcTemplate jdbcTemplate, PasswordEncoder passwordEncoder) {
        this.jdbcTemplate = jdbcTemplate;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        Long userCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM users", Long.class);
        if (userCount != null && userCount > 0) {
            return;
        }

        String defaultPasswordHash = passwordEncoder.encode("SmartPark@2026");
        String defaultTotpHash = passwordEncoder.encode("123456");

        // 14 synthetic accounts covering all 8 SRS roles
        UUID adminId = UUID.fromString("aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa");
        UUID accountantId = UUID.fromString("aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaab");
        UUID supportId = UUID.fromString("aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaac");
        UUID ownerAlphaId = UUID.fromString("bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb");
        UUID managerAlphaId = UUID.fromString("bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbc");
        UUID guardAlphaId = UUID.fromString("bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbd");
        UUID ownerBetaId = UUID.fromString("cccccccc-cccc-4ccc-8ccc-cccccccccccc");
        UUID guardBetaId = UUID.fromString("cccccccc-cccc-4ccc-8ccc-cccccccccccd");
        UUID driverAnId = UUID.fromString("dddddddd-dddd-4ddd-8ddd-dddddddddddd");
        UUID driverLanId = UUID.fromString("dddddddd-dddd-4ddd-8ddd-ddddddddddde");
        UUID driverBinhId = UUID.fromString("dddddddd-dddd-4ddd-8ddd-dddddddddddf");
        UUID driverTuanId = UUID.fromString("dddddddd-dddd-4ddd-8ddd-dddddddddd01");
        UUID driverHoaId = UUID.fromString("dddddddd-dddd-4ddd-8ddd-dddddddddd02");
        UUID driverDucId = UUID.fromString("dddddddd-dddd-4ddd-8ddd-dddddddddd03");

        jdbcTemplate.update(
                """
                INSERT INTO users (id, email, phone, smart_id, full_name, password_hash, status, phone_verified, two_fa_enabled, two_fa_secret_hash)
                VALUES
                  (?, 'admin.dev@smartpark.local', '0900000001', 'SP-ADM-0001', 'Trần Hoàng Nam', ?, 'ACTIVE', TRUE, TRUE, ?),
                  (?, 'accountant.dev@smartpark.local', '0900000011', 'SP-ACC-0001', 'Phạm Thu Hà', ?, 'ACTIVE', TRUE, TRUE, ?),
                  (?, 'support.dev@smartpark.local', '0900000012', 'SP-SUP-0001', 'Nguyễn Minh Tâm', ?, 'ACTIVE', TRUE, TRUE, ?),
                  (?, 'owner.alpha@smartpark.local', '0900000002', 'SP-OWN-0001', 'Nguyễn Văn Hùng', ?, 'ACTIVE', TRUE, FALSE, NULL),
                  (?, 'manager.alpha@smartpark.local', '0900000021', 'SP-MGR-0001', 'Đỗ Quang Huy', ?, 'ACTIVE', TRUE, FALSE, NULL),
                  (?, 'guard.alpha@smartpark.local', '0900000022', 'SP-GRD-0001', 'Vũ Văn Dũng', ?, 'ACTIVE', TRUE, FALSE, NULL),
                  (?, 'owner.beta@smartpark.local', '0900000003', 'SP-OWN-0002', 'Lê Thị Mai', ?, 'ACTIVE', TRUE, FALSE, NULL),
                  (?, 'guard.beta@smartpark.local', '0900000031', 'SP-GRD-0002', 'Bùi Hữu Phước', ?, 'ACTIVE', TRUE, FALSE, NULL),
                  (?, 'driver.dev@smartpark.local', '0900000004', 'SP-DRV-0001', 'Nguyễn Minh An', ?, 'ACTIVE', TRUE, FALSE, NULL),
                  (?, 'driver.lan@smartpark.local', '0900000041', 'SP-DRV-0002', 'Vũ Thị Lan', ?, 'ACTIVE', TRUE, FALSE, NULL),
                  (?, 'driver.binh@smartpark.local', '0900000042', 'SP-DRV-0003', 'Trần Thị Bình', ?, 'ACTIVE', TRUE, FALSE, NULL),
                  (?, 'driver.tuan@smartpark.local', '0900000043', 'SP-DRV-0004', 'Phạm Minh Tuấn', ?, 'ACTIVE', TRUE, FALSE, NULL),
                  (?, 'driver.hoa@smartpark.local', '0900000044', 'SP-DRV-0005', 'Lê Thanh Hoa', ?, 'ACTIVE', TRUE, FALSE, NULL),
                  (?, 'driver.duc@smartpark.local', '0900000045', 'SP-DRV-0006', 'Hoàng Đức Anh', ?, 'ACTIVE', TRUE, FALSE, NULL)
                """,
                adminId, defaultPasswordHash, defaultTotpHash,
                accountantId, defaultPasswordHash, defaultTotpHash,
                supportId, defaultPasswordHash, defaultTotpHash,
                ownerAlphaId, defaultPasswordHash,
                managerAlphaId, defaultPasswordHash,
                guardAlphaId, defaultPasswordHash,
                ownerBetaId, defaultPasswordHash,
                guardBetaId, defaultPasswordHash,
                driverAnId, defaultPasswordHash,
                driverLanId, defaultPasswordHash,
                driverBinhId, defaultPasswordHash,
                driverTuanId, defaultPasswordHash,
                driverHoaId, defaultPasswordHash,
                driverDucId, defaultPasswordHash
        );

        // 6 Parking Lots covering all 6 SRS lot_types
        jdbcTemplate.update(
                """
                INSERT INTO lots (id, name, address, latitude, longitude, status, lot_type, environment, operating_mode, ui_preset, config_version)
                VALUES
                  (?, 'SmartPark Cầu Giấy', '144 Xuân Thủy, Cầu Giấy, Hà Nội', 21.036900, 105.782400, 'ACTIVE', 'COMMERCIAL', 'INDOOR', 'AUTOMATED', 'STANDARD', 3),
                  (?, 'Chung cư Mini An Phát', '88 Nguyễn Trãi, Thanh Xuân, Hà Nội', 20.995100, 105.812400, 'ACTIVE', 'MINI_APARTMENT', 'INDOOR', 'MANUAL', 'LITE', 2),
                  (?, 'Hầm B1 Tòa nhà Horizon', '40 Cát Linh, Đống Đa, Hà Nội', 21.028511, 105.829722, 'ACTIVE', 'OFFICE', 'INDOOR', 'SEMI_AUTOMATED', 'STANDARD', 2),
                  (?, 'Bãi Công cộng Công viên Nghĩa Đô', '01 Nguyễn Văn Huyên, Cầu Giấy, Hà Nội', 21.041200, 105.796500, 'ACTIVE', 'PUBLIC', 'OUTDOOR', 'AUTOMATED', 'ADVANCED', 1),
                  (?, 'Khu Cư dân Sunrise Garden', '128 Minh Khai, Hai Bà Trưng, Hà Nội', 20.996300, 105.859200, 'ACTIVE', 'RESIDENTIAL', 'INDOOR', 'SEMI_AUTOMATED', 'STANDARD', 1),
                  (?, 'Nhà xe Hộ gia đình Ngõ 68', '68 Cầu Giấy, Quan Hoa, Hà Nội', 21.031500, 105.801200, 'PENDING', 'HOUSEHOLD', 'OUTDOOR', 'MANUAL', 'LITE', 1)
                """,
                LOT_ALPHA_ID, LOT_BETA_ID, LOT_HORIZON_ID, LOT_NGHIADO_ID, LOT_SUNRISE_ID, LOT_NGO68_ID
        );

        jdbcTemplate.update(
                """
                INSERT INTO user_roles (user_id, lot_id, role, status) VALUES
                  (?, NULL, 'SYS_ADMIN', 'ACTIVE'),
                  (?, NULL, 'SYS_ACCOUNTANT', 'ACTIVE'),
                  (?, NULL, 'SYS_SUPPORT', 'ACTIVE'),
                  (?, ?, 'OWNER', 'ACTIVE'),
                  (?, ?, 'OWNER', 'ACTIVE'),
                  (?, ?, 'OWNER', 'ACTIVE'),
                  (?, ?, 'MANAGER', 'ACTIVE'),
                  (?, ?, 'GUARD', 'ACTIVE'),
                  (?, ?, 'OWNER', 'ACTIVE'),
                  (?, ?, 'OWNER', 'ACTIVE'),
                  (?, ?, 'OWNER', 'ACTIVE'),
                  (?, ?, 'GUARD', 'ACTIVE'),
                  (?, NULL, 'DRIVER', 'ACTIVE'),
                  (?, NULL, 'DRIVER', 'ACTIVE'),
                  (?, NULL, 'DRIVER', 'ACTIVE'),
                  (?, NULL, 'DRIVER', 'ACTIVE'),
                  (?, NULL, 'DRIVER', 'ACTIVE'),
                  (?, NULL, 'DRIVER', 'ACTIVE')
                """,
                adminId, accountantId, supportId,
                ownerAlphaId, LOT_ALPHA_ID,
                ownerAlphaId, LOT_HORIZON_ID,
                ownerAlphaId, LOT_NGHIADO_ID,
                managerAlphaId, LOT_ALPHA_ID,
                guardAlphaId, LOT_ALPHA_ID,
                ownerBetaId, LOT_BETA_ID,
                ownerBetaId, LOT_SUNRISE_ID,
                ownerBetaId, LOT_NGO68_ID,
                guardBetaId, LOT_BETA_ID,
                driverAnId, driverLanId, driverBinhId, driverTuanId, driverHoaId, driverDucId
        );

        // Capacity snapshots by vehicle type
        jdbcTemplate.update(
                """
                INSERT INTO lot_capacities (lot_id, vehicle_type, capacity, reservation_quota) VALUES
                  (?, 'MOTORBIKE', 120, 15),
                  (?, 'CAR', 45, 8),
                  (?, 'MOTORBIKE', 60, 5),
                  (?, 'CAR', 12, 2),
                  (?, 'MOTORBIKE', 200, 20),
                  (?, 'CAR', 80, 12),
                  (?, 'MOTORBIKE', 150, 15),
                  (?, 'CAR', 60, 10),
                  (?, 'MOTORBIKE', 180, 10),
                  (?, 'CAR', 50, 5),
                  (?, 'MOTORBIKE', 40, 0)
                """,
                LOT_ALPHA_ID, LOT_ALPHA_ID,
                LOT_BETA_ID, LOT_BETA_ID,
                LOT_HORIZON_ID, LOT_HORIZON_ID,
                LOT_NGHIADO_ID, LOT_NGHIADO_ID,
                LOT_SUNRISE_ID, LOT_SUNRISE_ID,
                LOT_NGO68_ID
        );

        // Seed full 13 capabilities for all 6 lots
        seedLotCapabilities(LOT_ALPHA_ID, true, true, true, false, true, true, true, true, true, true, true, true, true);
        seedLotCapabilities(LOT_BETA_ID, true, true, true, true, true, true, true, true, false, false, false, false, false);
        seedLotCapabilities(LOT_HORIZON_ID, true, true, true, false, true, true, true, true, true, true, true, true, false);
        seedLotCapabilities(LOT_NGHIADO_ID, true, true, true, false, false, true, true, true, true, true, true, true, true);
        seedLotCapabilities(LOT_SUNRISE_ID, true, true, true, true, true, true, true, true, true, true, false, false, false);
        seedLotCapabilities(LOT_NGO68_ID, true, true, false, false, true, true, true, false, false, false, false, false, false);

        // Gates (ENTRY + EXIT for every lot)
        UUID gAlphaIn = UUID.fromString("11111111-aaaa-4111-8111-000000000001");
        UUID gAlphaOut = UUID.fromString("11111111-aaaa-4111-8111-000000000002");
        UUID gBetaIn = UUID.fromString("22222222-aaaa-4222-8222-000000000001");
        UUID gBetaOut = UUID.fromString("22222222-aaaa-4222-8222-000000000002");
        UUID gHorizonIn = UUID.fromString("33333333-aaaa-4333-8333-000000000001");
        UUID gHorizonOut = UUID.fromString("33333333-aaaa-4333-8333-000000000002");
        UUID gNghiaDoIn = UUID.fromString("44444444-aaaa-4444-8444-000000000001");
        UUID gNghiaDoOut = UUID.fromString("44444444-aaaa-4444-8444-000000000002");
        UUID gSunriseIn = UUID.fromString("55555555-aaaa-4555-8555-000000000001");
        UUID gSunriseOut = UUID.fromString("55555555-aaaa-4555-8555-000000000002");
        UUID gNgo68In = UUID.fromString("66666666-aaaa-4666-8666-000000000001");
        UUID gNgo68Out = UUID.fromString("66666666-aaaa-4666-8666-000000000002");

        jdbcTemplate.update(
                """
                INSERT INTO gates (id, lot_id, code, direction, status) VALUES
                  (?, ?, 'CG-IN-01', 'ENTRY', 'ACTIVE'),
                  (?, ?, 'CG-OUT-01', 'EXIT', 'ACTIVE'),
                  (?, ?, 'AP-IN-01', 'ENTRY', 'ACTIVE'),
                  (?, ?, 'AP-OUT-01', 'EXIT', 'ACTIVE'),
                  (?, ?, 'HZ-IN-01', 'ENTRY', 'ACTIVE'),
                  (?, ?, 'HZ-OUT-01', 'EXIT', 'ACTIVE'),
                  (?, ?, 'ND-IN-01', 'ENTRY', 'ACTIVE'),
                  (?, ?, 'ND-OUT-01', 'EXIT', 'ACTIVE'),
                  (?, ?, 'SR-IN-01', 'ENTRY', 'ACTIVE'),
                  (?, ?, 'SR-OUT-01', 'EXIT', 'ACTIVE'),
                  (?, ?, 'N68-IN-01', 'ENTRY', 'ACTIVE'),
                  (?, ?, 'N68-OUT-01', 'EXIT', 'ACTIVE')
                """,
                gAlphaIn, LOT_ALPHA_ID, gAlphaOut, LOT_ALPHA_ID,
                gBetaIn, LOT_BETA_ID, gBetaOut, LOT_BETA_ID,
                gHorizonIn, LOT_HORIZON_ID, gHorizonOut, LOT_HORIZON_ID,
                gNghiaDoIn, LOT_NGHIADO_ID, gNghiaDoOut, LOT_NGHIADO_ID,
                gSunriseIn, LOT_SUNRISE_ID, gSunriseOut, LOT_SUNRISE_ID,
                gNgo68In, LOT_NGO68_ID, gNgo68Out, LOT_NGO68_ID
        );

        // Published Tariffs
        UUID tAlphaMoto = UUID.fromString("11111111-bbbb-4111-8111-000000000001");
        UUID tAlphaCar = UUID.fromString("11111111-bbbb-4111-8111-000000000002");
        UUID tBetaMoto = UUID.fromString("22222222-bbbb-4222-8222-000000000001");
        UUID tBetaCar = UUID.fromString("22222222-bbbb-4222-8222-000000000002");
        UUID tHorizonMoto = UUID.fromString("33333333-bbbb-4333-8333-000000000001");
        UUID tHorizonCar = UUID.fromString("33333333-bbbb-4333-8333-000000000002");
        UUID tNghiaDoMoto = UUID.fromString("44444444-bbbb-4444-8444-000000000001");
        UUID tNghiaDoCar = UUID.fromString("44444444-bbbb-4444-8444-000000000002");
        UUID tSunriseMoto = UUID.fromString("55555555-bbbb-4555-8555-000000000001");
        UUID tNgo68Moto = UUID.fromString("66666666-bbbb-4666-8666-000000000001");

        jdbcTemplate.update(
                """
                INSERT INTO tariffs (id, lot_id, vehicle_type, version, status, free_minutes, daily_cap, lost_ticket_fee) VALUES
                  (?, ?, 'MOTORBIKE', 1, 'PUBLISHED', 15, 30000, 50000),
                  (?, ?, 'CAR', 1, 'PUBLISHED', 15, 150000, 200000),
                  (?, ?, 'MOTORBIKE', 1, 'PUBLISHED', 10, 20000, 40000),
                  (?, ?, 'CAR', 1, 'PUBLISHED', 10, 120000, 150000),
                  (?, ?, 'MOTORBIKE', 1, 'PUBLISHED', 15, 35000, 50000),
                  (?, ?, 'CAR', 1, 'PUBLISHED', 15, 200000, 250000),
                  (?, ?, 'MOTORBIKE', 1, 'PUBLISHED', 15, 25000, 50000),
                  (?, ?, 'CAR', 1, 'PUBLISHED', 15, 120000, 180000),
                  (?, ?, 'MOTORBIKE', 1, 'PUBLISHED', 15, 25000, 50000),
                  (?, ?, 'MOTORBIKE', 1, 'PUBLISHED', 10, 15000, 30000)
                """,
                tAlphaMoto, LOT_ALPHA_ID, tAlphaCar, LOT_ALPHA_ID,
                tBetaMoto, LOT_BETA_ID, tBetaCar, LOT_BETA_ID,
                tHorizonMoto, LOT_HORIZON_ID, tHorizonCar, LOT_HORIZON_ID,
                tNghiaDoMoto, LOT_NGHIADO_ID, tNghiaDoCar, LOT_NGHIADO_ID,
                tSunriseMoto, LOT_SUNRISE_ID, tNgo68Moto, LOT_NGO68_ID
        );

        // 10 Vehicles belonging to our 6 drivers
        UUID vAnMoto = UUID.fromString("eeee1111-1111-4111-8111-000000000001");
        UUID vAnCar = UUID.fromString("eeee1111-1111-4111-8111-000000000002");
        UUID vLanCar = UUID.fromString("eeee2222-2222-4222-8222-000000000001");
        UUID vBinhMoto = UUID.fromString("eeee3333-3333-4333-8333-000000000001");
        UUID vBinhCar = UUID.fromString("eeee3333-3333-4333-8333-000000000002");
        UUID vTuanMoto = UUID.fromString("eeee4444-4444-4444-8444-000000000001");
        UUID vHoaMoto = UUID.fromString("eeee5555-5555-4555-8555-000000000001");
        UUID vDucCar = UUID.fromString("eeee6666-6666-4666-8666-000000000001");
        UUID vDucMoto = UUID.fromString("eeee6666-6666-4666-8666-000000000002");
        UUID vLanMoto = UUID.fromString("eeee2222-2222-4222-8222-000000000002");

        jdbcTemplate.update(
                """
                INSERT INTO vehicles (id, owner_user_id, plate_normalized, vehicle_type, is_verified, theft_locked) VALUES
                  (?, ?, '29B112345', 'MOTORBIKE', TRUE, FALSE),
                  (?, ?, '30H88219', 'CAR', TRUE, FALSE),
                  (?, ?, '30G45678', 'CAR', FALSE, FALSE),
                  (?, ?, '29D288910', 'MOTORBIKE', TRUE, FALSE),
                  (?, ?, '30K90123', 'CAR', TRUE, FALSE),
                  (?, ?, '29E155201', 'MOTORBIKE', FALSE, FALSE),
                  (?, ?, '29C177412', 'MOTORBIKE', TRUE, FALSE),
                  (?, ?, '30F33219', 'CAR', TRUE, FALSE),
                  (?, ?, '29H244510', 'MOTORBIKE', TRUE, FALSE),
                  (?, ?, '29X167890', 'MOTORBIKE', TRUE, FALSE)
                """,
                vAnMoto, driverAnId, vAnCar, driverAnId,
                vLanCar, driverLanId,
                vBinhMoto, driverBinhId, vBinhCar, driverBinhId,
                vTuanMoto, driverTuanId,
                vHoaMoto, driverHoaId,
                vDucCar, driverDucId, vDucMoto, driverDucId,
                vLanMoto, driverLanId
        );

        // 6 Wallets (mix of ACTIVE, OVERDUE, SUSPENDED postpaid accounts for S15 & Go Wallet)
        UUID wAnId = UUID.fromString("ffff1111-1111-4111-8111-000000000001");
        UUID wLanId = UUID.fromString("ffff2222-2222-4222-8222-000000000001");
        UUID wBinhId = UUID.fromString("ffff3333-3333-4333-8333-000000000001");
        UUID wTuanId = UUID.fromString("ffff4444-4444-4444-8444-000000000001");
        UUID wHoaId = UUID.fromString("ffff5555-5555-4555-8555-000000000001");
        UUID wDucId = UUID.fromString("ffff6666-6666-4666-8666-000000000001");

        Instant now = Instant.now();
        jdbcTemplate.update(
                """
                INSERT INTO wallets (id, user_id, main_balance, bonus_balance, one_tap_enabled, credit_enabled, credit_limit, credit_used, credit_status, credit_due_at)
                VALUES
                  (?, ?, 450000, 25000, TRUE, TRUE, 500000, 0, 'ACTIVE', ?),
                  (?, ?, 180000, 10000, TRUE, TRUE, 1000000, 145000, 'ACTIVE', ?),
                  (?, ?, 620000, 35000, TRUE, TRUE, 500000, 0, 'ACTIVE', ?),
                  (?, ?, 35000, 0, FALSE, TRUE, 500000, 420000, 'OVERDUE', ?),
                  (?, ?, 12000, 0, FALSE, TRUE, 300000, 350000, 'SUSPENDED', ?),
                  (?, ?, 1250000, 50000, TRUE, TRUE, 2000000, 85000, 'ACTIVE', ?)
                """,
                wAnId, driverAnId, Timestamp.from(now.plus(12, ChronoUnit.DAYS)),
                wLanId, driverLanId, Timestamp.from(now.plus(8, ChronoUnit.DAYS)),
                wBinhId, driverBinhId, Timestamp.from(now.plus(20, ChronoUnit.DAYS)),
                wTuanId, driverTuanId, Timestamp.from(now.minus(6, ChronoUnit.DAYS)),
                wHoaId, driverHoaId, Timestamp.from(now.minus(14, ChronoUnit.DAYS)),
                wDucId, driverDucId, Timestamp.from(now.plus(15, ChronoUnit.DAYS))
        );

        // Append-only Wallet Transactions (ledger history)
        jdbcTemplate.update(
                """
                INSERT INTO wallet_transactions (wallet_id, balance_type, type, delta, balance_after, entry_key, created_at) VALUES
                  (?, 'MAIN', 'TOPUP', 500000, 500000, 'seed-an-topup-1', ?),
                  (?, 'BONUS', 'TOPUP_BONUS', 25000, 25000, 'seed-an-bonus-1', ?),
                  (?, 'MAIN', 'PARKING_FEE', -25000, 475000, 'seed-an-fee-1', ?),
                  (?, 'MAIN', 'PARKING_FEE', -25000, 450000, 'seed-an-fee-2', ?),
                  (?, 'MAIN', 'TOPUP', 200000, 200000, 'seed-lan-topup-1', ?),
                  (?, 'MAIN', 'PARKING_FEE', -20000, 180000, 'seed-lan-fee-1', ?),
                  (?, 'CREDIT', 'POSTPAID_CHARGE', 145000, 145000, 'seed-lan-credit-1', ?),
                  (?, 'MAIN', 'TOPUP', 650000, 650000, 'seed-binh-topup-1', ?),
                  (?, 'MAIN', 'PARKING_FEE', -30000, 620000, 'seed-binh-fee-1', ?),
                  (?, 'CREDIT', 'POSTPAID_CHARGE', 420000, 420000, 'seed-tuan-credit-1', ?),
                  (?, 'CREDIT', 'POSTPAID_CHARGE', 350000, 350000, 'seed-hoa-credit-1', ?),
                  (?, 'MAIN', 'TOPUP', 1300000, 1300000, 'seed-duc-topup-1', ?),
                  (?, 'MAIN', 'PARKING_FEE', -50000, 1250000, 'seed-duc-fee-1', ?),
                  (?, 'CREDIT', 'POSTPAID_CHARGE', 85000, 85000, 'seed-duc-credit-1', ?)
                """,
                wAnId, Timestamp.from(now.minus(5, ChronoUnit.DAYS)),
                wAnId, Timestamp.from(now.minus(5, ChronoUnit.DAYS)),
                wAnId, Timestamp.from(now.minus(2, ChronoUnit.DAYS)),
                wAnId, Timestamp.from(now.minus(1, ChronoUnit.DAYS)),
                wLanId, Timestamp.from(now.minus(4, ChronoUnit.DAYS)),
                wLanId, Timestamp.from(now.minus(2, ChronoUnit.DAYS)),
                wLanId, Timestamp.from(now.minus(1, ChronoUnit.DAYS)),
                wBinhId, Timestamp.from(now.minus(3, ChronoUnit.DAYS)),
                wBinhId, Timestamp.from(now.minus(1, ChronoUnit.DAYS)),
                wTuanId, Timestamp.from(now.minus(10, ChronoUnit.DAYS)),
                wHoaId, Timestamp.from(now.minus(18, ChronoUnit.DAYS)),
                wDucId, Timestamp.from(now.minus(6, ChronoUnit.DAYS)),
                wDucId, Timestamp.from(now.minus(1, ChronoUnit.DAYS)),
                wDucId, Timestamp.from(now.minus(12, ChronoUnit.HOURS))
        );

        // 3 Active Reservations + 3 HELD Capacity Holds (shows live held > 0)
        UUID res1 = UUID.fromString("aaaa1111-1111-4111-8111-000000000001");
        UUID res2 = UUID.fromString("aaaa2222-2222-4222-8222-000000000002");
        UUID res3 = UUID.fromString("aaaa3333-3333-4333-8333-000000000003");
        jdbcTemplate.update(
                """
                INSERT INTO reservations (id, lot_id, user_id, vehicle_id, arrival_at, hold_until, status, vehicle_type) VALUES
                  (?, ?, ?, ?, ?, ?, 'CONFIRMED', 'CAR'),
                  (?, ?, ?, ?, ?, ?, 'CONFIRMED', 'MOTORBIKE'),
                  (?, ?, ?, ?, ?, ?, 'CONFIRMED', 'CAR')
                """,
                res1, LOT_ALPHA_ID, driverAnId, vAnCar, Timestamp.from(now.plus(30, ChronoUnit.MINUTES)), Timestamp.from(now.plus(90, ChronoUnit.MINUTES)),
                res2, LOT_HORIZON_ID, driverDucId, vDucMoto, Timestamp.from(now.plus(20, ChronoUnit.MINUTES)), Timestamp.from(now.plus(80, ChronoUnit.MINUTES)),
                res3, LOT_NGHIADO_ID, driverBinhId, vBinhCar, Timestamp.from(now.plus(45, ChronoUnit.MINUTES)), Timestamp.from(now.plus(120, ChronoUnit.MINUTES))
        );

        jdbcTemplate.update(
                """
                INSERT INTO capacity_holds (lot_id, vehicle_type, reservation_id, status, expires_at) VALUES
                  (?, 'CAR', ?, 'HELD', ?),
                  (?, 'MOTORBIKE', ?, 'HELD', ?),
                  (?, 'CAR', ?, 'HELD', ?)
                """,
                LOT_ALPHA_ID, res1, Timestamp.from(now.plus(90, ChronoUnit.MINUTES)),
                LOT_HORIZON_ID, res2, Timestamp.from(now.plus(80, ChronoUnit.MINUTES)),
                LOT_NGHIADO_ID, res3, Timestamp.from(now.plus(120, ChronoUnit.MINUTES))
        );

        // 14 Parking Sessions (unique active plates, covering ACTIVE / AWAITING_PAYMENT / PAID / COMPLETED / EXCEPTION)
        jdbcTemplate.update(
                """
                INSERT INTO parking_sessions
                  (lot_id, user_id, vehicle_id, plate_normalized, entry_gate_id, exit_gate_id, tariff_id, status, entry_at, paid_at, exit_at, base_fee, total_fee, vehicle_type, parking_note)
                VALUES
                  -- Open sessions at SmartPark Cầu Giấy (LOT_ALPHA_ID)
                  (?, ?, ?, '29B112345', ?, NULL, ?, 'ACTIVE', ?, NULL, NULL, 25000, 25000, 'MOTORBIKE', 'Tầng hầm B1 gần cột C04'),
                  (?, ?, ?, '30G45678', ?, NULL, ?, 'PAID', ?, ?, NULL, 45000, 45000, 'CAR', 'Đã thanh toán ví — chờ qua barrier'),
                  (?, NULL, NULL, '29K199821', ?, NULL, ?, 'AWAITING_PAYMENT', ?, NULL, NULL, 15000, 15000, 'MOTORBIKE', 'Khách vãng lai cổng 1'),
                  (?, ?, ?, '30F33219', ?, NULL, ?, 'ACTIVE', ?, NULL, NULL, 35000, 35000, 'CAR', 'Gửi xe làm việc ca chiều'),
                  -- Open sessions at Chung cư Mini An Phát (LOT_BETA_ID)
                  (?, ?, ?, '29D288910', ?, NULL, ?, 'ACTIVE', ?, NULL, NULL, 0, 0, 'MOTORBIKE', 'Cư dân P.405 (Vé tháng)'),
                  (?, NULL, NULL, '29M177612', ?, NULL, ?, 'PAID', ?, ?, NULL, 10000, 10000, 'MOTORBIKE', 'Khách thăm cư dân đã trả tiền mặt'),
                  -- Open sessions at Hầm B1 Horizon (LOT_HORIZON_ID)
                  (?, ?, ?, '30K90123', ?, NULL, ?, 'ACTIVE', ?, NULL, NULL, 60000, 60000, 'CAR', 'Họp đối tác tầng 12'),
                  (?, ?, ?, '29E155201', ?, NULL, ?, 'EXCEPTION', ?, NULL, NULL, 50000, 50000, 'MOTORBIKE', 'Ngoại lệ: ALPR mờ biển số, chờ đối soát'),
                  -- Open sessions at Công viên Nghĩa Đô (LOT_NGHIADO_ID) & Sunrise & Ngõ 68
                  (?, ?, ?, '29C177412', ?, NULL, ?, 'ACTIVE', ?, NULL, NULL, 10000, 10000, 'MOTORBIKE', 'Gửi xe đi dạo công viên'),
                  (?, ?, ?, '29H244510', ?, NULL, ?, 'ACTIVE', ?, NULL, NULL, 15000, 15000, 'MOTORBIKE', 'Cư dân tháp B'),
                  (?, ?, ?, '29X167890', ?, NULL, ?, 'PAID', ?, ?, NULL, 10000, 10000, 'MOTORBIKE', 'Đã thu tiền mặt, chờ mở cửa'),
                  -- Completed historical sessions (for revenue & history analytics)
                  (?, ?, ?, '29B112345', ?, ?, ?, 'COMPLETED', ?, ?, ?, 25000, 25000, 'MOTORBIKE', 'Hoàn tất xuất bãi bình thường'),
                  (?, ?, ?, '30H88219', ?, ?, ?, 'COMPLETED', ?, ?, ?, 90000, 90000, 'CAR', 'Thanh toán Auto-Pay ví SmartPark'),
                  (?, ?, ?, '30F33219', ?, ?, ?, 'COMPLETED', ?, ?, ?, 120000, 120000, 'CAR', 'Hoàn tất xuất bãi cổng tự động')
                """,
                LOT_ALPHA_ID, driverAnId, vAnMoto, gAlphaIn, tAlphaMoto, Timestamp.from(now.minus(95, ChronoUnit.MINUTES)),
                LOT_ALPHA_ID, driverLanId, vLanCar, gAlphaIn, tAlphaCar, Timestamp.from(now.minus(130, ChronoUnit.MINUTES)), Timestamp.from(now.minus(4, ChronoUnit.MINUTES)),
                LOT_ALPHA_ID, gAlphaIn, tAlphaMoto, Timestamp.from(now.minus(65, ChronoUnit.MINUTES)),
                LOT_ALPHA_ID, driverDucId, vDucCar, gAlphaIn, tAlphaCar, Timestamp.from(now.minus(40, ChronoUnit.MINUTES)),
                LOT_BETA_ID, driverBinhId, vBinhMoto, gBetaIn, tBetaMoto, Timestamp.from(now.minus(210, ChronoUnit.MINUTES)),
                LOT_BETA_ID, gBetaIn, tBetaMoto, Timestamp.from(now.minus(85, ChronoUnit.MINUTES)), Timestamp.from(now.minus(3, ChronoUnit.MINUTES)),
                LOT_HORIZON_ID, driverBinhId, vBinhCar, gHorizonIn, tHorizonCar, Timestamp.from(now.minus(150, ChronoUnit.MINUTES)),
                LOT_HORIZON_ID, driverTuanId, vTuanMoto, gHorizonIn, tHorizonMoto, Timestamp.from(now.minus(110, ChronoUnit.MINUTES)),
                LOT_NGHIADO_ID, driverHoaId, vHoaMoto, gNghiaDoIn, tNghiaDoMoto, Timestamp.from(now.minus(50, ChronoUnit.MINUTES)),
                LOT_SUNRISE_ID, driverDucId, vDucMoto, gSunriseIn, tSunriseMoto, Timestamp.from(now.minus(180, ChronoUnit.MINUTES)),
                LOT_NGO68_ID, driverLanId, vLanMoto, gNgo68In, tNgo68Moto, Timestamp.from(now.minus(35, ChronoUnit.MINUTES)), Timestamp.from(now.minus(2, ChronoUnit.MINUTES)),
                LOT_ALPHA_ID, driverAnId, vAnMoto, gAlphaIn, gAlphaOut, tAlphaMoto, Timestamp.from(now.minus(26, ChronoUnit.HOURS)), Timestamp.from(now.minus(24, ChronoUnit.HOURS)), Timestamp.from(now.minus(24, ChronoUnit.HOURS)),
                LOT_HORIZON_ID, driverAnId, vAnCar, gHorizonIn, gHorizonOut, tHorizonCar, Timestamp.from(now.minus(30, ChronoUnit.HOURS)), Timestamp.from(now.minus(27, ChronoUnit.HOURS)), Timestamp.from(now.minus(27, ChronoUnit.HOURS)),
                LOT_NGHIADO_ID, driverDucId, vDucCar, gNghiaDoIn, gNghiaDoOut, tNghiaDoCar, Timestamp.from(now.minus(20, ChronoUnit.HOURS)), Timestamp.from(now.minus(18, ChronoUnit.HOURS)), Timestamp.from(now.minus(18, ChronoUnit.HOURS))
        );

        // 10 Append-only Audit Logs for Control S14 /security
        jdbcTemplate.update(
                """
                INSERT INTO audit_logs (actor_id, lot_id, action, entity_type, entity_id, reason, request_id, created_at) VALUES
                  (?, ?, 'PLATFORM_LOT_CAPABILITIES_UPDATED', 'LOT', ?, 'Phê duyệt kích hoạt ALPR và Barrier tự động cho SmartPark Cầu Giấy', ?, ?),
                  (?, ?, 'LOT_CAPABILITIES_UPDATED', 'LOT', ?, 'Bật tính năng quản lý cư dân và giao diện tinh gọn cho Chung cư Mini An Phát', ?, ?),
                  (?, NULL, 'POSTPAID_LIMIT_UPDATED', 'WALLET', ?, 'Tăng hạn mức ví trả sau lên 2.000.000đ cho khách hàng thân thiết Hoàng Đức Anh', ?, ?),
                  (?, NULL, 'POSTPAID_ACCOUNT_SUSPENDED', 'WALLET', ?, 'Tạm khóa ví trả sau quá hạn 14 ngày (Lê Thanh Hoa) — giữ nguyên công nợ 350.000đ', ?, ?),
                  (?, ?, 'CAPACITY_ADJUSTED', 'LOT', ?, 'Mở rộng khu tầng hầm B2 thêm 20 chỗ ô tô giờ cao điểm', ?, ?),
                  (?, ?, 'GATE_EXCEPTION_LOGGED', 'PARKING_SESSION', ?, 'Ghi nhận biển số mờ 29E155201 tại Hầm B1 Horizon chờ đối soát', ?, ?),
                  (?, NULL, 'KYC_PARTNER_APPROVED', 'LOT', ?, 'Phê duyệt hồ sơ đối tác Nhà xe Hộ gia đình Ngõ 68 chế độ Thủ công', ?, ?),
                  (?, ?, 'TARIFF_PUBLISHED', 'LOT', ?, 'Ban hành biểu phí mùa đông 2026 cho Bãi Công viên Nghĩa Đô', ?, ?)
                """,
                adminId, LOT_ALPHA_ID, LOT_ALPHA_ID, UUID.randomUUID(), Timestamp.from(now.minus(12, ChronoUnit.HOURS)),
                ownerBetaId, LOT_BETA_ID, LOT_BETA_ID, UUID.randomUUID(), Timestamp.from(now.minus(10, ChronoUnit.HOURS)),
                adminId, wDucId, UUID.randomUUID(), Timestamp.from(now.minus(8, ChronoUnit.HOURS)),
                adminId, wHoaId, UUID.randomUUID(), Timestamp.from(now.minus(6, ChronoUnit.HOURS)),
                ownerAlphaId, LOT_HORIZON_ID, LOT_HORIZON_ID, UUID.randomUUID(), Timestamp.from(now.minus(5, ChronoUnit.HOURS)),
                guardAlphaId, LOT_HORIZON_ID, LOT_HORIZON_ID, UUID.randomUUID(), Timestamp.from(now.minus(2, ChronoUnit.HOURS)),
                adminId, LOT_NGO68_ID, UUID.randomUUID(), Timestamp.from(now.minus(90, ChronoUnit.MINUTES)),
                ownerAlphaId, LOT_NGHIADO_ID, LOT_NGHIADO_ID, UUID.randomUUID(), Timestamp.from(now.minus(45, ChronoUnit.MINUTES))
        );

        // Pass plans / Services for Partner /services
        UUID planAlphaMoto = UUID.fromString("77771111-1111-4111-8111-000000000001");
        UUID planAlphaCar = UUID.fromString("77771111-1111-4111-8111-000000000002");
        UUID planAlphaWash = UUID.fromString("77771111-1111-4111-8111-000000000003");
        UUID planBetaMoto = UUID.fromString("77772222-2222-4222-8222-000000000001");
        UUID planBetaCar = UUID.fromString("77772222-2222-4222-8222-000000000002");

        jdbcTemplate.update(
                """
                INSERT INTO pass_plans (id, lot_id, name, vehicle_type, price, valid_days, active) VALUES
                  (?, ?, 'Vé tháng xe máy tiêu chuẩn', 'MOTORBIKE', 120000, 30, TRUE),
                  (?, ?, 'Vé tháng ô tô tầng hầm B1', 'CAR', 1500000, 30, TRUE),
                  (?, ?, 'Gói gửi xe + rửa xe định kỳ', 'MOTORBIKE', 220000, 30, TRUE),
                  (?, ?, 'Vé tháng xe máy cư dân An Phát', 'MOTORBIKE', 120000, 30, TRUE),
                  (?, ?, 'Vé tháng ô tô cư dân An Phát', 'CAR', 1200000, 30, TRUE)
                """,
                planAlphaMoto, LOT_ALPHA_ID,
                planAlphaCar, LOT_ALPHA_ID,
                planAlphaWash, LOT_ALPHA_ID,
                planBetaMoto, LOT_BETA_ID,
                planBetaCar, LOT_BETA_ID
        );

        // Residential units, profiles, vehicle links, monthly passes & billing items for Partner /residents
        UUID unit302 = UUID.fromString("88881111-1111-4111-8111-000000000302");
        UUID unit405 = UUID.fromString("88881111-1111-4111-8111-000000000405");
        UUID unit501 = UUID.fromString("88881111-1111-4111-8111-000000000501");
        UUID unitB201 = UUID.fromString("88882222-2222-4222-8222-000000000201");

        jdbcTemplate.update(
                """
                INSERT INTO residential_units (id, lot_id, code, vehicle_quota, status) VALUES
                  (?, ?, 'P.302', 2, 'ACTIVE'),
                  (?, ?, 'P.405', 2, 'ACTIVE'),
                  (?, ?, 'P.501', 2, 'ACTIVE'),
                  (?, ?, 'P.201', 2, 'ACTIVE')
                """,
                unit302, LOT_ALPHA_ID,
                unit405, LOT_ALPHA_ID,
                unit501, LOT_ALPHA_ID,
                unitB201, LOT_BETA_ID
        );

        UUID resProfAn = UUID.fromString("8888aaaa-1111-4111-8111-000000000302");
        UUID resProfBao = UUID.fromString("8888aaaa-1111-4111-8111-000000000405");
        UUID resProfHuong = UUID.fromString("8888aaaa-1111-4111-8111-000000000501");
        UUID resProfBinh = UUID.fromString("8888bbbb-2222-4222-8222-000000000201");

        jdbcTemplate.update(
                """
                INSERT INTO resident_profiles (id, lot_id, user_id, display_name, status) VALUES
                  (?, ?, ?, 'Nguyễn Minh An', 'ACTIVE'),
                  (?, ?, NULL, 'Trần Quốc Bảo', 'ACTIVE'),
                  (?, ?, ?, 'Lê Thu Hương', 'ACTIVE'),
                  (?, ?, ?, 'Trần Thị Bình', 'ACTIVE')
                """,
                resProfAn, LOT_ALPHA_ID, driverAnId,
                resProfBao, LOT_ALPHA_ID,
                resProfHuong, LOT_ALPHA_ID, driverHoaId,
                resProfBinh, LOT_BETA_ID, driverBinhId
        );

        jdbcTemplate.update(
                """
                INSERT INTO resident_unit_memberships (lot_id, resident_id, unit_id, status) VALUES
                  (?, ?, ?, 'ACTIVE'),
                  (?, ?, ?, 'ACTIVE'),
                  (?, ?, ?, 'ACTIVE'),
                  (?, ?, ?, 'ACTIVE')
                """,
                LOT_ALPHA_ID, resProfAn, unit302,
                LOT_ALPHA_ID, resProfBao, unit405,
                LOT_ALPHA_ID, resProfHuong, unit501,
                LOT_BETA_ID, resProfBinh, unitB201
        );

        UUID rvl302 = UUID.fromString("8888cccc-1111-4111-8111-000000000302");
        UUID rvl405 = UUID.fromString("8888cccc-1111-4111-8111-000000000405");
        UUID rvl501 = UUID.fromString("8888cccc-1111-4111-8111-000000000501");
        UUID rvl201 = UUID.fromString("8888dddd-2222-4222-8222-000000000201");

        jdbcTemplate.update(
                """
                INSERT INTO resident_vehicle_links (id, lot_id, resident_id, unit_id, vehicle_id, plate_normalized, vehicle_type, status) VALUES
                  (?, ?, ?, ?, ?, '29B112345', 'MOTORBIKE', 'ACTIVE'),
                  (?, ?, ?, ?, NULL, '29E199901', 'MOTORBIKE', 'ACTIVE'),
                  (?, ?, ?, ?, ?, '30H45678', 'CAR', 'ACTIVE'),
                  (?, ?, ?, ?, ?, '29D288910', 'MOTORBIKE', 'ACTIVE')
                """,
                rvl302, LOT_ALPHA_ID, resProfAn, unit302, vAnMoto,
                rvl405, LOT_ALPHA_ID, resProfBao, unit405,
                rvl501, LOT_ALPHA_ID, resProfHuong, unit501, vLanCar,
                rvl201, LOT_BETA_ID, resProfBinh, unitB201, vBinhMoto
        );

        UUID mp302 = UUID.fromString("8888eeee-1111-4111-8111-000000000302");
        UUID mp405 = UUID.fromString("8888eeee-1111-4111-8111-000000000405");
        UUID mp501 = UUID.fromString("8888eeee-1111-4111-8111-000000000501");
        UUID mp201 = UUID.fromString("8888ffff-2222-4222-8222-000000000201");

        jdbcTemplate.update(
                """
                INSERT INTO monthly_passes (id, plan_id, user_id, vehicle_id, lot_id, valid_from, valid_until, status, resident_vehicle_link_id) VALUES
                  (?, ?, ?, ?, ?, ?, ?, 'ACTIVE', ?),
                  (?, ?, NULL, NULL, ?, ?, ?, 'ACTIVE', ?),
                  (?, ?, ?, ?, ?, ?, ?, 'ACTIVE', ?),
                  (?, ?, ?, ?, ?, ?, ?, 'ACTIVE', ?)
                """,
                mp302, planAlphaMoto, driverAnId, vAnMoto, LOT_ALPHA_ID, Timestamp.from(now.minus(10, ChronoUnit.DAYS)), Timestamp.from(now.plus(20, ChronoUnit.DAYS)), rvl302,
                mp405, planAlphaMoto, LOT_ALPHA_ID, Timestamp.from(now.minus(10, ChronoUnit.DAYS)), Timestamp.from(now.plus(20, ChronoUnit.DAYS)), rvl405,
                mp501, planAlphaCar, driverHoaId, vLanCar, LOT_ALPHA_ID, Timestamp.from(now.minus(10, ChronoUnit.DAYS)), Timestamp.from(now.plus(20, ChronoUnit.DAYS)), rvl501,
                mp201, planBetaMoto, driverBinhId, vBinhMoto, LOT_BETA_ID, Timestamp.from(now.minus(10, ChronoUnit.DAYS)), Timestamp.from(now.plus(20, ChronoUnit.DAYS)), rvl201
        );

        jdbcTemplate.update(
                """
                INSERT INTO resident_billing_items (lot_id, monthly_pass_id, period_start, period_end, amount_vnd, status) VALUES
                  (?, ?, DATE '2026-12-01', DATE '2026-12-31', 120000, 'PAID'),
                  (?, ?, DATE '2026-12-01', DATE '2026-12-31', 120000, 'OPEN'),
                  (?, ?, DATE '2026-12-01', DATE '2026-12-31', 1500000, 'PAID'),
                  (?, ?, DATE '2026-12-01', DATE '2026-12-31', 120000, 'OPEN')
                """,
                LOT_ALPHA_ID, mp302,
                LOT_ALPHA_ID, mp405,
                LOT_ALPHA_ID, mp501,
                LOT_BETA_ID, mp201
        );

        // Initial platform maintenance setting in system_settings (S47)
        jdbcTemplate.update(
                """
                INSERT INTO system_settings (key, version, value, changed_by)
                VALUES ('PLATFORM_MAINTENANCE', 1, '{"enabled":false,"reason":"Khởi tạo vận hành bình thường"}'::jsonb, ?)
                """,
                adminId
        );

        log.info("Seeded rich synthetic SmartPark dev dataset: 14 users (8 roles), 6 lots (6 types), 10 vehicles, 14 sessions, 3 holds, 6 wallets, 14 ledger txns, 5 pass plans, 4 residential units, 8 audit logs");
    }

    private void seedLotCapabilities(UUID lotId, boolean... flags) {
        for (int i = 0; i < ALL_CAPABILITIES.size(); i++) {
            jdbcTemplate.update(
                    "INSERT INTO lot_capabilities (lot_id, capability, enabled) VALUES (?, ?, ?)",
                    lotId,
                    ALL_CAPABILITIES.get(i),
                    flags[i]
            );
        }
    }
}
