package com.smartpark.modules.control.monitoring.dto.request;

public record DeviceActionRequest(
        String action,
        String reason
) {}
