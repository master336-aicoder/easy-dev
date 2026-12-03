package com.lc.base.auth;

import java.time.LocalDateTime;

/**
 * 登录日志行。列顺序必须与 LoginLogMapper.page 的 SELECT 一致：
 * id, username, success, message, ip, userAgent, createdAt。
 */
public record LoginLogRow(
        Long id,
        String username,
        Integer success,
        String message,
        String ip,
        String userAgent,
        LocalDateTime createdAt) {
}
