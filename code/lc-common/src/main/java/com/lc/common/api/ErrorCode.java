package com.lc.common.api;

/** 错误码字典。新增错误码只追加，不复用已废弃编号。 */
public enum ErrorCode {

    BAD_REQUEST(10001, "请求参数不合法"),
    UNAUTHORIZED(20001, "未登录或登录已过期"),
    FORBIDDEN(20002, "没有操作权限"),
    LOGIN_FAILED(20003, "账号或密码错误"),
    ACCOUNT_LOCKED(20004, "账号已被锁定，请稍后再试"),
    TOKEN_INVALID(20005, "登录凭证无效"),

    BIZ_ERROR(30001, "业务处理失败"),
    DATA_NOT_FOUND(30002, "数据不存在"),
    DATA_DUPLICATED(30003, "数据已存在"),

    SYSTEM_ERROR(50001, "系统内部错误");

    private final int code;
    private final String message;

    ErrorCode(int code, String message) {
        this.code = code;
        this.message = message;
    }

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }
}