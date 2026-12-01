package vn.rikkei.cinemabox.common;

import org.springframework.http.HttpStatus;

/**
 * Lỗi nghiệp vụ / lỗi đầu vào có mã lỗi riêng. GlobalExceptionHandler chuyển thành ApiError
 * với đúng status và error (ví dụ 409 NOT_ENOUGH_SEATS, 409 CONFLICT, 400 BAD_REQUEST).
 */
public class BusinessException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    public BusinessException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus getStatus() { return status; }
    public String getCode() { return code; }
}