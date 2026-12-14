package com.smartpark.common.domain;

/**
 * Canonical SmartPark RBAC roles (SRS V4.2 Section II.1 & Rule 05).
 */
public enum RoleName {
    DRIVER(PortalType.GO, false),
    GUEST(PortalType.GO, false),
    GUARD(PortalType.PARTNER, true),
    MANAGER(PortalType.PARTNER, true),
    OWNER(PortalType.PARTNER, true),
    SYS_SUPPORT(PortalType.CONTROL, false),
    SYS_ACCOUNTANT(PortalType.CONTROL, false),
    SYS_ADMIN(PortalType.CONTROL, false);

    private final PortalType portalType;
    private final boolean lotScoped;

    RoleName(PortalType portalType, boolean lotScoped) {
        this.portalType = portalType;
        this.lotScoped = lotScoped;
    }

    public PortalType portalType() {
        return portalType;
    }

    public boolean requiresLotScope() {
        return lotScoped;
    }

    public boolean isControlRole() {
        return portalType == PortalType.CONTROL;
    }

    public boolean isPartnerRole() {
        return portalType == PortalType.PARTNER;
    }

    public boolean isGoRole() {
        return portalType == PortalType.GO;
    }
}
