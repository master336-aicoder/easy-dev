package com.lc.base.role;

import java.time.LocalDateTime;

/**
 * 角色列表行。列顺序必须与 RoleMapper.listAdmin / findById 的 SELECT 列顺序一致：
 * id, code, name, dataScope, remark, memberCount, menuCount, createdAt。
 */
public record RoleListRow(
        Long id,
        String code,
        String name,
        Integer dataScope,
        String remark,
        Long memberCount,
        Long menuCount,
        LocalDateTime createdAt) {
}
