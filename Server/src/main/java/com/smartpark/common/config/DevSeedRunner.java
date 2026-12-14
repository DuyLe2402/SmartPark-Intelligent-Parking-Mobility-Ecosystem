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

import java.util.UUID;

/**
 * Synthetic dev-only seed data (SRS BE-02: seed ONLY in dev/test, never in production).
 */
@Component
@Profile("dev")
@ConditionalOnProperty(prefix = "smartpark.seed", name = "enabled", havingValue = "true")
public class DevSeedRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DevSeedRunner.class);

    public static final UUID LOT_ALPHA_ID = UUID.fromString("11111111-1111-4111-8111-111111111111");
    public static final UUID LOT_BETA_ID = UUID.fromString("22222222-2222-4222-8222-222222222222");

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

        UUID adminId = UUID.fromString("aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa");
        UUID ownerAlphaId = UUID.fromString("bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb");
        UUID ownerBetaId = UUID.fromString("cccccccc-cccc-4ccc-8ccc-cccccccccccc");
        UUID driverId = UUID.fromString("dddddddd-dddd-4ddd-8ddd-dddddddddddd");

        jdbcTemplate.update(
                """
                INSERT INTO users (id, email, phone, smart_id, full_name, password_hash, status, phone_verified, two_fa_enabled, two_fa_secret_hash)
                VALUES
                  (?, 'admin.dev@smartpark.local', '0900000001', 'SP-ADM-0001', 'Quản trị Hệ thống (Dev)', ?, 'ACTIVE', TRUE, TRUE, ?),
                  (?, 'owner.alpha@smartpark.local', '0900000002', 'SP-OWN-0001', 'Chủ bãi Alpha (Dev)', ?, 'ACTIVE', TRUE, FALSE, NULL),
                  (?, 'owner.beta@smartpark.local', '0900000003', 'SP-OWN-0002', 'Chủ bãi Beta (Dev)', ?, 'ACTIVE', TRUE, FALSE, NULL),
                  (?, 'driver.dev@smartpark.local', '0900000004', 'SP-DRV-0001', 'Tài xế Minh (Dev)', ?, 'ACTIVE', TRUE, FALSE, NULL)
                """,
                adminId, defaultPasswordHash, defaultTotpHash,
                ownerAlphaId, defaultPasswordHash,
                ownerBetaId, defaultPasswordHash,
                driverId, defaultPasswordHash
        );

        jdbcTemplate.update(
                """
                INSERT INTO lots (id, name, address, latitude, longitude, status, lot_type, environment, operating_mode, ui_preset)
                VALUES
                  (?, 'Bãi xe Trung tâm Alpha', '01 Lê Lợi, Quận 1, TP.HCM', 10.776889, 106.700806, 'ACTIVE', 'COMMERCIAL', 'INDOOR', 'SEMI_AUTOMATED', 'STANDARD'),
                  (?, 'Bãi xe Chung cư Beta', '88 Nguyễn Trãi, Thanh Xuân, Hà Nội', 20.995100, 105.812400, 'ACTIVE', 'RESIDENTIAL', 'INDOOR', 'MANUAL', 'LITE')
                """,
                LOT_ALPHA_ID, LOT_BETA_ID
        );

        jdbcTemplate.update(
                """
                INSERT INTO user_roles (user_id, lot_id, role, status) VALUES
                  (?, NULL, 'SYS_ADMIN', 'ACTIVE'),
                  (?, ?, 'OWNER', 'ACTIVE'),
                  (?, ?, 'OWNER', 'ACTIVE'),
                  (?, NULL, 'DRIVER', 'ACTIVE')
                """,
                adminId, ownerAlphaId, LOT_ALPHA_ID, ownerBetaId, LOT_BETA_ID, driverId
        );

        jdbcTemplate.update(
                """
                INSERT INTO lot_capacities (lot_id, vehicle_type, capacity, reservation_quota) VALUES
                  (?, 'MOTORBIKE', 200, 20),
                  (?, 'CAR', 80, 10),
                  (?, 'MOTORBIKE', 120, 0)
                """,
                LOT_ALPHA_ID, LOT_ALPHA_ID, LOT_BETA_ID
        );

        jdbcTemplate.update(
                """
                INSERT INTO lot_capabilities (lot_id, capability, enabled) VALUES
                  (?, 'MANUAL_ENTRY', TRUE),
                  (?, 'QR_SCAN', TRUE),
                  (?, 'CASH_PAYMENT', TRUE),
                  (?, 'WALLET_PAYMENT', TRUE),
                  (?, 'MANUAL_ENTRY', TRUE),
                  (?, 'RESIDENT_MANAGEMENT', TRUE),
                  (?, 'CASH_PAYMENT', TRUE)
                """,
                LOT_ALPHA_ID, LOT_ALPHA_ID, LOT_ALPHA_ID, LOT_ALPHA_ID,
                LOT_BETA_ID, LOT_BETA_ID, LOT_BETA_ID
        );

        jdbcTemplate.update(
                """
                INSERT INTO wallets (user_id, main_balance, bonus_balance, credit_enabled, credit_limit, credit_status)
                VALUES (?, 250000, 20000, TRUE, 500000, 'ACTIVE')
                """,
                driverId
        );

        log.info("Seeded synthetic SmartPark dev accounts and 2 demo lots (Alpha & Beta)");
    }
}
