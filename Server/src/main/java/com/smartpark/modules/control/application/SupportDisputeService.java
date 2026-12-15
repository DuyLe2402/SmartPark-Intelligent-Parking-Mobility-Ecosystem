package com.smartpark.modules.control.application;

import com.smartpark.common.api.ApiException;
import com.smartpark.common.api.ErrorCode;
import com.smartpark.common.domain.RoleName;
import com.smartpark.common.security.SmartParkPrincipal;
import com.smartpark.common.security.TenantAuthorizationService;
import com.smartpark.modules.audit.application.AuditService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Domain service for Customer Support & Dispute Resolution (SRS S11, S38).
 * Never defaults customer SmartID, validates lot references, and enforces strict state transitions:
 * OPEN -> IN_PROGRESS | RESOLVED
 * IN_PROGRESS -> RESOLVED | CLOSED
 * RESOLVED -> CLOSED | IN_PROGRESS (reopen for follow-up before final close)
 * CLOSED -> terminal (cannot reopen)
 */
@Service
public class SupportDisputeService {

    private static final Map<String, Set<String>> ALLOWED_TRANSITIONS = Map.of(
            "OPEN", Set.of("IN_PROGRESS", "RESOLVED"),
            "IN_PROGRESS", Set.of("RESOLVED", "CLOSED"),
            "RESOLVED", Set.of("CLOSED", "IN_PROGRESS"),
            "CLOSED", Set.of()
    );

    private final JdbcTemplate jdbcTemplate;
    private final TenantAuthorizationService tenantAuthorizationService;
    private final AuditService auditService;

    public SupportDisputeService(JdbcTemplate jdbcTemplate,
                                 TenantAuthorizationService tenantAuthorizationService,
                                 AuditService auditService) {
        this.jdbcTemplate = jdbcTemplate;
        this.tenantAuthorizationService = tenantAuthorizationService;
        this.auditService = auditService;
    }

    public record DisputeTicketDto(
            UUID id,
            String code,
            Instant createdAt,
            UUID userId,
            String customerName,
            String smartId,
            UUID lotId,
            String lotName,
            String subject,
            String status,
            boolean escalated,
            String latestMessage,
            int messageCount,
            Instant closedAt
    ) {}

    public record CreateDisputeRequest(String smartId, UUID lotId, String subject, String message) {}

    public record UpdateDisputeRequest(String status, String resolutionNote) {}

    @Transactional(readOnly = true)
    public List<DisputeTicketDto> listDisputes() {
        tenantAuthorizationService.requireControlRole(RoleName.SYS_ADMIN, RoleName.SYS_SUPPORT, RoleName.SYS_ACCOUNTANT);
        return jdbcTemplate.query(
                """
                SELECT st.id, st.created_at, st.user_id, u.full_name, u.smart_id,
                       st.lot_id, COALESCE(l.name, 'Toàn nền tảng') AS lot_name,
                       st.subject, st.status, st.escalated_to_system, st.closed_at,
                       (SELECT COUNT(*) FROM ticket_messages tm WHERE tm.ticket_id = st.id) AS msg_count,
                       (SELECT tm.body FROM ticket_messages tm WHERE tm.ticket_id = st.id ORDER BY tm.created_at DESC LIMIT 1) AS latest_msg
                FROM support_tickets st
                JOIN users u ON u.id = st.user_id
                LEFT JOIN lots l ON l.id = st.lot_id
                ORDER BY CASE st.status WHEN 'OPEN' THEN 1 WHEN 'IN_PROGRESS' THEN 2 WHEN 'RESOLVED' THEN 3 ELSE 4 END, st.created_at DESC
                """,
                (rs, rowNum) -> {
                    UUID id = (UUID) rs.getObject("id");
                    Timestamp closedTs = rs.getTimestamp("closed_at");
                    return new DisputeTicketDto(
                            id,
                            "DISP-" + id.toString().substring(0, 6).toUpperCase(Locale.ROOT),
                            rs.getTimestamp("created_at").toInstant(),
                            (UUID) rs.getObject("user_id"),
                            rs.getString("full_name"),
                            rs.getString("smart_id"),
                            (UUID) rs.getObject("lot_id"),
                            rs.getString("lot_name"),
                            rs.getString("subject"),
                            rs.getString("status"),
                            rs.getBoolean("escalated_to_system"),
                            rs.getString("latest_msg"),
                            rs.getInt("msg_count"),
                            closedTs != null ? closedTs.toInstant() : null
                    );
                }
        );
    }

    @Transactional
    public DisputeTicketDto createDispute(CreateDisputeRequest request) {
        SmartParkPrincipal principal = tenantAuthorizationService.requireControlRole(RoleName.SYS_ADMIN, RoleName.SYS_SUPPORT);
        if (request == null || request.smartId() == null || request.smartId().isBlank()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Vui lòng nhập SmartID khách hàng (không tự động gán mặc định)");
        }
        if (request.subject() == null || request.subject().trim().length() < 5) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Tiêu đề phiếu khiếu nại phải có ít nhất 5 ký tự");
        }
        String smartId = request.smartId().trim().toUpperCase(Locale.ROOT);
        List<UUID> users = jdbcTemplate.query(
                "SELECT id FROM users WHERE UPPER(smart_id) = ? LIMIT 1",
                (rs, rowNum) -> (UUID) rs.getObject("id"),
                smartId
        );
        if (users.isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy khách hàng có SmartID " + smartId);
        }

        if (request.lotId() != null) {
            Integer lotExists = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM lots WHERE id = ?", Integer.class, request.lotId());
            if (lotExists == null || lotExists == 0) {
                throw new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy bãi xe được gắn với phiếu tranh chấp");
            }
        }

        UUID ticketId = UUID.randomUUID();
        jdbcTemplate.update(
                """
                INSERT INTO support_tickets (id, user_id, lot_id, subject, status, escalated_to_system, assignee_id)
                VALUES (?, ?, ?, ?, 'OPEN', TRUE, ?)
                """,
                ticketId, users.getFirst(), request.lotId(), request.subject().trim(), principal.userId()
        );
        String msg = (request.message() == null || request.message().isBlank())
                ? "Tiếp nhận yêu cầu hỗ trợ từ tổng đài CSKH."
                : request.message().trim();
        jdbcTemplate.update(
                "INSERT INTO ticket_messages (ticket_id, sender_id, body) VALUES (?, ?, ?)",
                ticketId, principal.userId(), msg
        );
        auditService.record(
                principal.userId(),
                request.lotId(),
                "SUPPORT_DISPUTE_CREATED",
                "SUPPORT_TICKET",
                ticketId,
                null,
                Map.of("subject", request.subject().trim(), "smartId", smartId, "status", "OPEN"),
                "Tạo phiếu tranh chấp / CSKH mới"
        );
        return listDisputes().stream().filter(d -> d.id().equals(ticketId)).findFirst().orElseThrow();
    }

    @Transactional
    public DisputeTicketDto updateDispute(UUID ticketId, UpdateDisputeRequest request) {
        SmartParkPrincipal principal = tenantAuthorizationService.requireControlRole(RoleName.SYS_ADMIN, RoleName.SYS_SUPPORT);
        if (request == null || request.status() == null || request.status().isBlank()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Vui lòng chọn trạng thái cần cập nhật");
        }
        String nextStatus = ControlCredentialSupport.requireValidEnum(
                request.status(),
                Set.of("OPEN", "IN_PROGRESS", "RESOLVED", "CLOSED"),
                "Trạng thái phiếu tranh chấp"
        );

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id, lot_id, status FROM support_tickets WHERE id = ? FOR UPDATE",
                ticketId
        );
        if (rows.isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy phiếu khiếu nại / tranh chấp");
        }
        String prevStatus = (String) rows.getFirst().get("status");
        UUID lotId = (UUID) rows.getFirst().get("lot_id");

        if ("CLOSED".equals(prevStatus)) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Phiếu tranh chấp đã đóng (CLOSED), không thể thay đổi trạng thái");
        }
        Set<String> allowedNext = ALLOWED_TRANSITIONS.getOrDefault(prevStatus, Set.of());
        if (!allowedNext.contains(nextStatus)) {
            throw new ApiException(
                    ErrorCode.VALIDATION_ERROR,
                    "Không thể chuyển trạng thái phiếu từ " + prevStatus + " sang " + nextStatus
            );
        }

        String note = request.resolutionNote() == null ? "" : request.resolutionNote().trim();
        if (("RESOLVED".equals(nextStatus) || "CLOSED".equals(nextStatus)) && note.length() < 5) {
            throw new ApiException(
                    ErrorCode.VALIDATION_ERROR,
                    "Vui lòng nhập ghi chú kết luận xử lý (tối thiểu 5 ký tự) khi chuyển sang " + nextStatus
            );
        }
        if (note.isEmpty()) {
            note = "Chuyển trạng thái phiếu từ " + prevStatus + " sang " + nextStatus;
        }

        if ("CLOSED".equals(nextStatus)) {
            jdbcTemplate.update(
                    "UPDATE support_tickets SET status = 'CLOSED', assignee_id = ?, closed_at = now() WHERE id = ?",
                    principal.userId(), ticketId
            );
        } else {
            jdbcTemplate.update(
                    "UPDATE support_tickets SET status = ?, assignee_id = ?, closed_at = NULL WHERE id = ?",
                    nextStatus, principal.userId(), ticketId
            );
        }
        jdbcTemplate.update(
                "INSERT INTO ticket_messages (ticket_id, sender_id, body) VALUES (?, ?, ?)",
                ticketId, principal.userId(), note
        );
        auditService.record(
                principal.userId(),
                lotId,
                "SUPPORT_DISPUTE_UPDATED",
                "SUPPORT_TICKET",
                ticketId,
                Map.of("status", prevStatus),
                Map.of("status", nextStatus),
                note
        );
        return listDisputes().stream().filter(d -> d.id().equals(ticketId)).findFirst().orElseThrow();
    }
}
