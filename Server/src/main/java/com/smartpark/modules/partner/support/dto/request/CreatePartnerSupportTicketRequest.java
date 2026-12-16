package com.smartpark.modules.partner.support.dto.request;

public record CreatePartnerSupportTicketRequest(
        String subject,
        String message
) {}
