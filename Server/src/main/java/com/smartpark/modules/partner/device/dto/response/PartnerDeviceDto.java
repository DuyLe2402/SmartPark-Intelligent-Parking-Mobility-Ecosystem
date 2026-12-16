package com.smartpark.modules.partner.device.dto.response;

import java.time.Instant;
import java.util.UUID;

public record PartnerDeviceDto(
        UUID id,
        String name,
        String gateCode,
        String connectionType,
        String status,
        Integer latencyMs,
        String telemetryMode,
        String pendingCommand,
        Instant lastHeartbeatAt,
        Instant lastSeenAt
) {}
