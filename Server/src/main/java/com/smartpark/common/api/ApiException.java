package com.smartpark.common.api;

import java.util.List;

/**
 * Domain/application exception mapped to a stable HTTP status, ErrorCode, and Vietnamese message.
 */
public class ApiException extends RuntimeException {

    private final ErrorCode errorCode;
    private final List<ApiErrorResponse.FieldErrorItem> fieldErrors;

    public ApiException(ErrorCode errorCode) {
        this(errorCode, errorCode.defaultMessage(), List.of());
    }

    public ApiException(ErrorCode errorCode, String message) {
        this(errorCode, message, List.of());
    }

    public ApiException(ErrorCode errorCode, String message, List<ApiErrorResponse.FieldErrorItem> fieldErrors) {
        super((message == null || message.isBlank()) ? errorCode.defaultMessage() : message);
        this.errorCode = errorCode;
        this.fieldErrors = fieldErrors == null ? List.of() : List.copyOf(fieldErrors);
    }

    public ErrorCode errorCode() {
        return errorCode;
    }

    public List<ApiErrorResponse.FieldErrorItem> fieldErrors() {
        return fieldErrors;
    }
}
