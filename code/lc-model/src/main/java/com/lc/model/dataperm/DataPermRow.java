package com.lc.model.dataperm;

import java.time.LocalDateTime;

/**
 * 运行时数据权限行。
 * readFields / writeFields 是逗号分隔的字段编码，null 或空串表示「全部字段」。
 * rowScope：ALL 全部数据 / SELF 仅本人创建的数据。
 */
public record DataPermRow(
        Long id,
        Long entityId,
        Long roleId,
        String roleCode,
        String roleName,
        String readFields,
        String writeFields,
        String rowScope,
        Integer status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
