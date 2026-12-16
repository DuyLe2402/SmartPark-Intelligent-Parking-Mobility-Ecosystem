package com.smartpark.modules.partner.device.dto.request;

public record PartnerDeviceActionRequest(
        String action,
        String reason
) {}
