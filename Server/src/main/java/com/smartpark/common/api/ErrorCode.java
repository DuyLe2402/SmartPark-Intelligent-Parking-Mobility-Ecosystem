package com.smartpark.common.api;

import org.springframework.http.HttpStatus;

/**
 * Stable API error codes with default Vietnamese user-facing messages aligned with SRS V4.2 Sections V.6 & V.8.
 */
public enum ErrorCode {
    AUTH_REQUIRED(HttpStatus.UNAUTHORIZED, "Vui lòng đăng nhập để tiếp tục"),
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "Thông tin đăng nhập không chính xác"),
    ACCOUNT_LOCKED(HttpStatus.TOO_MANY_REQUESTS, "Tài khoản tạm khóa do thao tác sai nhiều lần, vui lòng thử lại sau"),
    TWO_FA_REQUIRED(HttpStatus.UNAUTHORIZED, "Tài khoản quản trị yêu cầu xác thực 2 bước (2FA)"),
    FORBIDDEN(HttpStatus.FORBIDDEN, "Bạn không có quyền thực hiện thao tác này"),
    NOT_FOUND(HttpStatus.NOT_FOUND, "Không tìm thấy dữ liệu hoặc đường dẫn yêu cầu"),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "Phương thức HTTP không được hỗ trợ cho đường dẫn này"),
    UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Định dạng nội dung yêu cầu không được hỗ trợ"),
    VERSION_CONFLICT(HttpStatus.CONFLICT, "Dữ liệu đã thay đổi hoặc đang được xử lý đồng thời, vui lòng thử lại"),
    IDEMPOTENCY_CONFLICT(HttpStatus.CONFLICT, "Mã giao dịch Idempotency-Key đã được dùng với nội dung yêu cầu khác"),
    CAPACITY_FULL(HttpStatus.CONFLICT, "Bãi xe đã hết chỗ trống cho loại phương tiện này"),
    QUOTA_EXCEEDED(HttpStatus.CONFLICT, "Đã vượt quá định mức cho phép"),
    QR_INVALID(HttpStatus.UNPROCESSABLE_ENTITY, "Mã QR không hợp lệ hoặc đã được sử dụng"),
    QR_EXPIRED(HttpStatus.UNPROCESSABLE_ENTITY, "Mã QR đã hết hạn, vui lòng làm mới mã"),
    PAYMENT_REQUIRED(HttpStatus.UNPROCESSABLE_ENTITY, "Phiên gửi xe chưa hoàn tất thanh toán"),
    INSUFFICIENT_FUNDS(HttpStatus.UNPROCESSABLE_ENTITY, "Số dư ví không đủ để thực hiện thanh toán"),
    PIN_REQUIRED(HttpStatus.UNPROCESSABLE_ENTITY, "Giao dịch yêu cầu xác thực bằng mã PIN thanh toán"),
    THEFT_LOCKED(HttpStatus.UNPROCESSABLE_ENTITY, "Phương tiện đang bật khóa chống trộm, không thể xuất bãi"),
    VALIDATION_ERROR(HttpStatus.UNPROCESSABLE_ENTITY, "Dữ liệu gửi lên không hợp lệ"),
    RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS, "Bạn thao tác quá nhanh, vui lòng thử lại sau ít phút"),
    DEPENDENCY_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "Dịch vụ phụ thuộc tạm thời không khả dụng, vui lòng thử lại sau"),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Hệ thống gặp sự cố tạm thời, vui lòng thử lại sau");

    private final HttpStatus httpStatus;
    private final String defaultMessage;

    ErrorCode(HttpStatus httpStatus, String defaultMessage) {
        this.httpStatus = httpStatus;
        this.defaultMessage = defaultMessage;
    }

    public HttpStatus httpStatus() {
        return httpStatus;
    }

    public String defaultMessage() {
        return defaultMessage;
    }
}
