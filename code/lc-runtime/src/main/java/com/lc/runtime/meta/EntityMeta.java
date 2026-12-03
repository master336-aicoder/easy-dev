package com.lc.runtime.meta;

/** 实体元数据（列顺序与 SQL 严格一致）。 */
public record EntityMeta(
        Long id,
        Long appId,
        Long moduleId,
        String code,
        String name,
        String tableName,
        String pkStrategy,
        Integer status
) {
}
