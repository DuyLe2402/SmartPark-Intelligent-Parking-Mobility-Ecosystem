package com.smartpark.modules.parking.api.dto.request;

public record GatePayRequest(
        String exitPlate,
        String qrToken,
        String manualOverrideReason
) {}
