package com.smartpark.common.security;

import java.util.UUID;

/**
 * Port allowing security filter to verify whether an auth_session is still active and non-revoked (SRS BE-03).
 */
public interface AuthSessionVerifier {
    boolean isSessionActive(UUID authSessionId);
}
