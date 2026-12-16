package com.smartpark.modules.partner.staff.dto.response;

import java.util.UUID;

public record StaffMemberDto(
        UUID roleGrantId,
        UUID userId,
        String smartId,
        String fullName,
        String email,
        String phone,
        String role,
        String status,
        boolean mustChangePassword
) {}
