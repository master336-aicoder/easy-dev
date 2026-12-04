package com.lc.model.page;

/** 菜单行（只取页面挂菜单需要的最小字段）。 */
public record PageMenuRow(
        Long id,
        Long parentId,
        String code,
        String name,
        String type,
        String path,
        String icon,
        Integer sort,
        Integer visible,
        Integer status) {
}