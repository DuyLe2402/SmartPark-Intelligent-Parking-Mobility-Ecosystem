package com.smartpark.modules.partner.support.dto.response;

import java.time.Instant;
import java.util.UUID;

public record PartnerSupportTicketDto(
        UUID id,
        String code,
        Instant createdAt,
        String requesterName,
        String subject,
        String status,
        String latestMessage,
        int messageCount,
        Instant closedAt
) {}
