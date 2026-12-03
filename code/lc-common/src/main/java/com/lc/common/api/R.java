package com.lc.common.api;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.io.Serializable;

/**
 * 统一响应体。code=0 表示成功，其余为错误码分段：
 * 1xxxx 参数类、2xxxx 权限类、3xxxx 业务类、4xxxx 第三方集成类、5xxxx 系统类。
 */
@JsonInclude(JsonInclude.Include.ALWAYS)
public record R<T>(int code, String message, T data, String traceId, long timestamp) implements Serializable {

    public static final int OK = 0;

    public static <T> R<T> ok(T data) {
        return new R<>(OK, "ok", data, null, System.currentTimeMillis());
    }

    public static <T> R<T> ok() {
        return ok(null);
    }

    public static <T> R<T> fail(int code, String message) {
        return new R<>(code, message, null, null, System.currentTimeMillis());
    }

    public static <T> R<T> fail(ErrorCode ec) {
        return fail(ec.getCode(), ec.getMessage());
    }

    public R<T> withTrace(String traceId) {
        return new R<>(code, message, data, traceId, timestamp);
    }

    public boolean success() {
        return code == OK;
    }
}