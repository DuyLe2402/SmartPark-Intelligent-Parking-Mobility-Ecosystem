package com.smartpark.common.domain;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Parking session lifecycle state machine (SRS BR-V3-04, BE-06).
 * Critical invariant: PAID is NOT COMPLETED (physical exit confirmation is a distinct step).
 */
public enum SessionStatus {
    ACTIVE,
    AWAITING_PAYMENT,
    PAID,
    COMPLETED,
    EXCEPTION,
    CANCELLED;

    private static final Map<SessionStatus, Set<SessionStatus>> ALLOWED_TRANSITIONS = new EnumMap<>(SessionStatus.class);

    static {
        ALLOWED_TRANSITIONS.put(ACTIVE, EnumSet.of(AWAITING_PAYMENT, PAID, EXCEPTION, CANCELLED));
        ALLOWED_TRANSITIONS.put(AWAITING_PAYMENT, EnumSet.of(PAID, EXCEPTION, CANCELLED));
        ALLOWED_TRANSITIONS.put(PAID, EnumSet.of(COMPLETED, EXCEPTION));
        ALLOWED_TRANSITIONS.put(EXCEPTION, EnumSet.of(ACTIVE, AWAITING_PAYMENT, PAID, COMPLETED, CANCELLED));
        ALLOWED_TRANSITIONS.put(COMPLETED, EnumSet.noneOf(SessionStatus.class));
        ALLOWED_TRANSITIONS.put(CANCELLED, EnumSet.noneOf(SessionStatus.class));
    }

    public boolean canTransitionTo(SessionStatus target) {
        return ALLOWED_TRANSITIONS.getOrDefault(this, Set.of()).contains(target);
    }

    public boolean occupiesLotCapacity() {
        return this == ACTIVE || this == AWAITING_PAYMENT || this == PAID || this == EXCEPTION;
    }
}
