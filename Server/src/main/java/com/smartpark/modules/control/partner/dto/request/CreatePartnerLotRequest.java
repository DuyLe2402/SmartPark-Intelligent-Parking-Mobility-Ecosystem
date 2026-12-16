package com.smartpark.modules.control.partner.dto.request;

public record CreatePartnerLotRequest(
        String lotName,
        String address,
        String ownerFullName,
        String ownerEmail,
        String ownerPhone,
        String lotType,
        String operatingMode,
        String environment,
        int motorbikeCapacity,
        int carCapacity
) {}
