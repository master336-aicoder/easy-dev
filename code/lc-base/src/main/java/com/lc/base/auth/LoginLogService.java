package com.lc.base.auth;

import org.springframework.stereotype.Service;

/** 登录日志。失败也记录，便于识别撞库与弱口令尝试。 */
@Service
public class LoginLogService {

    private final LoginLogMapper mapper;

    public LoginLogService(LoginLogMapper mapper) {
        this.mapper = mapper;
    }

    public void record(Long tenantId, String username, boolean success,
                       String message, String ip, String userAgent) {
        try {
            mapper.insert(tenantId, username, success ? 1 : 0, message, ip, truncate(userAgent, 500));
        } catch (RuntimeException ignored) {
            // 日志写入失败不影响登录主流程
        }
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}