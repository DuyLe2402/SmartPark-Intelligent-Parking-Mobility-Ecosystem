package com.smartpark.common.api;

import com.smartpark.common.config.RequestIdFilter;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.ArrayList;
import java.util.List;

/**
 * Central REST exception handler enforcing SRS V4.2 V.6/V.8 unified Vietnamese error responses.
 * Never leaks stack traces, SQL constraint names, or internal implementation details.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ApiErrorResponse> handleApiException(ApiException ex) {
        return build(ex.errorCode(), ex.getMessage(), ex.fieldErrors());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidation(MethodArgumentNotValidException ex) {
        List<ApiErrorResponse.FieldErrorItem> fields = new ArrayList<>();
        ex.getBindingResult().getFieldErrors().forEach(err ->
                fields.add(new ApiErrorResponse.FieldErrorItem(err.getField(), err.getDefaultMessage())));
        ex.getBindingResult().getGlobalErrors().forEach(err ->
                fields.add(new ApiErrorResponse.FieldErrorItem(err.getObjectName(), err.getDefaultMessage())));
        return build(ErrorCode.VALIDATION_ERROR, ErrorCode.VALIDATION_ERROR.defaultMessage(), fields);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiErrorResponse> handleConstraintViolation(ConstraintViolationException ex) {
        List<ApiErrorResponse.FieldErrorItem> fields = ex.getConstraintViolations()
                .stream()
                .map(v -> new ApiErrorResponse.FieldErrorItem(v.getPropertyPath().toString(), v.getMessage()))
                .toList();
        return build(ErrorCode.VALIDATION_ERROR, "Dữ liệu không thỏa ràng buộc hợp lệ", fields);
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiErrorResponse> handleMissingParam(MissingServletRequestParameterException ex) {
        List<ApiErrorResponse.FieldErrorItem> fields = List.of(
                new ApiErrorResponse.FieldErrorItem(ex.getParameterName(), "Tham số là bắt buộc"));
        return build(ErrorCode.VALIDATION_ERROR, "Thiếu tham số bắt buộc: " + ex.getParameterName(), fields);
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    public ResponseEntity<ApiErrorResponse> handleMissingHeader(MissingRequestHeaderException ex) {
        List<ApiErrorResponse.FieldErrorItem> fields = List.of(
                new ApiErrorResponse.FieldErrorItem(ex.getHeaderName(), "Header là bắt buộc"));
        return build(ErrorCode.VALIDATION_ERROR, "Thiếu header bắt buộc: " + ex.getHeaderName(), fields);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        List<ApiErrorResponse.FieldErrorItem> fields = List.of(
                new ApiErrorResponse.FieldErrorItem(ex.getName(), "Giá trị không đúng định dạng"));
        return build(ErrorCode.VALIDATION_ERROR, "Tham số '" + ex.getName() + "' không đúng định dạng", fields);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiErrorResponse> handleUnreadableBody(HttpMessageNotReadableException ex) {
        return build(ErrorCode.VALIDATION_ERROR, "Nội dung JSON gửi lên không hợp lệ hoặc sai kiểu dữ liệu", List.of());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiErrorResponse> handleIllegalArgument(IllegalArgumentException ex) {
        String message = (ex.getMessage() == null || ex.getMessage().isBlank())
                ? ErrorCode.VALIDATION_ERROR.defaultMessage()
                : ex.getMessage();
        return build(ErrorCode.VALIDATION_ERROR, message, List.of());
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiErrorResponse> handleMethodNotSupported(HttpRequestMethodNotSupportedException ex) {
        return build(ErrorCode.METHOD_NOT_ALLOWED, ErrorCode.METHOD_NOT_ALLOWED.defaultMessage(), List.of());
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiErrorResponse> handleMediaTypeNotSupported(HttpMediaTypeNotSupportedException ex) {
        return build(ErrorCode.UNSUPPORTED_MEDIA_TYPE, ErrorCode.UNSUPPORTED_MEDIA_TYPE.defaultMessage(), List.of());
    }

    @ExceptionHandler({NoHandlerFoundException.class, NoResourceFoundException.class})
    public ResponseEntity<ApiErrorResponse> handleNotFound(Exception ex) {
        return build(ErrorCode.NOT_FOUND, ErrorCode.NOT_FOUND.defaultMessage(), List.of());
    }

    @ExceptionHandler({
            OptimisticLockingFailureException.class,
            PessimisticLockingFailureException.class,
            CannotAcquireLockException.class
    })
    public ResponseEntity<ApiErrorResponse> handleConcurrencyLock(Exception ex) {
        return build(ErrorCode.VERSION_CONFLICT, ErrorCode.VERSION_CONFLICT.defaultMessage(), List.of());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiErrorResponse> handleDataIntegrity(DataIntegrityViolationException ex) {
        log.warn("Data integrity violation [requestId={}]: {}", RequestIdFilter.currentRequestId(), ex.getMostSpecificCause().getMessage());
        return build(ErrorCode.VERSION_CONFLICT, "Dữ liệu bị trùng lặp hoặc vi phạm ràng buộc hệ thống", List.of());
    }

    @ExceptionHandler({DataAccessResourceFailureException.class, QueryTimeoutException.class})
    public ResponseEntity<ApiErrorResponse> handleDependencyUnavailable(Exception ex) {
        log.error("Database/dependency unavailable [requestId={}]", RequestIdFilter.currentRequestId(), ex);
        return build(ErrorCode.DEPENDENCY_UNAVAILABLE, ErrorCode.DEPENDENCY_UNAVAILABLE.defaultMessage(), List.of());
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApiErrorResponse> handleAuthentication(AuthenticationException ex) {
        return build(ErrorCode.AUTH_REQUIRED, ErrorCode.AUTH_REQUIRED.defaultMessage(), List.of());
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiErrorResponse> handleAccessDenied(AccessDeniedException ex) {
        return build(ErrorCode.FORBIDDEN, ErrorCode.FORBIDDEN.defaultMessage(), List.of());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleUnexpected(Exception ex) {
        String requestId = RequestIdFilter.currentRequestId();
        log.error("Unhandled server exception [requestId={}]", requestId, ex);
        return build(ErrorCode.INTERNAL_ERROR, ErrorCode.INTERNAL_ERROR.defaultMessage(), List.of());
    }

    private ResponseEntity<ApiErrorResponse> build(ErrorCode code,
                                                   String message,
                                                   List<ApiErrorResponse.FieldErrorItem> fieldErrors) {
        return ResponseEntity
                .status(code.httpStatus())
                .body(ApiErrorResponse.of(code, message, fieldErrors, RequestIdFilter.currentRequestId()));
    }
}
