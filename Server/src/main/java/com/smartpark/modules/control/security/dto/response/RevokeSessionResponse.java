package com.smartpark.modules.control.security.dto.response;

import java.util.UUID;

public record RevokeSessionResponse(
        UUID sessionId,
        boolean revoked
) {}
