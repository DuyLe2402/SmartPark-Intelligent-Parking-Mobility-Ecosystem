package com.smartpark.modules.control.shared;

import com.smartpark.common.api.ApiException;
import com.smartpark.common.api.ErrorCode;

/**
 * Shared HTTP header parsing utilities for optimistic-locking Control endpoints.
 */
public final class ControlHttpHeaderSupport {

    private ControlHttpHeaderSupport() {
    }

    public static Integer parseOptionalVersion(String ifMatch) {
        if (ifMatch == null || ifMatch.isBlank()) {
            return null;
        }
        String clean = ifMatch.trim().replace("W/", "").replace("\"", "");
        try {
            return Integer.parseInt(clean);
        } catch (NumberFormatException ex) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Header If-Match không đúng định dạng phiên bản số nguyên");
        }
    }
}
