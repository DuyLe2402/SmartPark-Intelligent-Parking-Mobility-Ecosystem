package com.smartpark.common.security;

import com.smartpark.common.domain.PortalType;
import com.smartpark.common.domain.RoleName;

import java.security.Principal;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Authenticated principal derived strictly from server-verified JWT + active auth session (SRS BE-03).
 */
public record SmartParkPrincipal(
        UUID userId,
        String smartId,
        PortalType portal,
        UUID authSessionId,
        List<RoleGrant> grants
) implements Principal {

    public record RoleGrant(RoleName role, UUID lotId) {
    }

    public SmartParkPrincipal {
        grants = grants == null ? List.of() : List.copyOf(grants);
    }

    @Override
    public String getName() {
        return userId.toString();
    }

    public boolean hasPlatformRole(RoleName... allowedRoles) {
        Set<RoleName> allowed = Set.of(allowedRoles);
        return grants.stream().anyMatch(g -> g.lotId() == null && allowed.contains(g.role()));
    }

    public boolean hasLotRole(UUID lotId, RoleName... allowedRoles) {
        if (lotId == null) {
            return false;
        }
        Set<RoleName> allowed = Set.of(allowedRoles);
        return grants.stream().anyMatch(g -> lotId.equals(g.lotId()) && allowed.contains(g.role()));
    }

    public Set<RoleName> rolesForLot(UUID lotId) {
        if (lotId == null) {
            return Set.of();
        }
        return grants.stream()
                .filter(g -> lotId.equals(g.lotId()))
                .map(RoleGrant::role)
                .collect(Collectors.toUnmodifiableSet());
    }

    public Set<UUID> accessibleLotIds() {
        return grants.stream()
                .map(RoleGrant::lotId)
                .filter(id -> id != null)
                .collect(Collectors.toUnmodifiableSet());
    }
}
