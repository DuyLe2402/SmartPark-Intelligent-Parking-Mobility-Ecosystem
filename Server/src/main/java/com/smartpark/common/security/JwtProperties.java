package com.smartpark.common.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "smartpark.security.jwt")
public record JwtProperties(
        String issuer,
        String secret,
        long accessTtlSeconds,
        long refreshTtlSeconds,
        String refreshCookieName,
        boolean refreshCookieSecure
) {
    public JwtProperties {
        if (issuer == null || issuer.isBlank()) {
            issuer = "smartpark-server";
        }
        if (accessTtlSeconds <= 0) {
            accessTtlSeconds = 600;
        }
        if (refreshTtlSeconds <= 0) {
            refreshTtlSeconds = 604800;
        }
        if (refreshCookieName == null || refreshCookieName.isBlank()) {
            refreshCookieName = "sp_refresh_token";
        }
    }
}
