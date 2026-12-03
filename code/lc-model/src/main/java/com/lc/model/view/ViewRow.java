package com.lc.model.view;

import java.time.LocalDateTime;

/** 视图列表行（不含 config，避免列表接口过大）。 */
public record ViewRow(
        Long id,
        Long appId,
        Long entityId,
        String code,
        String name,
        String type,
        Integer isDefault,
        Integer status,
        Integer version,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}