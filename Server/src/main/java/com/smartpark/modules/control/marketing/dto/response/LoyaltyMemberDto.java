package com.smartpark.modules.control.marketing.dto.response;

import java.util.UUID;

public record LoyaltyMemberDto(
        UUID accountId,
        String smartId,
        String fullName,
        String tier,
        int pointsBalance,
        int lifetimePoints
) {}
