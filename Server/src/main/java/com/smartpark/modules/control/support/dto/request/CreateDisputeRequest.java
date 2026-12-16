package com.smartpark.modules.control.support.dto.request;

import java.util.UUID;

public record CreateDisputeRequest(
        String smartId,
        UUID lotId,
        String subject,
        String message
) {}
