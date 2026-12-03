package com.lc.base.auth;

import org.springframework.stereotype.Service;

import com.lc.base.security.AdminGuard;
import com.lc.common.api.PageResult;

/** 登录日志。失败也记录，便于识别撞库与弱口令尝试。 */
@Service
public class LoginLogService {

    private final LoginLogMapper mapper;
    private final AdminGuard adminGuard;

    public LoginLogService(LoginLogMapper mapper, AdminGuard adminGuard) {
        this.mapper = mapper;
        this.adminGuard = adminGuard;
    }

    /** 登录日志分页查询，仅管理员可用。 */
    public PageResult<LoginLogRow> page(int pageNum, int pageSize, String keyword, Integer success) {
        adminGuard.requireAdmin();
        int num = pageNum < 1 ? 1 : pageNum;
        int size = pageSize < 1 || pageSize > 200 ? 20 : pageSize;
        Long tenantId = com.lc.common.context.UserContext.tenantId();
        String kw = keyword == null || keyword.isBlank() ? null : keyword.trim();
        long total = mapper.count(tenantId, kw, success);
        if (total == 0) {
            return PageResult.empty(num, size);
        }
        return PageResult.of(total, num, size, mapper.page(tenantId, kw, success, (num - 1) * size, size));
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