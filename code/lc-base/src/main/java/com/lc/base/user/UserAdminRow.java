package com.lc.base.user;

import java.time.LocalDateTime;

/** 用户管理列表投影。 */
public record UserAdminRow(
        Long id,
        String username,
        String displayName,
        Long deptId,
        String deptName,
        String mobile,
        String email,
        Integer status,
        String roleCodes,
        String roleNames,
        LocalDateTime lastLoginAt,
        LocalDateTime createdAt) {
}