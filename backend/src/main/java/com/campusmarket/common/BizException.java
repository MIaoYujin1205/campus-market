package com.campusmarket.common;

import org.springframework.http.HttpStatus;

/**
 * 业务异常：由 GlobalExceptionHandler 转换为统一的 JSON 错误响应。
 */
public class BizException extends RuntimeException {

    private final HttpStatus status;

    public BizException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
