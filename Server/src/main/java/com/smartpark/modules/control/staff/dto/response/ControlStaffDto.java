package com.smartpark.modules.control.staff.dto.response;

import java.time.Instant;
import java.util.UUID;

public record ControlStaffDto(
        UUID roleGrantId,
        UUID userId,
        String smartId,
        String fullName,
        String email,
        String phone,
        String role,
        String status,
        boolean twoFaEnabled,
        boolean mustChangePassword,
        Instant createdAt
) {}
