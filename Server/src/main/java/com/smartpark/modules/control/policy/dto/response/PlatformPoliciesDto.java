package com.smartpark.modules.control.policy.dto.response;

import java.time.Instant;

public record PlatformPoliciesDto(
        int version,
        Instant effectiveAt,
        double commissionRatePercent,
        int defaultHoldMinutes,
        long defaultPostpaidLimitVnd,
        int overdueLockDays,
        boolean announcementActive,
        String systemAnnouncement
) {}
