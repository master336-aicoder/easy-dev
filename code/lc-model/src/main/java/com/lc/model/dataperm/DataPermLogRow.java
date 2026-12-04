package com.lc.model.dataperm;

/** 数据权限变更审计行。 */
public record DataPermLogRow(Long id, Long permId, Long entityId, Long roleId, String action,
                             String rowScope, String readFields, String writeFields, Integer status,
                             Long operatorId, String operatorName, String createdAt) {
}
