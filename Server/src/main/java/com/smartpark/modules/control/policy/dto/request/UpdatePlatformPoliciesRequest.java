package com.smartpark.modules.control.policy.dto.request;

public record UpdatePlatformPoliciesRequest(
        double commissionRatePercent,
        int defaultHoldMinutes,
        long defaultPostpaidLimitVnd,
        int overdueLockDays,
        boolean announcementActive,
        String systemAnnouncement,
        Integer expectedVersion,
        String reason
) {}
