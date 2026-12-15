package com.smartpark.modules.control.application;

import com.smartpark.common.api.ApiException;
import com.smartpark.common.api.ErrorCode;
import com.smartpark.common.domain.RoleName;
import com.smartpark.common.security.SmartParkPrincipal;
import com.smartpark.common.security.TenantAuthorizationService;
import com.smartpark.modules.audit.application.AuditService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Domain service for Postpaid Debt Reminders & Accurate Audit/Ledger History (SRS S15, FR-M6-13, BE-10).
 * Enforces real daily deduplication, rejects reminders for zero-debt wallets,
 * and distinguishes ledger transactions, credit limit changes, notifications, and admin audits.
 */
@Service
public class PostpaidManagementService {

    private final JdbcTemplate jdbcTemplate;
    private final TenantAuthorizationService tenantAuthorizationService;
    private final AuditService auditService;
    private final Clock clock;

    public PostpaidManagementService(JdbcTemplate jdbcTemplate,
                                     TenantAuthorizationService tenantAuthorizationService,
                                     AuditService auditService,
                                     Clock clock) {
        this.jdbcTemplate = jdbcTemplate;
        this.tenantAuthorizationService = tenantAuthorizationService;
        this.auditService = auditService;
        this.clock = clock;
    }

    public record PostpaidRemindRequest(String message) {}

    public record PostpaidRemindResponse(UUID userId, UUID walletId, String smartId, boolean sent, String dedupKey, String message) {}

    public record PostpaidHistoryItemDto(
            String id,
            Instant timestamp,
            String category,
            String kind,
            String actor,
            String detail,
            long amountVnd
    ) {}

    @Transactional
    public PostpaidRemindResponse sendPostpaidReminder(UUID userId, PostpaidRemindRequest request) {
        SmartParkPrincipal principal = tenantAuthorizationService.requireControlRole(RoleName.SYS_ADMIN, RoleName.SYS_ACCOUNTANT);
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                """
                SELECT w.id AS wallet_id, u.smart_id, w.credit_used, w.credit_status
                FROM wallets w
                JOIN users u ON u.id = w.user_id
                WHERE w.user_id = ?
                FOR UPDATE OF w
                """,
                userId
        );
        if (rows.isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy ví trả sau của khách hàng");
        }
        Map<String, Object> wallet = rows.getFirst();
        UUID walletId = (UUID) wallet.get("wallet_id");
        String smartId = (String) wallet.get("smart_id");
        long debt = ((Number) wallet.get("credit_used")).longValue();

        if (debt <= 0) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Khách hàng " + smartId + " hiện không có dư nợ Ví trả sau (dư nợ = 0 ₫)");
        }

        String body = (request != null && request.message() != null && !request.message().isBlank())
                ? request.message().trim()
                : "SmartPark nhắc bạn thanh toán dư nợ Ví trả sau " + debt + " ₫ để duy trì trải nghiệm qua cổng liền mạch.";

        // Real deduplication window: max 1 postpaid reminder per user per UTC day
        LocalDate utcDate = LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC);
        String dedupKey = "POSTPAID_REMIND:" + userId + ":" + utcDate;

        try {
            jdbcTemplate.update(
                    "INSERT INTO notifications (user_id, type, body, status, dedup_key) VALUES (?, 'POSTPAID_REMINDER', ?, 'UNREAD', ?)",
                    userId, body, dedupKey
            );
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(
                    ErrorCode.VERSION_CONFLICT,
                    "Hôm nay đã gửi thông báo nhắc nợ cho tài khoản " + smartId + ". Không thể gửi trùng trong cùng ngày."
            );
        }

        auditService.record(
                principal.userId(),
                null,
                "POSTPAID_REMINDER_SENT",
                "WALLET",
                walletId,
                null,
                Map.of("userId", userId.toString(), "smartId", smartId, "debtVnd", debt, "dedupKey", dedupKey),
                "Gửi thông báo nhắc nợ Ví trả sau tới " + smartId
        );
        return new PostpaidRemindResponse(userId, walletId, smartId, true, dedupKey, body);
    }

    @Transactional(readOnly = true)
    public List<PostpaidHistoryItemDto> getPostpaidHistory(UUID userId) {
        tenantAuthorizationService.requireControlRole(RoleName.SYS_ADMIN, RoleName.SYS_ACCOUNTANT, RoleName.SYS_SUPPORT);
        List<UUID> walletIds = jdbcTemplate.query(
                "SELECT id FROM wallets WHERE user_id = ?",
                (rs, rowNum) -> (UUID) rs.getObject("id"),
                userId
        );
        if (walletIds.isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy ví của khách hàng");
        }
        UUID walletId = walletIds.getFirst();
        List<PostpaidHistoryItemDto> items = new ArrayList<>();

        // 1. Immutable Wallet Ledger entries
        jdbcTemplate.query(
                """
                SELECT id, created_at, balance_type, type, delta
                FROM wallet_transactions
                WHERE wallet_id = ?
                ORDER BY created_at DESC
                LIMIT 20
                """,
                rs -> {
                    items.add(new PostpaidHistoryItemDto(
                            rs.getObject("id").toString(),
                            rs.getTimestamp("created_at").toInstant(),
                            "LEDGER_TXN",
                            rs.getString("type"),
                            "Sổ cái ví (" + rs.getString("balance_type") + ")",
                            "Giao dịch ví " + rs.getString("balance_type") + " • " + rs.getString("type"),
                            rs.getLong("delta")
                    ));
                },
                walletId
        );

        // 2. Formal Credit Limit Changes
        jdbcTemplate.query(
                """
                SELECT c.id, c.created_at, c.old_limit, c.new_limit, c.reason, u.full_name
                FROM credit_limit_changes c
                JOIN users u ON u.id = c.changed_by
                WHERE c.wallet_id = ?
                ORDER BY c.created_at DESC
                LIMIT 20
                """,
                rs -> {
                    items.add(new PostpaidHistoryItemDto(
                            rs.getObject("id").toString(),
                            rs.getTimestamp("created_at").toInstant(),
                            "CREDIT_LIMIT_CHANGE",
                            "LIMIT_UPDATED",
                            rs.getString("full_name"),
                            "Đổi hạn mức " + rs.getLong("old_limit") + " ₫ → " + rs.getLong("new_limit") + " ₫: " + rs.getString("reason"),
                            rs.getLong("new_limit") - rs.getLong("old_limit")
                    ));
                },
                walletId
        );

        // 3. Debt Reminder Notifications
        jdbcTemplate.query(
                """
                SELECT id, created_at, body, status
                FROM notifications
                WHERE user_id = ? AND type = 'POSTPAID_REMINDER'
                ORDER BY created_at DESC
                LIMIT 10
                """,
                rs -> {
                    items.add(new PostpaidHistoryItemDto(
                            rs.getObject("id").toString(),
                            rs.getTimestamp("created_at").toInstant(),
                            "NOTIFICATION",
                            "POSTPAID_REMINDER",
                            "Hệ thống thông báo",
                            rs.getString("body") + " [" + rs.getString("status") + "]",
                            0L
                    ));
                },
                userId
        );

        // 4. Admin Audit Actions (matches both walletId and legacy userId entity references)
        jdbcTemplate.query(
                """
                SELECT a.id, a.created_at, a.action, COALESCE(u.full_name, 'Quản trị') AS actor_name, a.reason
                FROM audit_logs a
                LEFT JOIN users u ON u.id = a.actor_id
                WHERE a.entity_type = 'WALLET' AND a.entity_id IN (?, ?)
                ORDER BY a.created_at DESC
                LIMIT 20
                """,
                rs -> {
                    items.add(new PostpaidHistoryItemDto(
                            rs.getObject("id").toString(),
                            rs.getTimestamp("created_at").toInstant(),
                            "ADMIN_AUDIT",
                            rs.getString("action"),
                            rs.getString("actor_name"),
                            rs.getString("reason") != null ? rs.getString("reason") : rs.getString("action"),
                            0L
                    ));
                },
                walletId, userId
        );

        items.sort((a, b) -> b.timestamp().compareTo(a.timestamp()));
        return items;
    }
}
