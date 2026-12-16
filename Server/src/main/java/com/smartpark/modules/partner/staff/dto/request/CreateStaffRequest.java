package com.smartpark.modules.partner.staff.dto.request;

public record CreateStaffRequest(
        String fullName,
        String email,
        String phone,
        String role
) {}
