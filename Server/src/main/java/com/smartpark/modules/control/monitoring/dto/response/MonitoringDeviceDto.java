package com.smartpark.modules.control.monitoring.dto.response;

import java.time.Instant;
import java.util.UUID;

public record MonitoringDeviceDto(
        UUID id,
        String name,
        UUID lotId,
        String lotName,
        String gateCode,
        String connectionType,
        String status,
        Integer latencyMs,
        String telemetryMode,
        String pendingCommand,
        Instant lastHeartbeatAt,
        Instant lastSeenAt
) {}
