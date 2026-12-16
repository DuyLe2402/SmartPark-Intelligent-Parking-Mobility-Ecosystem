package com.smartpark.modules.parking.api.dto.request;

public record GateExitRequest(
        String exitPlate,
        String qrToken,
        String manualOverrideReason
) {}
