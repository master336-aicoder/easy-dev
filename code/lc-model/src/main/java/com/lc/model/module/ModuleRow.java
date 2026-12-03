package com.lc.model.module;

import java.time.LocalDateTime;

/** 模块行。SELECT 列顺序必须与本记录参数顺序一致。 */
public record ModuleRow(
        Long id,
        Long appId,
        Long parentId,
        String code,
        String name,
        String icon,
        Integer sort,
        Integer status,
        Integer entityCount,
        LocalDateTime createdAt) {
}
