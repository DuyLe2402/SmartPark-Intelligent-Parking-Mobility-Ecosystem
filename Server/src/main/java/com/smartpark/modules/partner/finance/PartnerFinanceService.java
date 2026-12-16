package com.smartpark.modules.partner.finance;

import com.smartpark.common.api.ApiException;
import com.smartpark.common.api.ErrorCode;
import com.smartpark.common.domain.RoleName;
import com.smartpark.common.security.SmartParkPrincipal;
import com.smartpark.common.security.TenantAuthorizationService;
import com.smartpark.modules.audit.application.AuditService;
import com.smartpark.modules.partner.finance.dto.request.AssistedTopupRequest;
import com.smartpark.modules.partner.finance.dto.response.AssistedTopupHistoryItemDto;
import com.smartpark.modules.partner.finance.dto.response.AssistedTopupResponse;
import com.smartpark.modules.partner.finance.dto.response.PartnerFinanceOverviewDto;
import com.smartpark.modules.partner.finance.dto.response.PartnerSettlementSummaryDto;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Live Partner Finance, Shift Cash & Assisted Customer Wallet Top-Up Service (SRS A20-A27, BE-08, BE-09).
 * All balances and revenue figures are calculated directly from PostgreSQL tables;
 * assisted top-up locks the recipient wallet FOR UPDATE, enforces idempotency,
 * binds to an open cashier shift (chk_payments_cash_requires_shift), and appends to wallet_transactions.
 */
@Service
public class PartnerFinanceService {

    private static final long MIN_TOPUP_VND = 10_000L;
    private static final long MAX_TOPUP_VND = 5_000_000L;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final JdbcTemplate jdbcTemplate;
    private final TenantAuthorizationService tenantAuthorizationService;
    private final AuditService auditService;
    private final Clock clock;

    public PartnerFinanceService(JdbcTemplate jdbcTemplate,
                                 TenantAuthorizationService tenantAuthorizationService,
                                 AuditService auditService,
                                 Clock clock) {
        this.jdbcTemplate = jdbcTemplate;
        this.tenantAuthorizationService = tenantAuthorizationService;
        this.auditService = auditService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PartnerFinanceOverviewDto getLotFinanceOverview(UUID lotId) {
        tenantAuthorizationService.requirePartnerLotAccess(lotId, RoleName.OWNER, RoleName.MANAGER, RoleName.GUARD);

        long parkingRev = queryLong(
                "SELECT COALESCE(SUM(total_fee), 0) FROM parking_sessions WHERE lot_id = ? AND status IN ('PAID', 'COMPLETED')",
                lotId
        );
        long residentRev = queryLong(
                "SELECT COALESCE(SUM(amount_vnd), 0) FROM resident_billing_items WHERE lot_id = ? AND status = 'PAID'",
                lotId
        );
        long assistedCash = queryLong(
                "SELECT COALESCE(SUM(amount), 0) FROM payments WHERE lot_id = ? AND purpose = 'ASSISTED_TOPUP' AND status = 'PAID'",
                lotId
        );

        List<PartnerSettlementSummaryDto> settlements = jdbcTemplate.query("""
                SELECT id, period_start, period_end, gross_online_amount, commission_amount, net_payout_amount,
                       status, transfer_ref, paid_at
                FROM settlements
                WHERE lot_id = ?
                ORDER BY period_end DESC, created_at DESC
                LIMIT 12
                """, (rs, rowNum) -> {
            Timestamp paidTs = rs.getTimestamp("paid_at");
            return new PartnerSettlementSummaryDto(
                    (UUID) rs.getObject("id"),
                    rs.getTimestamp("period_start").toInstant(),
                    rs.getTimestamp("period_end").toInstant(),
                    rs.getLong("gross_online_amount"),
                    rs.getLong("commission_amount"),
                    rs.getLong("net_payout_amount"),
                    rs.getString("status"),
                    rs.getString("transfer_ref"),
                    paidTs != null ? paidTs.toInstant() : null
            );
        }, lotId);

        long paidSettlement = settlements.stream()
                .filter(s -> "PAID".equals(s.status()))
                .mapToLong(PartnerSettlementSummaryDto::netPayoutAmount)
                .sum();
        long settledGross = settlements.stream()
                .mapToLong(PartnerSettlementSummaryDto::grossAmount)
                .sum();
        long pendingGross = Math.max(0L, (parkingRev + residentRev) - settledGross);
        long openSettlementNet = settlements.stream()
                .filter(s -> !"PAID".equals(s.status()))
                .mapToLong(PartnerSettlementSummaryDto::netPayoutAmount)
                .sum();
        long pendingSettlement = openSettlementNet + Math.round(pendingGross * 0.98);

        List<AssistedTopupHistoryItemDto> recentTopups = jdbcTemplate.query("""
                SELECT p.id AS payment_id, p.created_at, tu.smart_id AS recipient_smart_id,
                       tu.full_name AS recipient_name, p.amount,
                       COALESCE(op.full_name, 'Thu ngân tại bãi') AS operator_name,
                       COALESCE(t.code, 'TOPUP') AS order_code
                FROM payments p
                JOIN topup_orders t ON t.id = p.topup_order_id
                JOIN users tu ON tu.id = t.target_user_id
                LEFT JOIN users op ON op.id = t.payer_user_id
                WHERE p.lot_id = ? AND p.purpose = 'ASSISTED_TOPUP' AND p.status = 'PAID'
                ORDER BY p.created_at DESC
                LIMIT 15
                """, (rs, rowNum) -> new AssistedTopupHistoryItemDto(
                (UUID) rs.getObject("payment_id"),
                rs.getTimestamp("created_at").toInstant(),
                rs.getString("recipient_smart_id"),
                rs.getString("recipient_name"),
                rs.getLong("amount"),
                rs.getString("operator_name"),
                rs.getString("order_code")
        ), lotId);

        return new PartnerFinanceOverviewDto(
                lotId,
                parkingRev,
                residentRev,
                assistedCash,
                pendingSettlement,
                paidSettlement,
                settlements,
                recentTopups
        );
    }

    @Transactional
    public AssistedTopupResponse assistedTopup(UUID lotId, AssistedTopupRequest request, String headerIdempotencyKey) {
        SmartParkPrincipal principal = tenantAuthorizationService.requirePartnerLotAccess(
                lotId, RoleName.OWNER, RoleName.MANAGER, RoleName.GUARD
        );
        if (request == null || request.recipientSmartId() == null || request.recipientSmartId().isBlank()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Vui lòng nhập SmartID khách hàng cần nạp hộ");
        }
        if (request.amount() < MIN_TOPUP_VND || request.amount() > MAX_TOPUP_VND) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Số tiền nạp hộ phải nằm trong khoảng 10.000 ₫ đến 5.000.000 ₫");
        }

        String recipientSmartId = request.recipientSmartId().trim().toUpperCase(Locale.ROOT);
        String rawIdem = (headerIdempotencyKey != null && !headerIdempotencyKey.isBlank())
                ? headerIdempotencyKey.trim()
                : (request.idempotencyKey() != null && !request.idempotencyKey().isBlank()
                ? request.idempotencyKey().trim()
                : "AUTO-" + UUID.randomUUID());
        if (rawIdem.length() > 80) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Idempotency-Key tối đa 80 ký tự");
        }
        String scopedIdemKey = "ASSISTED:" + lotId.toString().substring(0, 8) + ":" + rawIdem;

        // Serialize concurrent replays with the same idempotency key
        jdbcTemplate.queryForObject("SELECT pg_advisory_xact_lock(hashtext(?))", Object.class, scopedIdemKey);

        List<Map<String, Object>> existingPayment = jdbcTemplate.queryForList("""
                SELECT p.id AS payment_id, p.topup_order_id, t.code AS order_code,
                       u.smart_id, u.full_name, p.amount, w.main_balance
                FROM payments p
                JOIN topup_orders t ON t.id = p.topup_order_id
                JOIN users u ON u.id = t.target_user_id
                JOIN wallets w ON w.user_id = u.id
                WHERE p.idempotency_key = ? AND p.lot_id = ?
                """, scopedIdemKey, lotId);
        if (!existingPayment.isEmpty()) {
            Map<String, Object> row = existingPayment.getFirst();
            return new AssistedTopupResponse(
                    (UUID) row.get("payment_id"),
                    (UUID) row.get("topup_order_id"),
                    (String) row.get("order_code"),
                    (String) row.get("smart_id"),
                    (String) row.get("full_name"),
                    ((Number) row.get("amount")).longValue(),
                    ((Number) row.get("main_balance")).longValue(),
                    true
            );
        }

        List<Map<String, Object>> targetRows = jdbcTemplate.queryForList("""
                SELECT u.id AS user_id, u.full_name, u.smart_id, u.status, w.id AS wallet_id, w.main_balance
                FROM users u
                JOIN wallets w ON w.user_id = u.id
                WHERE UPPER(u.smart_id) = ?
                FOR UPDATE OF w
                """, recipientSmartId);
        if (targetRows.isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy ví SmartPark của khách hàng có SmartID " + recipientSmartId);
        }
        Map<String, Object> target = targetRows.getFirst();
        if (!"ACTIVE".equals(target.get("status"))) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Tài khoản " + recipientSmartId + " đang bị khóa, không thể nạp hộ ví");
        }

        UUID targetUserId = (UUID) target.get("user_id");
        UUID walletId = (UUID) target.get("wallet_id");
        String recipientName = (String) target.get("full_name");
        long currentBalance = ((Number) target.get("main_balance")).longValue();
        long nextBalance = currentBalance + request.amount();

        UUID shiftId = ensureOpenShift(lotId, principal.userId());
        Instant now = clock.instant();
        UUID orderId = UUID.randomUUID();
        UUID paymentId = UUID.randomUUID();
        String orderCode = "AST" + (10000000 + SECURE_RANDOM.nextInt(90000000));

        try {
            jdbcTemplate.update("""
                    INSERT INTO topup_orders
                      (id, code, target_user_id, payer_user_id, service_type, provider, amount, bonus_amount, loyalty_points, status, expires_at, paid_at)
                    VALUES (?, ?, ?, ?, 'ASSISTED_TOPUP', 'CASH', ?, 0, 0, 'SUCCESS', ?, ?)
                    """, orderId, orderCode, targetUserId, principal.userId(), request.amount(),
                    Timestamp.from(now.plus(15, ChronoUnit.MINUTES)), Timestamp.from(now));

            jdbcTemplate.update("""
                    INSERT INTO payments
                      (id, lot_id, user_id, shift_id, topup_order_id, purpose, amount, provider, auth_method, status, idempotency_key, paid_at)
                    VALUES (?, ?, ?, ?, ?, 'ASSISTED_TOPUP', ?, 'CASH', 'CASH', 'PAID', ?, ?)
                    """, paymentId, lotId, targetUserId, shiftId, orderId, request.amount(), scopedIdemKey, Timestamp.from(now));

            jdbcTemplate.update("UPDATE wallets SET main_balance = ? WHERE id = ?", nextBalance, walletId);

            jdbcTemplate.update("""
                    INSERT INTO wallet_transactions
                      (wallet_id, payment_id, topup_order_id, balance_type, type, delta, balance_after, entry_key)
                    VALUES (?, ?, ?, 'MAIN', 'TOPUP', ?, ?, ?)
                    """, walletId, paymentId, orderId, request.amount(), nextBalance, "LEDGER:" + scopedIdemKey);
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(ErrorCode.VERSION_CONFLICT, "Giao dịch nạp hộ bị trùng khóa chống lặp, vui lòng kiểm tra lại lịch sử");
        }

        String note = (request.note() != null && !request.note().isBlank())
                ? request.note().trim()
                : "Nạp hộ tiền mặt tại quầy bãi cho " + recipientSmartId;
        auditService.record(
                principal.userId(),
                lotId,
                "PARTNER_ASSISTED_TOPUP",
                "WALLET",
                walletId,
                Map.of("mainBalance", currentBalance),
                Map.of("mainBalance", nextBalance, "amount", request.amount(), "recipientSmartId", recipientSmartId, "orderCode", orderCode),
                note
        );

        return new AssistedTopupResponse(
                paymentId,
                orderId,
                orderCode,
                recipientSmartId,
                recipientName,
                request.amount(),
                nextBalance,
                false
        );
    }

    private UUID ensureOpenShift(UUID lotId, UUID operatorUserId) {
        List<UUID> openShifts = jdbcTemplate.queryForList(
                "SELECT id FROM shifts WHERE lot_id = ? AND guard_id = ? AND status = 'OPEN' LIMIT 1",
                UUID.class, lotId, operatorUserId
        );
        if (!openShifts.isEmpty()) {
            return openShifts.getFirst();
        }
        UUID shiftId = UUID.randomUUID();
        try {
            jdbcTemplate.update(
                    "INSERT INTO shifts (id, lot_id, guard_id, opening_cash, status) VALUES (?, ?, ?, 0, 'OPEN')",
                    shiftId, lotId, operatorUserId
            );
            return shiftId;
        } catch (DataIntegrityViolationException ex) {
            return jdbcTemplate.queryForObject(
                    "SELECT id FROM shifts WHERE lot_id = ? AND guard_id = ? AND status = 'OPEN' LIMIT 1",
                    UUID.class, lotId, operatorUserId
            );
        }
    }

    private long queryLong(String sql, Object... args) {
        Long val = jdbcTemplate.queryForObject(sql, Long.class, args);
        return val == null ? 0L : val;
    }
}
