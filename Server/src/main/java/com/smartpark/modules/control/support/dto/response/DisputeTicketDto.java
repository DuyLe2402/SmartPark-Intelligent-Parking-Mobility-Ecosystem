package com.smartpark.modules.control.support.dto.response;

import java.time.Instant;
import java.util.UUID;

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
