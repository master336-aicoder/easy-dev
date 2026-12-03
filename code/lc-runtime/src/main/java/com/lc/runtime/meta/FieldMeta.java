package com.lc.runtime.meta;

/** 字段元数据（列顺序与 SQL 严格一致）。 */
public record FieldMeta(
        Long id,
        Long entityId,
        String code,
        String columnName,
        String name,
        String dataType,
        Integer length,
        Integer scale,
        Integer required,
        Integer uniqueFlag,
        String defaultValue,
        String dictCode,
        Long refEntityId,
        Integer sort
) {
}
