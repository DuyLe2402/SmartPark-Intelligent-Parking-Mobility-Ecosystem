package com.smartpark.common.api;

import com.smartpark.common.config.RequestIdFilter;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.core.MethodParameter;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CommonApiAndHandlerUnitTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @AfterEach
    void cleanMdc() {
        MDC.clear();
    }

    @Test
    void allErrorCodesMapToExpectedHttpStatusesAndVietnameseMessages() {
        assertThat(ErrorCode.AUTH_REQUIRED.httpStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(ErrorCode.INVALID_CREDENTIALS.httpStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(ErrorCode.TWO_FA_REQUIRED.httpStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(ErrorCode.ACCOUNT_LOCKED.httpStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(ErrorCode.RATE_LIMITED.httpStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(ErrorCode.FORBIDDEN.httpStatus()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(ErrorCode.NOT_FOUND.httpStatus()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(ErrorCode.METHOD_NOT_ALLOWED.httpStatus()).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
        assertThat(ErrorCode.UNSUPPORTED_MEDIA_TYPE.httpStatus()).isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
        assertThat(ErrorCode.VERSION_CONFLICT.httpStatus()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(ErrorCode.IDEMPOTENCY_CONFLICT.httpStatus()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(ErrorCode.CAPACITY_FULL.httpStatus()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(ErrorCode.QUOTA_EXCEEDED.httpStatus()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(ErrorCode.QR_INVALID.httpStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(ErrorCode.QR_EXPIRED.httpStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(ErrorCode.PAYMENT_REQUIRED.httpStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(ErrorCode.INSUFFICIENT_FUNDS.httpStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(ErrorCode.PIN_REQUIRED.httpStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(ErrorCode.THEFT_LOCKED.httpStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(ErrorCode.VALIDATION_ERROR.httpStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(ErrorCode.DEPENDENCY_UNAVAILABLE.httpStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(ErrorCode.INTERNAL_ERROR.httpStatus()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(ErrorCode.values()).hasSize(22);

        for (ErrorCode code : ErrorCode.values()) {
            assertThat(code.defaultMessage()).as("defaultMessage for %s", code).isNotBlank();
            ApiException ex = new ApiException(code);
            assertThat(ex.getMessage()).isEqualTo(code.defaultMessage());
            ApiErrorResponse env = ApiErrorResponse.of(code, "req-test");
            assertThat(env.code()).isEqualTo(code.name());
            assertThat(env.message()).isEqualTo(code.defaultMessage());
        }
    }

    @Test
    void apiExceptionAndPageResponseMaintainImmutabilityAndMetadata() {
        ApiException blankMsg = new ApiException(ErrorCode.NOT_FOUND, "   ");
        assertThat(blankMsg.errorCode()).isEqualTo(ErrorCode.NOT_FOUND);
        assertThat(blankMsg.getMessage()).isEqualTo(ErrorCode.NOT_FOUND.defaultMessage());
        assertThat(blankMsg.fieldErrors()).isEmpty();

        ApiException withNullList = new ApiException(ErrorCode.VALIDATION_ERROR, "Lỗi dữ liệu", null);
        assertThat(withNullList.fieldErrors()).isEmpty();

        List<ApiErrorResponse.FieldErrorItem> items = List.of(new ApiErrorResponse.FieldErrorItem("plate", "không hợp lệ"));
        ApiException withFields = new ApiException(ErrorCode.VALIDATION_ERROR, "Lỗi dữ liệu", items);
        assertThat(withFields.fieldErrors()).containsExactlyElementsOf(items);
        assertThatThrownBy(() -> withFields.fieldErrors().add(new ApiErrorResponse.FieldErrorItem("x", "y")))
                .isInstanceOf(UnsupportedOperationException.class);

        ApiErrorResponse blankMsgEnvelope = ApiErrorResponse.of(ErrorCode.INTERNAL_ERROR, " ", null, "req-1");
        assertThat(blankMsgEnvelope.message()).isEqualTo(ErrorCode.INTERNAL_ERROR.defaultMessage());
        assertThat(blankMsgEnvelope.fieldErrors()).isEmpty();

        PageResponse<String> page = PageResponse.from(new PageImpl<>(List.of("a", "b"), PageRequest.of(1, 2), 5));
        assertThat(page.items()).containsExactly("a", "b");
        assertThat(page.page()).isEqualTo(1);
        assertThat(page.size()).isEqualTo(2);
        assertThat(page.totalElements()).isEqualTo(5);
        assertThat(page.totalPages()).isEqualTo(3);
    }

    @Test
    void globalExceptionHandlerCoversAllMappedExceptionsSafely() throws Exception {
        String reqId = UUID.randomUUID().toString();
        MDC.put(RequestIdFilter.MDC_KEY, reqId);

        ResponseEntity<ApiErrorResponse> apiRes = handler.handleApiException(
                new ApiException(ErrorCode.CAPACITY_FULL, "Bãi đã đầy",
                        List.of(new ApiErrorResponse.FieldErrorItem("vehicleType", "CAR")))
        );
        assertThat(apiRes.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(apiRes.getBody().code()).isEqualTo("CAPACITY_FULL");
        assertThat(apiRes.getBody().requestId()).isEqualTo(reqId);
        assertThat(apiRes.getBody().fieldErrors()).hasSize(1);

        BeanPropertyBindingResult binding = new BeanPropertyBindingResult(new Object(), "loginRequest");
        binding.addError(new FieldError("loginRequest", "identifier", "không được trống"));
        binding.addError(new ObjectError("loginRequest", "dữ liệu không khớp"));
        Method dummyMethod = CommonApiAndHandlerUnitTest.class.getDeclaredMethod("dummyTarget", String.class);
        MethodParameter param = new MethodParameter(dummyMethod, 0);
        ResponseEntity<ApiErrorResponse> validRes = handler.handleValidation(new MethodArgumentNotValidException(param, binding));
        assertThat(validRes.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(validRes.getBody().code()).isEqualTo("VALIDATION_ERROR");
        assertThat(validRes.getBody().fieldErrors()).extracting(ApiErrorResponse.FieldErrorItem::field)
                .containsExactly("identifier", "loginRequest");

        @SuppressWarnings("unchecked")
        ConstraintViolation<Object> violation = mock(ConstraintViolation.class);
        Path path = mock(Path.class);
        when(path.toString()).thenReturn("lotId");
        when(violation.getPropertyPath()).thenReturn(path);
        when(violation.getMessage()).thenReturn("không được null");
        ResponseEntity<ApiErrorResponse> constraintRes = handler.handleConstraintViolation(new ConstraintViolationException(Set.of(violation)));
        assertThat(constraintRes.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(constraintRes.getBody().fieldErrors()).hasSize(1);

        ResponseEntity<ApiErrorResponse> missingParamRes = handler.handleMissingParam(
                new MissingServletRequestParameterException("page", "int"));
        assertThat(missingParamRes.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(missingParamRes.getBody().message()).contains("page");
        assertThat(missingParamRes.getBody().fieldErrors()).extracting(ApiErrorResponse.FieldErrorItem::field).containsExactly("page");

        ResponseEntity<ApiErrorResponse> missingHeaderRes = handler.handleMissingHeader(
                new MissingRequestHeaderException("Idempotency-Key", param));
        assertThat(missingHeaderRes.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(missingHeaderRes.getBody().message()).contains("Idempotency-Key");
        assertThat(missingHeaderRes.getBody().fieldErrors()).extracting(ApiErrorResponse.FieldErrorItem::field)
                .containsExactly("Idempotency-Key");

        ResponseEntity<ApiErrorResponse> badJsonRes = handler.handleUnreadableBody(
                new HttpMessageNotReadableException("bad json", mock(HttpInputMessage.class)));
        assertThat(badJsonRes.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);

        ResponseEntity<ApiErrorResponse> mismatchRes = handler.handleTypeMismatch(
                new MethodArgumentTypeMismatchException("abc", UUID.class, "lotId", param, new IllegalArgumentException("bad uuid")));
        assertThat(mismatchRes.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(mismatchRes.getBody().fieldErrors()).extracting(ApiErrorResponse.FieldErrorItem::field).containsExactly("lotId");

        ResponseEntity<ApiErrorResponse> illegalArgRes = handler.handleIllegalArgument(
                new IllegalArgumentException("Định dạng biển số không hợp lệ"));
        assertThat(illegalArgRes.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(illegalArgRes.getBody().message()).isEqualTo("Định dạng biển số không hợp lệ");

        ResponseEntity<ApiErrorResponse> methodRes = handler.handleMethodNotSupported(
                new HttpRequestMethodNotSupportedException("DELETE"));
        assertThat(methodRes.getStatusCode()).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
        assertThat(methodRes.getBody().code()).isEqualTo("METHOD_NOT_ALLOWED");

        ResponseEntity<ApiErrorResponse> mediaRes = handler.handleMediaTypeNotSupported(
                new HttpMediaTypeNotSupportedException("text/plain"));
        assertThat(mediaRes.getStatusCode()).isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
        assertThat(mediaRes.getBody().code()).isEqualTo("UNSUPPORTED_MEDIA_TYPE");

        ResponseEntity<ApiErrorResponse> notFoundRes = handler.handleNotFound(
                new NoResourceFoundException(HttpMethod.GET, "/api/v1/unknown"));
        assertThat(notFoundRes.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(notFoundRes.getBody().code()).isEqualTo("NOT_FOUND");

        for (Exception lockEx : List.of(
                new OptimisticLockingFailureException("stale"),
                new PessimisticLockingFailureException("locked"),
                new CannotAcquireLockException("cannot lock"))) {
            ResponseEntity<ApiErrorResponse> lockRes = handler.handleConcurrencyLock(lockEx);
            assertThat(lockRes.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
            assertThat(lockRes.getBody().code()).isEqualTo("VERSION_CONFLICT");
        }

        ResponseEntity<ApiErrorResponse> integrityRes = handler.handleDataIntegrity(
                new DataIntegrityViolationException("duplicate key value violates unique constraint uq_secret_name"));
        assertThat(integrityRes.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(integrityRes.getBody().code()).isEqualTo("VERSION_CONFLICT");
        assertThat(integrityRes.getBody().message()).doesNotContain("uq_secret_name", "duplicate key value");

        for (Exception depEx : List.of(
                new DataAccessResourceFailureException("db down"),
                new QueryTimeoutException("timeout"))) {
            ResponseEntity<ApiErrorResponse> depRes = handler.handleDependencyUnavailable(depEx);
            assertThat(depRes.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
            assertThat(depRes.getBody().code()).isEqualTo("DEPENDENCY_UNAVAILABLE");
        }

        ResponseEntity<ApiErrorResponse> authRes = handler.handleAuthentication(new BadCredentialsException("bad"));
        assertThat(authRes.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(authRes.getBody().code()).isEqualTo("AUTH_REQUIRED");

        ResponseEntity<ApiErrorResponse> deniedRes = handler.handleAccessDenied(new AccessDeniedException("denied"));
        assertThat(deniedRes.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(deniedRes.getBody().code()).isEqualTo("FORBIDDEN");

        ResponseEntity<ApiErrorResponse> unexpectedRes = handler.handleUnexpected(new NullPointerException("sensitive internal detail"));
        assertThat(unexpectedRes.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(unexpectedRes.getBody().code()).isEqualTo("INTERNAL_ERROR");
        assertThat(unexpectedRes.getBody().message()).doesNotContain("NullPointerException", "sensitive internal detail");
    }

    @SuppressWarnings("unused")
    private void dummyTarget(String input) {
    }
}
