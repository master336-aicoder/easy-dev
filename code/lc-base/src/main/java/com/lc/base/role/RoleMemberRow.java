package com.lc.base.role;

/**
 * 角色成员行。列顺序必须与 RoleMapper.listMembers 的 SELECT 一致：
 * id, username, displayName, deptName。
 */
public record RoleMemberRow(
        Long id,
        String username,
        String displayName,
        String deptName) {
}
