package com.smartpark.modules.identity.api;

import com.smartpark.common.domain.PortalType;
import com.smartpark.common.domain.RoleName;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record LoginRequest(
            @NotBlank(message = "Vui lòng nhập email, số điện thoại hoặc SmartID")
            @Size(max = 254, message = "Tài khoản đăng nhập tối đa 254 ký tự")
            String identifier,

            @NotBlank(message = "Vui lòng nhập mật khẩu")
            @Size(min = 6, max = 128, message = "Mật khẩu phải từ 6 đến 128 ký tự")
            String password,

            @NotNull(message = "Thiếu thông tin cổng đăng nhập")
            PortalType portal,

            @Size(max = 12, message = "Mã xác thực 2FA tối đa 12 ký tự")
            String totpCode,

            @Size(max = 120, message = "Tên thiết bị tối đa 120 ký tự")
            String deviceLabel
    ) {
    }

    public record RefreshRequest(
            String refreshToken,
            @Size(max = 120, message = "Tên thiết bị tối đa 120 ký tự")
            String deviceLabel
    ) {
    }

    public record RoleGrantDto(RoleName role, UUID lotId) {
    }

    public record AuthTokenResponse(
            String accessToken,
            String tokenType,
            long expiresIn,
            UUID userId,
            String smartId,
            String fullName,
            PortalType portal,
            List<RoleGrantDto> roles
    ) {
    }

    public record AuthenticatedUserResponse(
            UUID userId,
            String smartId,
            String fullName,
            String email,
            String phoneMasked,
            PortalType portal,
            boolean twoFaEnabled,
            List<RoleGrantDto> roles,
            Instant serverTimeUtc
    ) {
    }
}
