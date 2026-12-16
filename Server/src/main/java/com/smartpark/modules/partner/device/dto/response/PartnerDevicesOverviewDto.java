package com.smartpark.modules.partner.device.dto.response;

import java.util.List;
import java.util.UUID;

public record PartnerDevicesOverviewDto(
        UUID lotId,
        int totalDevices,
        int onlineDevices,
        int warningDevices,
        long openIncidents,
        boolean hasLiveHardwareTelemetry,
        List<PartnerDeviceDto> devices
) {}
