package com.smartpark.common.security;

import com.smartpark.common.domain.PortalType;
import com.smartpark.common.domain.RoleName;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Issues and verifies short-lived HS256 Access JWTs (default 10 minutes per SRS BE-03).
 */
@Service
public class JwtService {

    private final JwtProperties properties;
    private final Clock clock;
    private final SecretKey signingKey;

    public JwtService(JwtProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
        if (properties.secret() == null || properties.secret().getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("smartpark.security.jwt.secret must be configured with at least 32 bytes");
        }
        this.signingKey = Keys.hmacShaKeyFor(properties.secret().getBytes(StandardCharsets.UTF_8));
    }

    public String issueAccessToken(SmartParkPrincipal principal) {
        Instant now = clock.instant();
        Instant expiresAt = now.plusSeconds(properties.accessTtlSeconds());
        List<Map<String, String>> grantClaims = principal.grants().stream()
                .map(g -> g.lotId() == null
                        ? Map.of("role", g.role().name())
                        : Map.of("role", g.role().name(), "lotId", g.lotId().toString()))
                .toList();

        return Jwts.builder()
                .issuer(properties.issuer())
                .subject(principal.userId().toString())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiresAt))
                .claim("sid", principal.authSessionId().toString())
                .claim("smartId", principal.smartId())
                .claim("portal", principal.portal().name())
                .claim("grants", grantClaims)
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();
    }

    @SuppressWarnings("unchecked")
    public Optional<SmartParkPrincipal> parseAccessToken(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(signingKey)
                    .requireIssuer(properties.issuer())
                    .clock(() -> Date.from(clock.instant()))
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();

            UUID userId = UUID.fromString(claims.getSubject());
            UUID authSessionId = UUID.fromString(claims.get("sid", String.class));
            String smartId = claims.get("smartId", String.class);
            PortalType portal = PortalType.valueOf(claims.get("portal", String.class));

            List<SmartParkPrincipal.RoleGrant> grants = new ArrayList<>();
            Object rawGrants = claims.get("grants");
            if (rawGrants instanceof List<?> list) {
                for (Object item : list) {
                    if (item instanceof Map<?, ?> map) {
                        RoleName role = RoleName.valueOf(String.valueOf(map.get("role")));
                        Object rawLotId = map.get("lotId");
                        UUID lotId = rawLotId != null ? UUID.fromString(String.valueOf(rawLotId)) : null;
                        grants.add(new SmartParkPrincipal.RoleGrant(role, lotId));
                    }
                }
            }
            return Optional.of(new SmartParkPrincipal(userId, smartId, portal, authSessionId, grants));
        } catch (JwtException | IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    public long accessTtlSeconds() {
        return properties.accessTtlSeconds();
    }

    public long refreshTtlSeconds() {
        return properties.refreshTtlSeconds();
    }
}
