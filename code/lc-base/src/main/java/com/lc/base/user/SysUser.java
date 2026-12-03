package com.lc.base.user;

import java.util.List;

/** 用户模型。M0 阶段用内存数据，M1 迁移为 lc_user 表后字段保持不变。 */
public record SysUser(
        Long id,
        String username,
        String passwordHash,
        String displayName,
        Long tenantId,
        Long deptId,
        String deptName,
        List<String> roles,
        boolean enabled
) {
}