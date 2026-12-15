package com.smartpark.modules.control.application;

import com.fasterxml.jackson.databind.ObjectMapper;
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

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Domain service for Finance Reconciliation & Partner Settlements (SRS S30-S37, D-V3-04, V006, V007, BE-08, BE-09).
 *
 * Financial invariants strictly enforced:
 * 1. Eligible settlement revenue comes ONLY from settled online payments (payments.status IN ('PAID','PARTIALLY_REFUNDED') AND provider <> 'CASH')
 *    minus completed refunds (refunds.status = 'COMPLETED') not yet linked in settlement_items.
 * 2. Historical settlement records are immutable: past commission/net amounts are NEVER recalculated using current commission rates.
 * 3. Concurrent settlement payout requests are serialized via FOR UPDATE lot lock + idempotency_records + DB unique constraints on settlement_items & transfer_ref.
 * 4. Marking a settlement PAID requires an explicit external transfer proof (transferRef >= 6 chars) — never fabricated.
 */
@Service
public class FinanceSettlementService {

    private static final String IDEMPOTENCY_OP = "CONTROL_SETTLE_LOT";

    private final JdbcTemplate jdbcTemplate;
    private final TenantAuthorizationService tenantAuthorizationService;
    private final PlatformPolicyService platformPolicyService;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public FinanceSettlementService(JdbcTemplate jdbcTemplate,
                                    TenantAuthorizationService tenantAuthorizationService,
                                    PlatformPolicyService platformPolicyService,
                                    AuditService auditService,
                                    ObjectMapper objectMapper,
                                    Clock clock) {
        this.jdbcTemplate = jdbcTemplate;
        this.tenantAuthorizationService = tenantAuthorizationService;
        this.platformPolicyService = platformPolicyService;
        this.auditService = auditService;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    public record SettlementItemDto(
            UUID settlementId,
            UUID lotId,
            String lotName,
            String ownerName,
            long grossAmount,
            long refundAmount,
            long commissionAmount,
            long netPayoutAmount,
            long unsettledGrossAmount,
            long unsettledRefundAmount,
            long unsettledNetAmount,
            String status,
            String transferRef,
            Instant paidAt
    ) {}

    public record LedgerEntryDto(
            UUID id,
            Instant createdAt,
            String smartId,
            String customerName,
            String balanceType,
            String type,
            long delta,
            long balanceAfter
    ) {}

    public record FinanceOverviewDto(
            double commissionRatePercent,
            long totalGrossVnd,
            long totalRefundVnd,
            long totalCommissionVnd,
            long totalNetPayoutVnd,
            long totalPaidOutVnd,
            long totalUnsettledNetVnd,
            List<SettlementItemDto> settlements,
            List<LedgerEntryDto> recentLedger
    ) {}

    public record SettlePartnerRequest(
            UUID settlementId,
            String transferRef,
            String idempotencyKey,
            String reason
    ) {}

    @Transactional(readOnly = true)
    public FinanceOverviewDto getFinanceOverview() {
        tenantAuthorizationService.requireControlRole(RoleName.SYS_ADMIN, RoleName.SYS_ACCOUNTANT);
        double currentRatePercent = platformPolicyService.loadCurrentPoliciesInternal().commissionRatePercent();
        double currentRate = currentRatePercent / 100.0;

        List<Map<String, Object>> lots = jdbcTemplate.queryForList(
                """
                SELECT l.id, l.name,
                       COALESCE(
                           (SELECT u.full_name FROM user_roles ur JOIN users u ON u.id = ur.user_id
                            WHERE ur.lot_id = l.id AND ur.role = 'OWNER' AND ur.status = 'ACTIVE'
                            ORDER BY ur.created_at ASC LIMIT 1),
                           'Chưa gán chủ bãi'
                       ) AS owner_name
                FROM lots l
                ORDER BY l.name ASC
                """
        );

        List<SettlementItemDto> settlementList = new ArrayList<>();
        long totalGross = 0;
        long totalRefund = 0;
        long totalCommission = 0;
        long totalNet = 0;
        long totalPaidOut = 0;
        long totalUnsettledNet = 0;

        for (Map<String, Object> lot : lots) {
            UUID lotId = (UUID) lot.get("id");
            String lotName = (String) lot.get("name");
            String ownerName = (String) lot.get("owner_name");

            UnsettledSummary unsettled = calculateUnsettledForLot(lotId, currentRate);

            // Read existing settlements verbatim — NEVER recalculate historical commission or net payout
            List<Map<String, Object>> existingSettlements = jdbcTemplate.queryForList(
                    """
                    SELECT id, gross_online_amount, refund_amount, commission_amount, net_payout_amount,
                           status, transfer_ref, paid_at
                    FROM settlements
                    WHERE lot_id = ? AND status <> 'CANCELLED'
                    ORDER BY created_at DESC
                    """,
                    lotId
            );

            for (Map<String, Object> s : existingSettlements) {
                long gross = ((Number) s.get("gross_online_amount")).longValue();
                long refund = ((Number) s.get("refund_amount")).longValue();
                long comm = ((Number) s.get("commission_amount")).longValue();
                long net = ((Number) s.get("net_payout_amount")).longValue();
                String status = (String) s.get("status");
                totalGross += gross;
                totalRefund += refund;
                totalCommission += comm;
                totalNet += net;
                if ("PAID".equals(status)) {
                    totalPaidOut += net;
                }
            }

            totalGross += unsettled.gross();
            totalRefund += unsettled.refund();
            totalCommission += unsettled.commission();
            totalNet += unsettled.net();
            totalUnsettledNet += unsettled.net();

            if (!existingSettlements.isEmpty()) {
                Map<String, Object> latest = existingSettlements.getFirst();
                Timestamp paidTs = (Timestamp) latest.get("paid_at");
                settlementList.add(new SettlementItemDto(
                        (UUID) latest.get("id"),
                        lotId,
                        lotName,
                        ownerName,
                        ((Number) latest.get("gross_online_amount")).longValue(),
                        ((Number) latest.get("refund_amount")).longValue(),
                        ((Number) latest.get("commission_amount")).longValue(),
                        ((Number) latest.get("net_payout_amount")).longValue(),
                        unsettled.gross(),
                        unsettled.refund(),
                        unsettled.net(),
                        (String) latest.get("status"),
                        (String) latest.get("transfer_ref"),
                        paidTs != null ? paidTs.toInstant() : null
                ));
            } else {
                settlementList.add(new SettlementItemDto(
                        null,
                        lotId,
                        lotName,
                        ownerName,
                        unsettled.gross(),
                        unsettled.refund(),
                        unsettled.commission(),
                        unsettled.net(),
                        unsettled.gross(),
                        unsettled.refund(),
                        unsettled.net(),
                        unsettled.net() > 0 ? "PENDING_SETTLEMENT" : "NO_UNSETTLED_BALANCE",
                        null,
                        null
                ));
            }
        }

        List<LedgerEntryDto> ledger = jdbcTemplate.query(
                """
                SELECT wt.id, wt.created_at, u.smart_id, u.full_name, wt.balance_type, wt.type, wt.delta, wt.balance_after
                FROM wallet_transactions wt
                JOIN wallets w ON w.id = wt.wallet_id
                JOIN users u ON u.id = w.user_id
                ORDER BY wt.created_at DESC
                LIMIT 30
                """,
                (rs, rowNum) -> new LedgerEntryDto(
                        (UUID) rs.getObject("id"),
                        rs.getTimestamp("created_at").toInstant(),
                        rs.getString("smart_id"),
                        rs.getString("full_name"),
                        rs.getString("balance_type"),
                        rs.getString("type"),
                        rs.getLong("delta"),
                        rs.getLong("balance_after")
                )
        );

        return new FinanceOverviewDto(
                currentRatePercent,
                totalGross,
                totalRefund,
                totalCommission,
                totalNet,
                totalPaidOut,
                totalUnsettledNet,
                settlementList,
                ledger
        );
    }

    @Transactional
    public SettlementItemDto settlePartnerLot(UUID lotId, SettlePartnerRequest request, String headerIdempotencyKey) {
        SmartParkPrincipal principal = tenantAuthorizationService.requireControlRole(RoleName.SYS_ADMIN, RoleName.SYS_ACCOUNTANT);

        // Require explicit payment transfer proof — never fabricate a fake transfer reference
        String transferRef = (request != null && request.transferRef() != null)
                ? request.transferRef().trim().toUpperCase(Locale.ROOT)
                : "";
        if (transferRef.length() < 6 || transferRef.length() > 100) {
            throw new ApiException(
                    ErrorCode.VALIDATION_ERROR,
                    "Vui lòng cung cấp mã chứng từ chuyển khoản hợp lệ (6–100 ký tự) trước khi xác nhận chi trả đối soát"
            );
        }

        String rawIdemKey = (headerIdempotencyKey != null && !headerIdempotencyKey.isBlank())
                ? headerIdempotencyKey.trim()
                : (request != null && request.idempotencyKey() != null && !request.idempotencyKey().isBlank()
                    ? request.idempotencyKey().trim()
                    : "TRANSFER:" + transferRef);
        String scope = "LOT:" + lotId;
        String reqHash = sha256(lotId + "|" + (request != null && request.settlementId() != null ? request.settlementId() : "") + "|" + transferRef);

        // 1. Lock the lot row FOR UPDATE to serialize concurrent settlement/payout requests for this lot
        List<Map<String, Object>> lotRows = jdbcTemplate.queryForList(
                """
                SELECT l.id, l.name,
                       COALESCE(
                           (SELECT u.full_name FROM user_roles ur JOIN users u ON u.id = ur.user_id
                            WHERE ur.lot_id = l.id AND ur.role = 'OWNER' AND ur.status = 'ACTIVE'
                            ORDER BY ur.created_at ASC LIMIT 1),
                           'Chưa gán chủ bãi'
                       ) AS owner_name
                FROM lots l
                WHERE l.id = ?
                FOR UPDATE
                """,
                lotId
        );
        if (lotRows.isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy bãi xe để đối soát");
        }
        String lotName = (String) lotRows.getFirst().get("name");
        String ownerName = (String) lotRows.getFirst().get("owner_name");

        // 2. Check idempotency_records under lot lock
        List<Map<String, Object>> existingIdem = jdbcTemplate.queryForList(
                "SELECT request_hash, status, response_body::text AS body FROM idempotency_records WHERE scope = ? AND operation = ? AND idempotency_key = ?",
                scope, IDEMPOTENCY_OP, rawIdemKey
        );
        if (!existingIdem.isEmpty()) {
            Map<String, Object> rec = existingIdem.getFirst();
            if (!reqHash.equals(rec.get("request_hash"))) {
                throw new ApiException(ErrorCode.IDEMPOTENCY_CONFLICT);
            }
            if ("COMPLETED".equals(rec.get("status")) && rec.get("body") != null) {
                try {
                    return objectMapper.readValue((String) rec.get("body"), SettlementItemDto.class);
                } catch (Exception ignored) {
                    // fallthrough to conflict if corrupted
                }
            }
            throw new ApiException(ErrorCode.VERSION_CONFLICT, "Giao dịch đối soát với khóa Idempotency này đang xử lý hoặc đã hoàn tất");
        }

        Instant now = clock.instant();
        String reason = (request != null && request.reason() != null && !request.reason().isBlank())
                ? request.reason().trim()
                : "Xác nhận chi trả đối soát theo chứng từ " + transferRef;

        // 3. Determine target settlement: either an explicit/existing APPROVED/LOCKED batch OR build a new batch from unsettled payments
        UUID targetSettlementId = request != null ? request.settlementId() : null;
        if (targetSettlementId != null) {
            return payExistingSettlement(targetSettlementId, lotId, lotName, ownerName, transferRef, rawIdemKey, scope, reqHash, reason, principal, now);
        }

        // Check if there is an existing LOCKED/APPROVED settlement waiting for payout
        List<Map<String, Object>> pendingBatches = jdbcTemplate.queryForList(
                "SELECT id FROM settlements WHERE lot_id = ? AND status IN ('LOCKED', 'APPROVED') ORDER BY created_at ASC LIMIT 1 FOR UPDATE",
                lotId
        );
        if (!pendingBatches.isEmpty()) {
            UUID batchId = (UUID) pendingBatches.getFirst().get("id");
            return payExistingSettlement(batchId, lotId, lotName, ownerName, transferRef, rawIdemKey, scope, reqHash, reason, principal, now);
        }

        // Otherwise create a fresh settlement strictly from unsettled online payments & completed refunds
        return createAndPayFromUnsettledItems(lotId, lotName, ownerName, transferRef, rawIdemKey, scope, reqHash, reason, principal, now);
    }

    private SettlementItemDto payExistingSettlement(UUID settlementId,
                                                    UUID lotId,
                                                    String lotName,
                                                    String ownerName,
                                                    String transferRef,
                                                    String idemKey,
                                                    String scope,
                                                    String reqHash,
                                                    String reason,
                                                    SmartParkPrincipal principal,
                                                    Instant now) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                """
                SELECT id, lot_id, gross_online_amount, refund_amount, commission_amount, net_payout_amount, status, transfer_ref, paid_at
                FROM settlements
                WHERE id = ? AND lot_id = ?
                FOR UPDATE
                """,
                settlementId, lotId
        );
        if (rows.isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy kỳ đối soát của bãi xe này");
        }
        Map<String, Object> s = rows.getFirst();
        String prevStatus = (String) s.get("status");
        if ("PAID".equals(prevStatus)) {
            throw new ApiException(ErrorCode.VERSION_CONFLICT, "Kỳ đối soát này đã được thanh toán trước đó (mã chứng từ: " + s.get("transfer_ref") + ")");
        }
        if ("CANCELLED".equals(prevStatus) || "DRAFT".equals(prevStatus)) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Chỉ được xác nhận chi trả cho kỳ đối soát ở trạng thái LOCKED hoặc APPROVED");
        }

        try {
            jdbcTemplate.update(
                    "UPDATE settlements SET status = 'PAID', transfer_ref = ?, paid_by = ?, paid_at = ?, idempotency_key = ? WHERE id = ?",
                    transferRef, principal.userId(), Timestamp.from(now), idemKey, settlementId
            );
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(ErrorCode.VERSION_CONFLICT, "Mã chứng từ chuyển khoản " + transferRef + " đã được sử dụng cho kỳ đối soát khác");
        }

        long gross = ((Number) s.get("gross_online_amount")).longValue();
        long refund = ((Number) s.get("refund_amount")).longValue();
        long comm = ((Number) s.get("commission_amount")).longValue();
        long net = ((Number) s.get("net_payout_amount")).longValue();

        double currentRate = platformPolicyService.loadCurrentPoliciesInternal().commissionRatePercent() / 100.0;
        UnsettledSummary remaining = calculateUnsettledForLot(lotId, currentRate);
        SettlementItemDto result = new SettlementItemDto(
                settlementId, lotId, lotName, ownerName,
                gross, refund, comm, net,
                remaining.gross(), remaining.refund(), remaining.net(),
                "PAID", transferRef, now
        );

        saveIdempotencyRecord(scope, idemKey, reqHash, settlementId, result, now);
        auditService.record(
                principal.userId(),
                lotId,
                "PARTNER_SETTLEMENT_PAID",
                "SETTLEMENT",
                settlementId,
                Map.of("status", prevStatus),
                Map.of("status", "PAID", "netPayoutAmount", net, "transferRef", transferRef),
                reason
        );
        return result;
    }

    private SettlementItemDto createAndPayFromUnsettledItems(UUID lotId,
                                                             String lotName,
                                                             String ownerName,
                                                             String transferRef,
                                                             String idemKey,
                                                             String scope,
                                                             String reqHash,
                                                             String reason,
                                                             SmartParkPrincipal principal,
                                                             Instant now) {
        double currentRate = platformPolicyService.loadCurrentPoliciesInternal().commissionRatePercent() / 100.0;

        // Lock eligible unsettled online payments (exclude CASH and exclude already settled payments)
        List<Map<String, Object>> unsettledPayments = jdbcTemplate.queryForList(
                """
                SELECT p.id, p.amount, p.paid_at
                FROM payments p
                WHERE p.lot_id = ?
                  AND p.status IN ('PAID', 'PARTIALLY_REFUNDED')
                  AND p.provider <> 'CASH'
                  AND NOT EXISTS (SELECT 1 FROM settlement_items si WHERE si.payment_id = p.id)
                ORDER BY p.created_at ASC
                FOR UPDATE OF p
                """,
                lotId
        );

        List<Map<String, Object>> unsettledRefunds = jdbcTemplate.queryForList(
                """
                SELECT r.id, r.amount, r.processed_at
                FROM refunds r
                JOIN payments p ON p.id = r.payment_id
                WHERE p.lot_id = ?
                  AND p.provider <> 'CASH'
                  AND r.status = 'COMPLETED'
                  AND NOT EXISTS (SELECT 1 FROM settlement_items si WHERE si.refund_id = r.id)
                ORDER BY r.created_at ASC
                FOR UPDATE OF r
                """,
                lotId
        );

        if (unsettledPayments.isEmpty() && unsettledRefunds.isEmpty()) {
            throw new ApiException(
                    ErrorCode.VALIDATION_ERROR,
                    "Bãi xe không còn giao dịch thanh toán online hợp lệ nào chưa đối soát để chi trả"
            );
        }

        long gross = unsettledPayments.stream().mapToLong(r -> ((Number) r.get("amount")).longValue()).sum();
        long refund = unsettledRefunds.stream().mapToLong(r -> ((Number) r.get("amount")).longValue()).sum();
        long netBeforeComm = gross - refund;
        if (netBeforeComm <= 0) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Số tiền thực nhận sau hoàn tiền phải lớn hơn 0 ₫ để tạo chi trả");
        }
        long commission = Math.round(netBeforeComm * currentRate);
        long netPayout = netBeforeComm - commission;

        UUID settlementId = UUID.randomUUID();
        Instant periodStart = now.minus(30, ChronoUnit.DAYS);
        try {
            jdbcTemplate.update(
                    """
                    INSERT INTO settlements
                      (id, lot_id, period_start, period_end, gross_online_amount, refund_amount, commission_amount, net_payout_amount, status, transfer_ref, paid_by, paid_at, idempotency_key)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'PAID', ?, ?, ?, ?)
                    """,
                    settlementId, lotId, Timestamp.from(periodStart), Timestamp.from(now),
                    gross, refund, commission, netPayout, transferRef, principal.userId(), Timestamp.from(now), idemKey
            );
            for (Map<String, Object> p : unsettledPayments) {
                long amt = ((Number) p.get("amount")).longValue();
                long itemComm = Math.round(amt * currentRate);
                jdbcTemplate.update(
                        "INSERT INTO settlement_items (settlement_id, payment_id, gross_delta, commission_delta, net_delta) VALUES (?, ?, ?, ?, ?)",
                        settlementId, p.get("id"), amt, itemComm, amt - itemComm
                );
            }
            for (Map<String, Object> r : unsettledRefunds) {
                long amt = ((Number) r.get("amount")).longValue();
                long itemComm = Math.round(amt * currentRate);
                jdbcTemplate.update(
                        "INSERT INTO settlement_items (settlement_id, refund_id, gross_delta, commission_delta, net_delta) VALUES (?, ?, ?, ?, ?)",
                        settlementId, r.get("id"), -amt, -itemComm, -(amt - itemComm)
                );
            }
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(ErrorCode.VERSION_CONFLICT, "Giao dịch đối soát hoặc mã chứng từ chuyển khoản đã tồn tại (chống chi trả trùng)");
        }

        SettlementItemDto result = new SettlementItemDto(
                settlementId, lotId, lotName, ownerName,
                gross, refund, commission, netPayout,
                0L, 0L, 0L,
                "PAID", transferRef, now
        );
        saveIdempotencyRecord(scope, idemKey, reqHash, settlementId, result, now);
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("status", "PAID");
        after.put("grossOnlineAmount", gross);
        after.put("refundAmount", refund);
        after.put("commissionAmount", commission);
        after.put("netPayoutAmount", netPayout);
        after.put("paymentItems", unsettledPayments.size());
        after.put("refundItems", unsettledRefunds.size());
        after.put("transferRef", transferRef);
        auditService.record(
                principal.userId(),
                lotId,
                "PARTNER_SETTLEMENT_PAID",
                "SETTLEMENT",
                settlementId,
                null,
                after,
                reason
        );
        return result;
    }

    private record UnsettledSummary(long gross, long refund, long commission, long net) {}

    private UnsettledSummary calculateUnsettledForLot(UUID lotId, double currentRate) {
        Long grossObj = jdbcTemplate.queryForObject(
                """
                SELECT COALESCE(SUM(p.amount), 0)
                FROM payments p
                WHERE p.lot_id = ?
                  AND p.status IN ('PAID', 'PARTIALLY_REFUNDED')
                  AND p.provider <> 'CASH'
                  AND NOT EXISTS (SELECT 1 FROM settlement_items si WHERE si.payment_id = p.id)
                """,
                Long.class,
                lotId
        );
        Long refundObj = jdbcTemplate.queryForObject(
                """
                SELECT COALESCE(SUM(r.amount), 0)
                FROM refunds r
                JOIN payments p ON p.id = r.payment_id
                WHERE p.lot_id = ?
                  AND p.provider <> 'CASH'
                  AND r.status = 'COMPLETED'
                  AND NOT EXISTS (SELECT 1 FROM settlement_items si WHERE si.refund_id = r.id)
                """,
                Long.class,
                lotId
        );
        long gross = grossObj == null ? 0L : grossObj;
        long refund = refundObj == null ? 0L : refundObj;
        long base = Math.max(0L, gross - refund);
        long comm = Math.round(base * currentRate);
        return new UnsettledSummary(gross, refund, comm, Math.max(0L, base - comm));
    }

    private void saveIdempotencyRecord(String scope,
                                       String idemKey,
                                       String reqHash,
                                       UUID settlementId,
                                       SettlementItemDto response,
                                       Instant now) {
        try {
            String bodyJson = objectMapper.writeValueAsString(response);
            jdbcTemplate.update(
                    """
                    INSERT INTO idempotency_records (scope, operation, idempotency_key, request_hash, status, result_ref, response_status, response_body, expires_at)
                    VALUES (?, ?, ?, ?, 'COMPLETED', ?, 200, ?::jsonb, ?)
                    """,
                    scope, IDEMPOTENCY_OP, idemKey, reqHash, settlementId.toString(), bodyJson, Timestamp.from(now.plus(24, ChronoUnit.HOURS))
            );
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(ErrorCode.VERSION_CONFLICT, "Yêu cầu đối soát bị trùng khóa Idempotency");
        } catch (Exception ex) {
            throw new ApiException(ErrorCode.INTERNAL_ERROR, "Không thể lưu bản ghi idempotency cho giao dịch đối soát");
        }
    }

    private String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }
}
