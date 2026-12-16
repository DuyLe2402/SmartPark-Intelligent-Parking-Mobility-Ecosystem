package com.smartpark.modules.control.staff.dto.request;

public record CreateControlStaffRequest(
        String fullName,
        String email,
        String phone,
        String role
) {}
