package com.smartpark.modules.partner.support;

import com.smartpark.common.api.ApiException;
import com.smartpark.common.api.ErrorCode;
import com.smartpark.common.domain.RoleName;
import com.smartpark.common.security.SmartParkPrincipal;
import com.smartpark.common.security.TenantAuthorizationService;
import com.smartpark.modules.audit.application.AuditService;
import com.smartpark.modules.partner.support.dto.request.CreatePartnerSupportTicketRequest;
import com.smartpark.modules.partner.support.dto.response.PartnerSupportTicketDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Live Partner Support Tickets Service (SRS A39-A42).
 * Persists tickets into support_tickets + ticket_messages escalated to SmartPark Control.
 */
@Service
public class PartnerSupportService {

    private final JdbcTemplate jdbcTemplate;
    private final TenantAuthorizationService tenantAuthorizationService;
    private final AuditService auditService;

    public PartnerSupportService(JdbcTemplate jdbcTemplate,
                                 TenantAuthorizationService tenantAuthorizationService,
                                 AuditService auditService) {
        this.jdbcTemplate = jdbcTemplate;
        this.tenantAuthorizationService = tenantAuthorizationService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<PartnerSupportTicketDto> listLotTickets(UUID lotId) {
        tenantAuthorizationService.requirePartnerLotAccess(lotId, RoleName.OWNER, RoleName.MANAGER, RoleName.GUARD);
        return jdbcTemplate.query("""
                SELECT st.id, st.created_at, u.full_name AS requester_name,
                       st.subject, st.status, st.closed_at,
                       (SELECT COUNT(*) FROM ticket_messages tm WHERE tm.ticket_id = st.id) AS msg_count,
                       (SELECT tm.body FROM ticket_messages tm WHERE tm.ticket_id = st.id ORDER BY tm.created_at DESC LIMIT 1) AS latest_msg
                FROM support_tickets st
                JOIN users u ON u.id = st.user_id
                WHERE st.lot_id = ?
                ORDER BY CASE st.status WHEN 'OPEN' THEN 1 WHEN 'IN_PROGRESS' THEN 2 WHEN 'RESOLVED' THEN 3 ELSE 4 END, st.created_at DESC
                LIMIT 30
                """, (rs, rowNum) -> {
            UUID id = (UUID) rs.getObject("id");
            Timestamp closedTs = rs.getTimestamp("closed_at");
            return new PartnerSupportTicketDto(
                    id,
                    "DISP-" + id.toString().substring(0, 6).toUpperCase(Locale.ROOT),
                    rs.getTimestamp("created_at").toInstant(),
                    rs.getString("requester_name"),
                    rs.getString("subject"),
                    rs.getString("status"),
                    rs.getString("latest_msg"),
                    rs.getInt("msg_count"),
                    closedTs != null ? closedTs.toInstant() : null
            );
        }, lotId);
    }

    @Transactional
    public PartnerSupportTicketDto createTicket(UUID lotId, CreatePartnerSupportTicketRequest request) {
        SmartParkPrincipal principal = tenantAuthorizationService.requirePartnerLotAccess(
                lotId, RoleName.OWNER, RoleName.MANAGER, RoleName.GUARD
        );
        if (request == null || request.subject() == null || request.subject().trim().length() < 5) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Tiêu đề yêu cầu hỗ trợ phải có ít nhất 5 ký tự");
        }
        String subject = request.subject().trim();
        String message = (request.message() == null || request.message().isBlank())
                ? subject
                : request.message().trim();

        UUID ticketId = UUID.randomUUID();
        jdbcTemplate.update("""
                INSERT INTO support_tickets (id, user_id, lot_id, subject, status, escalated_to_system)
                VALUES (?, ?, ?, ?, 'OPEN', TRUE)
                """, ticketId, principal.userId(), lotId, subject);

        jdbcTemplate.update(
                "INSERT INTO ticket_messages (ticket_id, sender_id, body) VALUES (?, ?, ?)",
                ticketId, principal.userId(), message
        );

        auditService.record(
                principal.userId(),
                lotId,
                "PARTNER_SUPPORT_TICKET_CREATED",
                "SUPPORT_TICKET",
                ticketId,
                null,
                Map.of("subject", subject, "status", "OPEN"),
                "Đối tác gửi yêu cầu hỗ trợ tới SmartPark Control"
        );

        return listLotTickets(lotId).stream()
                .filter(t -> t.id().equals(ticketId))
                .findFirst()
                .orElseThrow();
    }
}
