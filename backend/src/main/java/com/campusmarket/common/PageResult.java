package com.campusmarket.common;

import java.util.List;

/**
 * 分页响应体。page 从 1 开始。
 */
public record PageResult<T>(List<T> items, long page, long size, long total) {

    public static <T> PageResult<T> of(List<T> items, long page, long size, long total) {
        return new PageResult<>(items, page, size, total);
    }
}
