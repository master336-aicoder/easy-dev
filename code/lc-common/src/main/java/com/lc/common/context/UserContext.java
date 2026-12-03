package com.lc.common.context;

import com.lc.common.api.ErrorCode;
import com.lc.common.exception.BizException;

import java.util.List;

/**
 * 当前请求的用户上下文。由网关解析 JWT 后写入请求头，服务端过滤器还原到 ThreadLocal。
 * 业务代码只通过本类取当前用户，禁止直接读请求头。
 */
public final class UserContext {

    private static final ThreadLocal<LoginUser> HOLDER = new ThreadLocal<>();

    private UserContext() {
    }

    public record LoginUser(Long userId, String username, Long tenantId, Long deptId, List<String> roles) {
    }

    public static void set(LoginUser user) {
        HOLDER.set(user);
    }

    public static LoginUser get() {
        return HOLDER.get();
    }

    public static LoginUser require() {
        LoginUser u = HOLDER.get();
        if (u == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        return u;
    }

    public static Long userId() {
        return require().userId();
    }

    public static Long tenantId() {
        return require().tenantId();
    }

    public static void clear() {
        HOLDER.remove();
    }
}