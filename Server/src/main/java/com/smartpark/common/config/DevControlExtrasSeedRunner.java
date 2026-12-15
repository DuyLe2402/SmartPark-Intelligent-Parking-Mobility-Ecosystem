package com.smartpark.common.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/**
 * Idempotent secondary dev-only seeder for full Control Center tables:
 * devices, operation_incidents, support_tickets, promotions, loyalty_accounts,
 * settlements, and versioned system_settings (PAYMENT_CONFIG, PLATFORM_POLICIES).
 */
@Component
@Order(20)
@Profile("dev")
@ConditionalOnProperty(prefix = "smartpark.seed", name = "enabled", havingValue = "true")
public class DevControlExtrasSeedRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DevControlExtrasSeedRunner.class);

    private final JdbcTemplate jdbcTemplate;

    public DevControlExtrasSeedRunner(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        Long userCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM users", Long.class);
        if (userCount == null || userCount == 0) {
            return;
        }
        UUID adminId = UUID.fromString("aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa");
        UUID supportId = UUID.fromString("aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaac");
        UUID driverAnId = UUID.fromString("dddddddd-dddd-4ddd-8ddd-dddddddddddd");
        UUID driverLanId = UUID.fromString("dddddddd-dddd-4ddd-8ddd-ddddddddddde");
        UUID driverBinhId = UUID.fromString("dddddddd-dddd-4ddd-8ddd-dddddddddddf");
        UUID driverTuanId = UUID.fromString("dddddddd-dddd-4ddd-8ddd-dddddddddd01");
        UUID driverHoaId = UUID.fromString("dddddddd-dddd-4ddd-8ddd-dddddddddd02");
        UUID driverDucId = UUID.fromString("dddddddd-dddd-4ddd-8ddd-dddddddddd03");
        Instant now = Instant.now();

        Long deviceCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM devices", Long.class);
        if (deviceCount == null || deviceCount == 0) {
            UUID devHzCam = UUID.fromString("99993333-3333-4333-8333-000000000001");
            jdbcTemplate.update(
                    """
                    INSERT INTO devices (id, lot_id, name, connection_type, stream_url, api_key_hash, status, last_seen_at) VALUES
                      ('99991111-1111-4111-8111-000000000001', ?, 'CAM-CG-IN01 (ALPR Làn vào 01)', 'ALPR_CAMERA', 'rtsp://10.0.1.11/in01', 'hash-cam-cg-in01', 'ACTIVE', ?),
                      ('99991111-1111-4111-8111-000000000002', ?, 'BAR-CG-OUT01 (Barrier Làn ra 01)', 'BARRIER', NULL, 'hash-bar-cg-out01', 'ACTIVE', ?),
                      ('99992222-2222-4222-8222-000000000001', ?, 'QR-AP-IN01 (Đầu đọc QR An Phát)', 'QR_SCANNER', NULL, 'hash-qr-ap-in01', 'ACTIVE', ?),
                      (?, ?, 'CAM-HZ-IN02 (ALPR Hầm B1 Horizon)', 'ALPR_CAMERA', 'rtsp://10.0.3.12/in02', 'hash-cam-hz-in02', 'DEGRADED', ?),
                      ('99994444-4444-4444-8444-000000000001', ?, 'CAM-ND-IN01 (ALPR Công viên Nghĩa Đô)', 'ALPR_CAMERA', 'rtsp://10.0.4.11/in01', 'hash-cam-nd-in01', 'ACTIVE', ?),
                      ('99995555-5555-4555-8555-000000000001', ?, 'BAR-SR-OUT01 (Barrier Sunrise)', 'BARRIER', NULL, 'hash-bar-sr-out01', 'ACTIVE', ?)
                    """,
                    DevSeedRunner.LOT_ALPHA_ID, Timestamp.from(now.minus(1, ChronoUnit.MINUTES)),
                    DevSeedRunner.LOT_ALPHA_ID, Timestamp.from(now.minus(1, ChronoUnit.MINUTES)),
                    DevSeedRunner.LOT_BETA_ID, Timestamp.from(now.minus(2, ChronoUnit.MINUTES)),
                    devHzCam, DevSeedRunner.LOT_HORIZON_ID, Timestamp.from(now.minus(8, ChronoUnit.MINUTES)),
                    DevSeedRunner.LOT_NGHIADO_ID, Timestamp.from(now.minus(1, ChronoUnit.MINUTES)),
                    DevSeedRunner.LOT_SUNRISE_ID, Timestamp.from(now.minus(3, ChronoUnit.MINUTES))
            );
            jdbcTemplate.update(
                    "INSERT INTO operation_incidents (lot_id, device_id, severity, status, owner_id) VALUES (?, ?, 'HIGH', 'OPEN', ?)",
                    DevSeedRunner.LOT_HORIZON_ID, devHzCam, supportId
            );
        }

        Long ticketCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM support_tickets", Long.class);
        if (ticketCount == null || ticketCount == 0) {
            UUID t1 = UUID.fromString("77771111-1111-4111-8111-000000000001");
            UUID t2 = UUID.fromString("77772222-2222-4222-8222-000000000002");
            UUID t3 = UUID.fromString("77773333-3333-4333-8333-000000000003");
            UUID t4 = UUID.fromString("77774444-4444-4444-8444-000000000004");
            jdbcTemplate.update(
                    """
                    INSERT INTO support_tickets (id, user_id, lot_id, subject, status, escalated_to_system, assignee_id, closed_at) VALUES
                      (?, ?, ?, 'Khiếu nại tính phí sai khung giờ ra tại SmartPark Cầu Giấy', 'OPEN', TRUE, ?, NULL),
                      (?, ?, ?, 'Camera ALPR đọc nhầm 1 ký tự biển số khi vào Hầm B1 Horizon', 'IN_PROGRESS', TRUE, ?, NULL),
                      (?, ?, ?, 'Yêu cầu đối soát giao dịch nạp ví VietQR chưa ghi nhận tức thời', 'OPEN', TRUE, ?, NULL),
                      (?, ?, ?, 'Hỗ trợ cấp lại biên nhận điện tử kỳ vé tháng 12/2026', 'RESOLVED', FALSE, ?, ?)
                    """,
                    t1, driverAnId, DevSeedRunner.LOT_ALPHA_ID, supportId,
                    t2, driverTuanId, DevSeedRunner.LOT_HORIZON_ID, supportId,
                    t3, driverLanId, DevSeedRunner.LOT_NGHIADO_ID, supportId,
                    t4, driverBinhId, DevSeedRunner.LOT_BETA_ID, supportId, Timestamp.from(now.minus(1, ChronoUnit.DAYS))
            );
            jdbcTemplate.update(
                    """
                    INSERT INTO ticket_messages (ticket_id, sender_id, body) VALUES
                      (?, ?, 'Khách báo xe ra lúc 10:15 nhưng hệ thống tính thêm 1 block 30 phút. Đã đính kèm ảnh cổng ra.'),
                      (?, ?, 'Đang đối chiếu ảnh chụp ALPR gốc từ CAM-HZ-IN02 cùng bảo vệ ca sáng.'),
                      (?, ?, 'Khách đã gửi mã tham chiếu chuyển khoản VietQR, chờ kế toán xác nhận.'),
                      (?, ?, 'Đã gửi lại biên nhận PDF qua email và đóng phiếu theo xác nhận của khách hàng.')
                    """,
                    t1, driverAnId,
                    t2, supportId,
                    t3, driverLanId,
                    t4, supportId
            );
        }

        Long promoCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM promotions", Long.class);
        if (promoCount == null || promoCount == 0) {
            UUID p1 = UUID.fromString("66661111-1111-4111-8111-000000000001");
            UUID p2 = UUID.fromString("66662222-2222-4222-8222-000000000002");
            UUID p3 = UUID.fromString("66663333-3333-4333-8333-000000000003");
            UUID p4 = UUID.fromString("66664444-4444-4444-8444-000000000004");
            jdbcTemplate.update(
                    """
                    INSERT INTO promotions (id, scope, title, partner_name, code, discount_type, discount_value, max_discount, usage_limit, valid_from, valid_until, active) VALUES
                      (?, 'PLATFORM', 'Ưu đãi nạp ví lần đầu SmartPark', 'SmartPark', 'WELCOME15K', 'FIXED_VND', 15000, 15000, 1000, ?, ?, TRUE),
                      (?, 'PLATFORM', 'Giảm 20% gửi xe ô tô cuối tuần', 'SmartPark', 'WEEKEND20', 'PERCENT', 20, 30000, 500, ?, ?, TRUE),
                      (?, 'PLATFORM', 'Ưu đãi thành viên Hạng Vàng+', 'SmartPark', 'GOLDVIP25K', 'FIXED_VND', 25000, 25000, 300, ?, ?, TRUE),
                      (?, 'PLATFORM', 'Khuyến mãi mùa lễ hội T11 (đã kết thúc)', 'SmartPark', 'AUTUMN10', 'PERCENT', 10, 15000, 200, ?, ?, FALSE)
                    """,
                    p1, Timestamp.from(now.minus(15, ChronoUnit.DAYS)), Timestamp.from(now.plus(45, ChronoUnit.DAYS)),
                    p2, Timestamp.from(now.minus(5, ChronoUnit.DAYS)), Timestamp.from(now.plus(25, ChronoUnit.DAYS)),
                    p3, Timestamp.from(now.minus(10, ChronoUnit.DAYS)), Timestamp.from(now.plus(60, ChronoUnit.DAYS)),
                    p4, Timestamp.from(now.minus(45, ChronoUnit.DAYS)), Timestamp.from(now.minus(5, ChronoUnit.DAYS))
            );
            jdbcTemplate.update(
                    """
                    INSERT INTO user_vouchers (user_id, promotion_id, expires_at, status) VALUES
                      (?, ?, ?, 'AVAILABLE'),
                      (?, ?, ?, 'REDEEMED'),
                      (?, ?, ?, 'AVAILABLE'),
                      (?, ?, ?, 'REDEEMED')
                    """,
                    driverAnId, p1, Timestamp.from(now.plus(30, ChronoUnit.DAYS)),
                    driverLanId, p2, Timestamp.from(now.plus(20, ChronoUnit.DAYS)),
                    driverDucId, p3, Timestamp.from(now.plus(40, ChronoUnit.DAYS)),
                    driverBinhId, p1, Timestamp.from(now.plus(15, ChronoUnit.DAYS))
            );
        }

        Long loyaltyCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM loyalty_accounts", Long.class);
        if (loyaltyCount == null || loyaltyCount == 0) {
            jdbcTemplate.update(
                    """
                    INSERT INTO loyalty_accounts (user_id, tier, points_balance, lifetime_points) VALUES
                      (?, 'GOLD', 1420, 3850),
                      (?, 'PLATINUM', 2980, 7400),
                      (?, 'SILVER', 640, 1650),
                      (?, 'MEMBER', 180, 420),
                      (?, 'MEMBER', 95, 290),
                      (?, 'GOLD', 1890, 4600)
                    """,
                    driverAnId, driverLanId, driverBinhId, driverTuanId, driverHoaId, driverDucId
            );
        }

        Long settleCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM settlements", Long.class);
        if (settleCount == null || settleCount == 0) {
            jdbcTemplate.update(
                    """
                    INSERT INTO settlements
                      (lot_id, period_start, period_end, gross_online_amount, refund_amount, commission_amount, net_payout_amount, status, transfer_ref, paid_by, paid_at)
                    VALUES
                      (?, ?, ?, 1850000, 0, 37000, 1813000, 'PAID', 'STL-CG-20261201', ?, ?),
                      (?, ?, ?, 620000, 0, 12400, 607600, 'APPROVED', NULL, NULL, NULL),
                      (?, ?, ?, 940000, 0, 18800, 921200, 'LOCKED', NULL, NULL, NULL)
                    """,
                    DevSeedRunner.LOT_ALPHA_ID, Timestamp.from(now.minus(30, ChronoUnit.DAYS)), Timestamp.from(now.minus(1, ChronoUnit.DAYS)), adminId, Timestamp.from(now.minus(1, ChronoUnit.DAYS)),
                    DevSeedRunner.LOT_BETA_ID, Timestamp.from(now.minus(30, ChronoUnit.DAYS)), Timestamp.from(now.minus(1, ChronoUnit.DAYS)),
                    DevSeedRunner.LOT_HORIZON_ID, Timestamp.from(now.minus(30, ChronoUnit.DAYS)), Timestamp.from(now.minus(1, ChronoUnit.DAYS))
            );
        }

        Long payCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM payments", Long.class);
        if (payCount == null || payCount == 0) {
            jdbcTemplate.update(
                    """
                    INSERT INTO payments (lot_id, user_id, purpose, amount, provider, auth_method, status, idempotency_key, paid_at) VALUES
                      (?, ?, 'PARKING_FEE', 250000, 'WALLET', 'ONE_TAP', 'PAID', 'seed-pay-alpha-1', ?),
                      (?, ?, 'PARKING_FEE', 150000, 'VIETQR', 'EXTERNAL', 'PAID', 'seed-pay-nghiado-1', ?),
                      (?, ?, 'PARKING_FEE', 320000, 'WALLET', 'ONE_TAP', 'PAID', 'seed-pay-sunrise-1', ?)
                    """,
                    DevSeedRunner.LOT_ALPHA_ID, driverAnId, Timestamp.from(now.minus(4, ChronoUnit.HOURS)),
                    DevSeedRunner.LOT_NGHIADO_ID, driverBinhId, Timestamp.from(now.minus(3, ChronoUnit.HOURS)),
                    DevSeedRunner.LOT_SUNRISE_ID, driverDucId, Timestamp.from(now.minus(2, ChronoUnit.HOURS))
            );
        }

        Long payCfgCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM system_settings WHERE key = 'PAYMENT_CONFIG'", Long.class);
        if (payCfgCount == null || payCfgCount == 0) {
            jdbcTemplate.update(
                    """
                    INSERT INTO system_settings (key, version, value, changed_by)
                    VALUES ('PAYMENT_CONFIG', 1, '{
                      "gateways": [
                        {"code":"VIETQR","name":"VietQR Napas 24/7","enabled":true,"feePercent":0.0,"note":"Miễn phí nạp ví tự động"},
                        {"code":"MOMO","name":"Ví điện tử MoMo","enabled":true,"feePercent":1.1,"note":"Phí đối tác thu hộ 1,1%"},
                        {"code":"VNPAY","name":"Cổng VNPAY-QR / ATM","enabled":true,"feePercent":1.2,"note":"Hỗ trợ thẻ nội địa & QR"},
                        {"code":"ZALOPAY","name":"Ví ZaloPay","enabled":false,"feePercent":1.1,"note":"Đang tạm ngưng bảo trì định kỳ"}
                      ],
                      "denominations": [
                        {"pay":50000,"main":50000,"bonus":0,"points":50,"label":"—","active":true},
                        {"pay":100000,"main":100000,"bonus":5000,"points":100,"label":"Phổ biến","active":true},
                        {"pay":200000,"main":200000,"bonus":20000,"points":220,"label":"Khuyên dùng","active":true},
                        {"pay":500000,"main":500000,"bonus":60000,"points":600,"label":"VIP","active":true}
                      ]
                    }'::jsonb, ?)
                    """,
                    adminId
            );
        }

        Long polCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM system_settings WHERE key = 'PLATFORM_POLICIES'", Long.class);
        if (polCount == null || polCount == 0) {
            jdbcTemplate.update(
                    """
                    INSERT INTO system_settings (key, version, value, changed_by)
                    VALUES ('PLATFORM_POLICIES', 1, '{
                      "commissionRatePercent": 2.0,
                      "defaultHoldMinutes": 30,
                      "defaultPostpaidLimitVnd": 500000,
                      "overdueLockDays": 7,
                      "announcementActive": true,
                      "systemAnnouncement": "SmartPark vận hành ổn định 24/7. Phí nền tảng Sandbox mặc định 2% cho giao dịch online theo D-V3-04."
                    }'::jsonb, ?)
                    """,
                    adminId
            );
        }
        log.info("Verified full SmartPark Control Center dev seed data (devices, disputes, promotions, loyalty, settlements, payment config & platform policies)");
    }
}
