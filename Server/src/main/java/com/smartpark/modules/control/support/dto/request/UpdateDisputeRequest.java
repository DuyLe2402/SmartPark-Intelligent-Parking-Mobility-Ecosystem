package com.smartpark.modules.control.support.dto.request;

public record UpdateDisputeRequest(
        String status,
        String resolutionNote
) {}
