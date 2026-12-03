package com.lc.base.user;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

/**
 * 登录鉴权用的用户投影：一次查询取出部门名与角色编码，避免登录时多次往返。
 * 只用于登录与锁定判断，不对外暴露。
 */
public record UserAuthRow(
        Long id,
        String username,
        String passwordHash,
        String displayName,
        Long tenantId,
        Long deptId,
        String deptName,
        Integer status,
        Integer failCount,
        LocalDateTime lockUntil,
        String roleCodes) {

    public boolean enabled() {
        return status != null && status == 1;
    }

    public List<String> roles() {
        if (roleCodes == null || roleCodes.isBlank()) {
            return List.of();
        }
        return Arrays.stream(roleCodes.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    public int failCountSafe() {
        return failCount == null ? 0 : failCount;
    }

    public SysUser toSysUser() {
        return new SysUser(id, username, passwordHash, displayName,
                tenantId, deptId, deptName, roles(), enabled());
    }
}