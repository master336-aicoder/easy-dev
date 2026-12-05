package com.lc.model.page;

/**
 * 菜单授权变更审计行。字段顺序必须与 MenuGrantLogMapper 的 SELECT 列顺序一致。
 */
public record MenuGrantLogRow(
        Long id,
        Long menuId,
        Long pageId,
        String pageCode,
        String pageName,
        String action,
        String beforeRoleIds,
        String afterRoleIds,
        Long operatorId,
        String operatorName,
        String remark,
        String createdAt) {
}
