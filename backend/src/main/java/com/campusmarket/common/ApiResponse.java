package com.campusmarket.common;

/**
 * 所有 JSON API 的统一响应结构。
 * code=0 表示成功；非 0 时 message 为可直接展示给用户的错误说明。
 */
public record ApiResponse<T>(int code, String message, T data) {

    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(0, "ok", data);
    }

    public static <T> ApiResponse<T> fail(int code, String message) {
        return new ApiResponse<>(code, message, null);
    }
}
