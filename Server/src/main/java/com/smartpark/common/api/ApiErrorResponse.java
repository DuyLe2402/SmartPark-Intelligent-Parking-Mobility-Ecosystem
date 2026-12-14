package com.smartpark.common.api;

import java.util.List;

/**
 * Unified JSON error envelope per SRS V4.2 Section V.6 & V.8.
 * Never exposes stack traces, internal class names, or secrets.
 */
public record ApiErrorResponse(
        String code,
        String message,
        List<FieldErrorItem> fieldErrors,
        String requestId
) {
    public record FieldErrorItem(String field, String message) {
    }

    public static ApiErrorResponse of(ErrorCode code, String requestId) {
        return new ApiErrorResponse(code.name(), code.defaultMessage(), List.of(), requestId);
    }

    public static ApiErrorResponse of(ErrorCode code, String message, String requestId) {
        String resolved = (message == null || message.isBlank()) ? code.defaultMessage() : message;
        return new ApiErrorResponse(code.name(), resolved, List.of(), requestId);
    }

    public static ApiErrorResponse of(ErrorCode code, String message, List<FieldErrorItem> fieldErrors, String requestId) {
        String resolved = (message == null || message.isBlank()) ? code.defaultMessage() : message;
        return new ApiErrorResponse(code.name(), resolved, fieldErrors == null ? List.of() : List.copyOf(fieldErrors), requestId);
    }
}
