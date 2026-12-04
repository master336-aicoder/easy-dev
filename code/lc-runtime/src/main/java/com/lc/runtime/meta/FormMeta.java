package com.lc.runtime.meta;

/** 运行时用到的表单元数据（只读），用于解析子表配置与级联删除。 */
public record FormMeta(Long id, Long entityId, String schemaJson) {
}
