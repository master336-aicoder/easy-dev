package com.lc.model.entity;

import java.time.LocalDateTime;

/** 实体列表行。SELECT 列顺序必须与本记录参数顺序一致。 */
public record EntityRow(
        Long id,
        Long appId,
        Long moduleId,
        String code,
        String name,
        String tableName,
        String pkStrategy,
        String remark,
        Integer status,
        Integer fieldCount,
        LocalDateTime createdAt) {
}