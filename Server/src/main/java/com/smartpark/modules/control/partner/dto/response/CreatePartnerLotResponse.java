package com.smartpark.modules.control.partner.dto.response;

import java.util.UUID;

public record CreatePartnerLotResponse(
        UUID lotId,
        String lotName,
        UUID ownerUserId,
        String ownerName,
        String status,
        boolean newOwnerAccountCreated,
        boolean mustChangePassword
) {}
