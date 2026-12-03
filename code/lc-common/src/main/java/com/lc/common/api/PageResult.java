package com.lc.common.api;

import java.util.List;

/** 分页结果。pageNum 从 1 开始。 */
public record PageResult<T>(long total, int pageNum, int pageSize, List<T> rows) {

    public static <T> PageResult<T> of(long total, int pageNum, int pageSize, List<T> rows) {
        return new PageResult<>(total, pageNum, pageSize, rows);
    }

    public static <T> PageResult<T> empty(int pageNum, int pageSize) {
        return new PageResult<>(0L, pageNum, pageSize, List.of());
    }
}